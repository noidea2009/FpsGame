package engine;

import entity.*;
import graphics.*;
import input.InputHandler;
import input.MouseCapture;
import inventory.Inventory;
import inventory.ItemStack;
import item.*;
import map.MapLoader;
import map.WorldMap;
import player.*;
import util.CollisionDetector;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferStrategy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.EnumMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import javax.swing.SwingUtilities;
import java.util.HashMap;
/**
 * Main game engine: initialization, input, update loop, rendering, frame
 * timing, pause handling, and shutdown.
 */
public class Engine {

    // ---- Asset paths ----

    /** FILL IN: sprite of the healing pickup. A blank path keeps the default pickup shape. */
    private static final String HEAL_SPRITE_PATH = "";

    private static final String MAP_FILE_PATH = "maps/level1.txt";
    private static final String WALL_TEXTURE_PATH = "Textures/scifiwall_white_s42.png";
    private static final String KNIFE_SPRITE_PATH = "Textures/knife_blue.png";
    private static final String SLIME_SPRITE_PATH = "Textures/enemy_1007_slime-0.png";

    // ---- Loop and rendering ----

    private static final double MAX_DELTA_TIME = 0.25;
    private static final long SLEEP_PRECISION_MARGIN_NANOS = 2_000_000L;
    private static final int BUFFER_COUNT = 2;
    private static final int MAX_BUFFER_RETRIES = 3;
    private static final int TARGET_FPS = 60;
    private static final int RENDER_HEIGHT = 480;
    private static final double FIELD_OF_VIEW = Math.toRadians(60.0);
    private static final int WALL_PANEL_SIZE = 170;
    private static final Color PAUSE_OVERLAY_COLOR = new Color(0, 0, 0, 140);
    private static final String PAUSE_TEXT = "PAUSED";
    private static final int MIN_PAUSE_FONT_SIZE = 24;
    private static final int PAUSE_FONT_WIDTH_DIVISOR = 25;

    // ---- Player and keys ----

    private static final double PLAYER_MOVE_SPEED = 3.125;
    private static final double PLAYER_ROTATION_SPEED = 1.5;
    private static final double PLAYER_START_ANGLE = 0.0;
    private static final int INTERACT_KEY = KeyEvent.VK_E;
    private static final int INVENTORY_KEY = KeyEvent.VK_I;
    private static final int EQUIPMENT_KEY = KeyEvent.VK_C;
    /** Number keys 1 to 9 use the matching inventory slot (temporary test control). */
    private static final int TEST_SLOT_KEY_COUNT = 9;

    // ---- Test entities ----

    private static final int TEST_ENEMY_HEALTH = 30;
    private static final double TEST_ENEMY_SPEED = 1.5;
    private static final double TEST_ENEMY_ATTACK_RANGE = 1.0;
    private static final double TEST_ENEMY_OFFSET = 2.0;

    // ---- Sprite sizing ----

    private static final double KNIFE_SIZE_SCALE = 2.0;
    private static final double KNIFE_HEIGHT_ABOVE_FLOOR = 0.3;
    private static final double KNIFE_END_ON_THRESHOLD = 0.2;
    private static final double KNIFE_END_ON_SCALE = 0.25;
    private static final int KNIFE_END_ON_SIZE = 4;
    private static final int KNIFE_END_ON_COLOR = 0x808080;
    private static final double SLIME_SIZE_SCALE = 3.0;
    private static final int PICKUP_PLACEHOLDER_SIZE = 32;
    private static final int PICKUP_PLACEHOLDER_COLOR = 0xFFD700;
    private static final double PICKUP_SIZE_SCALE = 1.0;

    private static final Map<Class<? extends Player>, MeleeOverlay> MELEE_OVERLAYS = Map.of(
            Sakuya.class, new FrameSequenceOverlay("Textures/sakuya_melee", 10));

    private final Canvas canvas;
    private final MouseCapture mouseCapture;

    private BufferStrategy bufferStrategy;
    private volatile boolean running;
    private volatile boolean paused;

    private int fps;
    private long fpsSampleStart;
    private int framesThisSecond;

    private WorldMap map;
    private Player player;
    private RaycasterRenderer renderer;
    private InputHandler input;
    private EntityManager entityManager;
    /** Item definitions loaded once from config/items.txt. */
    private Map<String, Item> configuredItems;
    /** Weapon attack animations keyed by animation folder, loaded once. */
    private final Map<String, MeleeOverlay> weaponOverlays = new HashMap<>();

    private final ConcurrentLinkedQueue<InventoryEquipmentUI.Command> uiCommands = new ConcurrentLinkedQueue<>();
    private InventoryEquipmentUI inventoryUi;
    private volatile boolean uiOpen;
    private boolean uiLifecycleActive;
    private boolean uiPauseOwned;

    private Font pauseFont;
    private int pauseFontSize = -1;

    /**
     * Creates the engine, loading the map and textures and wiring up input.
     *
     * @param canvas rendering surface that also receives keyboard and mouse input
     * @throws UncheckedIOException if an asset cannot be read
     */
    public Engine(Canvas canvas) {
        this.canvas = canvas;
        this.fps = TARGET_FPS;
        initScene();
        mouseCapture = new MouseCapture(canvas, input);
        inventoryUi = new InventoryEquipmentUI(uiCommands::add, open -> uiOpen = open);
    }

    /**
     * Creates the world, player, renderer and input handler.
     */
    private void initScene() {
        MapLoader.MapData mapData;
        try {
            mapData = MapLoader.load(MAP_FILE_PATH);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read map file: " + MAP_FILE_PATH, e);
        }
        map = new WorldMap();
        map.loadMap(mapData.grid());
        try {
            configuredItems = ItemConfigLoader.load();
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to load item definitions: "
                    + ItemConfigLoader.DEFAULT_CONFIG_PATH, exception);
        }
        loadWeaponOverlays();
        player = new Sakuya(mapData.spawnX(), mapData.spawnY(),
                PLAYER_START_ANGLE, PLAYER_MOVE_SPEED, PLAYER_ROTATION_SPEED);
        entityManager = new EntityManager(player, map);

        //player.getEquipment().equip((EquipmentItem) configuredItem("Sakuya's_blades"));
        spawnTestEntities();
        renderer = new RaycasterRenderer(RENDER_HEIGHT, FIELD_OF_VIEW);
        registerSprites();
        try {
            Texture wall = Texture.load(WALL_TEXTURE_PATH, 0, 0, WALL_PANEL_SIZE);
            renderer.setTextures(new Texture[]{wall});
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read texture: " + WALL_TEXTURE_PATH, e);
        }

        input = new InputHandler();
        input.bindDefaultKeys(canvas);
        input.bindMouseInput(canvas);
    }

    /**
     * Starts the game and blocks until the game loop ends.
     */
    public void start() {
        if (running) {
            return;
        }
        canvas.requestFocus();
        createBufferStrategy();
        running = true;
        mouseCapture.capture();
        fpsSampleStart = System.nanoTime();
        framesThisSecond = 0;
        gameLoop();
        mouseCapture.release();
    }

    /**
     * Stops the game.
     */
    public void stop() {
        running = false;
    }

    /**
     * Pauses or resumes the game. Pausing releases the mouse; resuming
     * restores focus and recaptures it.
     *
     * @param shouldPause true to pause, false to resume
     */
    private void setPaused(boolean shouldPause) {
        if (paused == shouldPause) {
            player.cancelCharge();
            return;
        }
        paused = shouldPause;
        if (paused) {
            mouseCapture.release();
        } else {
            canvas.requestFocus();
            mouseCapture.capture();
        }
    }

    /**
     * Creates the rendering buffer.
     *
     * @throws IllegalStateException if every attempt fails
     */
    private void createBufferStrategy() {
        int attempts = 0;
        while (bufferStrategy == null && attempts < MAX_BUFFER_RETRIES) {
            try {
                canvas.createBufferStrategy(BUFFER_COUNT);
                bufferStrategy = canvas.getBufferStrategy();
            } catch (IllegalStateException e) {
                attempts++;
                try {
                    Thread.sleep(10);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
        if (bufferStrategy == null) {
            throw new IllegalStateException("Unable to create BufferStrategy.");
        }
    }

    /**
     * Main game loop.
     */
    private void gameLoop() {
        long previousTime = System.nanoTime();
        final long targetFrameTime = 1_000_000_000L / TARGET_FPS;

        while (running) {
            long currentTime = System.nanoTime();
            double deltaTime = Math.min((currentTime - previousTime) / 1_000_000_000.0, MAX_DELTA_TIME);
            previousTime = currentTime;

            handleInput();
            update(deltaTime);
            render();
            if (mouseCapture.isCaptured()) {
                mouseCapture.recenter();
            }
            updateFPS();

            long remainingNanos = targetFrameTime - (System.nanoTime() - currentTime);
            if (remainingNanos > SLEEP_PRECISION_MARGIN_NANOS) {
                try {
                    long sleepMillis = (remainingNanos - SLEEP_PRECISION_MARGIN_NANOS) / 1_000_000L;
                    if (sleepMillis > 0) {
                        Thread.sleep(sleepMillis);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    stop();
                }
            }
        }
    }

    /**
     * Starts a new input frame. ESC toggles pause, and losing window focus
     * pauses automatically.
     */
    private void handleInput() {
        input.beginFrame();
        boolean focusLost = input.consumeFocusLost();
        if (input.wasKeyPressed(KeyEvent.VK_ESCAPE)) {
            setPaused(!paused);
        } else if (focusLost && !uiOpen) {
            setPaused(true);
        }
    }

    /**
     * Updates all game objects.
     *
     * @param deltaTime elapsed time since the previous frame, in seconds
     */
    private void update(double deltaTime) {
        processUiCommands();
        handleUiLifecycle();
        if (paused) {
            return;
        }
        player.update(map, input, deltaTime);
        handlePlayerActions(deltaTime);
        entityManager.update(deltaTime);
    }

    /**
     * Places one enemy and the test pickups near the spawn point.
     */
    private void spawnTestEntities() {
        double x = player.getX();
        double y = player.getY();
        addIfFree(new Slime(x + TEST_ENEMY_OFFSET, y,
                TEST_ENEMY_HEALTH, TEST_ENEMY_SPEED, TEST_ENEMY_ATTACK_RANGE));

        addIfFree(new ItemPickup(x + 1, y, configuredItem("upgraded_slingshot")));
        addIfFree(new ItemPickup(x + 1, y - 1, configuredItem("iron_sword")));
        addIfFree(new ItemPickup(x - 1, y + 1, configuredItem("leather_vest")));
        addIfFree(new ItemPickup(x, y + 1, configuredItem("swift_boots")));

        HealItem medkit = (HealItem) configuredItem("medkit");
        addIfFree(new HealPickup(x + 1, y + 1, medkit));
        addIfFree(new HealPickup(x, y - 1, medkit));
        addIfFree(new ItemPickup(x +3, y, configuredItem("moonlight_greatsword")));
        addIfFree(new ItemPickup(x - 1, y, configuredItem("satchel")));
    }

    /**
     * Retrieves a required item definition loaded from config/items.txt.
     *
     * @param id section identifier in the item configuration
     * @return configured item
     * @throws IllegalStateException if the definition is missing
     */
    private Item configuredItem(String id) {
        Item item = configuredItems.get(id);
        if (item == null) {
            throw new IllegalStateException("Missing item definition: [" + id + "]");
        }
        return item;
    }

    /**
     * Adds an entity only if its position is free of walls.
     *
     * @param entity entity to add
     */
    private void addIfFree(Entity entity) {
        if (CollisionDetector.canMoveTo(entity.getX(), entity.getY(), entity.getRadius(), map)) {
            entityManager.addEntity(entity);
        } else {
            System.err.println("Test entity not spawned; blocked at " + entity.getX() + ", " + entity.getY());
        }
    }

    /**
     * Handles attacking, interacting, and the inventory test keys.
     */
    private void handlePlayerActions(double deltaTime) {
        player.handleAttack(input.isMouseButtonDown(MouseEvent.BUTTON1), deltaTime, entityManager);

        if (input.wasKeyPressed(INTERACT_KEY) && player.interact(entityManager) != null) {
            printInventory();
        }
        if (input.wasKeyPressed(INVENTORY_KEY)) {
            player.cancelCharge();
            uiOpen = true;
            InventoryEquipmentUI.Snapshot state = createUiSnapshot();
            SwingUtilities.invokeLater(() -> inventoryUi.toggleInventory(state));
        }
        if (input.wasKeyPressed(EQUIPMENT_KEY)) {
            player.cancelCharge();
            uiOpen = true;
            InventoryEquipmentUI.Snapshot state = createUiSnapshot();
            SwingUtilities.invokeLater(() -> inventoryUi.toggleEquipment(state));
        }
        int usableSlots = Math.min(TEST_SLOT_KEY_COUNT, player.getInventory().capacity());
        for (int slot = 0; slot < usableSlots; slot++) {
            if (input.wasKeyPressed(KeyEvent.VK_1 + slot) && player.useItem(slot)) {
                printInventory();
            }
        }
    }
    /**
     * Loads the animation of every configured item that defines one.
     */
    private void loadWeaponOverlays() {
        for (Item item : configuredItems.values()) {
            String folder = item.info().animationPath();
            if (!folder.isEmpty()) {
                weaponOverlays.computeIfAbsent(folder, FrameSequenceOverlay::new);
            }
        }
    }

    /**
     * Chooses the swing animation. The equipped weapon's animation takes
     * priority over the character's default.
     *
     * @return the animation, or null if neither has one
     */
    private MeleeOverlay currentMeleeOverlay() {
        EquipmentItem weapon = player.getEquipment().get(EquipmentSlot.MAIN_HAND);
        MeleeOverlay overlay = weapon == null ? null
                : weaponOverlays.get(weapon.info().animationPath());
        return overlay != null ? overlay : MELEE_OVERLAYS.get(player.getClass());
    }

    /**
     * Prints health and inventory contents to the console while no inventory window exists.
     */
    private void printInventory() {
        Inventory inventory = player.getInventory();
        System.out.println("HP " + player.getHealth() + "/" + player.getMaxHealth()
                + " | Slots " + inventory.occupiedSlots() + "/" + inventory.capacity());
        for (int slot = 0; slot < inventory.capacity(); slot++) {
            ItemStack stack = inventory.get(slot);
            if (stack != null) {
                System.out.println("  [" + (slot + 1) + "] " + stack.item().name() + " x" + stack.quantity());
            }
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            EquipmentItem item = player.getEquipment().get(slot);
            if (item != null) {
                System.out.println("  " + slot + ": " + item.name());
            }
        }
    }

    /**
     * Applies queued UI requests on the game thread and publishes a fresh
     * immutable snapshot to the Swing event-dispatch thread.
     */
    private void processUiCommands() {
        InventoryEquipmentUI.Command command;
        boolean changed = false;
        while ((command = uiCommands.poll()) != null) {
            switch (command.kind()) {
                case USE, EQUIP -> {
                    if (command.from() >= 0 && command.from() < player.getInventory().capacity()) {
                        changed |= player.useItem(command.from());
                    }
                }
                case UNEQUIP -> changed |= player.getEquipment().unequip(command.equipmentSlot());
                case MOVE -> {
                    if (command.from() >= 0 && command.from() < player.getInventory().capacity()
                            && command.to() >= 0 && command.to() < player.getInventory().capacity()) {
                        changed |= player.getInventory().move(command.from(), command.to());
                    }
                }
            }
        }
        if (changed && uiOpen) {
            InventoryEquipmentUI.Snapshot state = createUiSnapshot();
            SwingUtilities.invokeLater(() -> inventoryUi.refresh(state));
        }
    }

    /**
     * Pauses while either UI window is open and resumes only when the UI was
     * responsible for pausing a previously running game.
     */
    private void handleUiLifecycle() {
        if (uiOpen && !uiLifecycleActive) {
            uiLifecycleActive = true;
            uiPauseOwned = !paused;
            if (uiPauseOwned) setPaused(true);
        } else if (!uiOpen && uiLifecycleActive) {
            uiLifecycleActive = false;
            if (uiPauseOwned) setPaused(false);
            uiPauseOwned = false;
        }
    }

    /**
     * Copies player inventory and equipment data for safe presentation on the
     * Swing event-dispatch thread.
     *
     * @return immutable snapshot of the current player state
     */
    private InventoryEquipmentUI.Snapshot createUiSnapshot() {
        Inventory inventory = player.getInventory();
        java.util.List<InventoryEquipmentUI.SlotView> slots = new java.util.ArrayList<>();
        for (int index = 0; index < inventory.capacity(); index++) {
            ItemStack stack = inventory.get(index);
            slots.add(stack == null ? null : toSlotView(stack.item(), stack.quantity()));
        }
        Map<EquipmentSlot, InventoryEquipmentUI.SlotView> equipped = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            EquipmentItem item = player.getEquipment().get(slot);
            if (item != null) equipped.put(slot, toSlotView(item, 1));
        }
        Map<StatType, Double> bonuses = new EnumMap<>(StatType.class);
        for (StatType stat : StatType.values()) bonuses.put(stat, player.getStats().bonus(stat));
        return new InventoryEquipmentUI.Snapshot(slots, equipped, inventory.occupiedSlots(),
                inventory.capacity(), player.getHealth(), player.getMaxHealth(), player.getStatSheet());
    }

    /**
     * Converts an item to a display-only slot value.
     *
     * @param item item to describe
     * @param quantity stack quantity
     * @return immutable display information
     */
    private InventoryEquipmentUI.SlotView toSlotView(Item item, int quantity) {
        String description = item.info() == null ? "" : item.info().description();
        String iconPath = item.info() == null ? "" : item.info().iconPath();
        return new InventoryEquipmentUI.SlotView(item, quantity, item.name(), description,
                iconPath, item.category().name(), item.canApply(player));
    }

    /**
     * Darkens the frame and draws the pause text.
     *
     * @param graphics target graphics context
     */
    private void renderPauseOverlay(Graphics2D graphics) {
        int width = canvas.getWidth();
        int height = canvas.getHeight();
        graphics.setColor(PAUSE_OVERLAY_COLOR);
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(Color.WHITE);
        graphics.setFont(getPauseFont(width));
        int textWidth = graphics.getFontMetrics().stringWidth(PAUSE_TEXT);
        int textHeight = graphics.getFontMetrics().getAscent();
        graphics.drawString(PAUSE_TEXT, (width - textWidth) / 2, (height + textHeight) / 2);
    }

    /**
     * Returns the pause text font, creating a new one only when the size changes.
     *
     * @param canvasWidth current canvas width in pixels
     * @return bold font scaled to the canvas width
     */
    private Font getPauseFont(int canvasWidth) {
        int size = Math.max(MIN_PAUSE_FONT_SIZE, canvasWidth / PAUSE_FONT_WIDTH_DIVISOR);
        if (pauseFont == null || size != pauseFontSize) {
            pauseFont = new Font("Arial", Font.BOLD, size);
            pauseFontSize = size;
        }
        return pauseFont;
    }

    /**
     * Renders the current frame, repeating the draw if the buffer contents are
     * restored or lost, as the BufferStrategy contract requires.
     */
    private void render() {
        if (bufferStrategy == null) {
            return;
        }
        do {
            do {
                Graphics2D graphics = (Graphics2D) bufferStrategy.getDrawGraphics();
                try {
                    drawFrame(graphics);
                } finally {
                    graphics.dispose();
                }
            } while (bufferStrategy.contentsRestored());
            bufferStrategy.show();
        } while (bufferStrategy.contentsLost());
    }

    /**
     * Registers the sprite drawn for each entity type. Unregistered subclasses
     * use the sprite of the nearest registered superclass.
     *
     * @throws UncheckedIOException if a sprite image cannot be read
     */
    private void registerSprites() {
        SpriteRegistry sprites = renderer.getSpriteRegistry();
        try {
            sprites.register(Enemy.class, Sprite.load(SLIME_SPRITE_PATH), SLIME_SIZE_SCALE);
            sprites.register(ThrowingKnives.class, new SpriteStyle(
                    Sprite.load(KNIFE_SPRITE_PATH).rotatedClockwise(),
                    KNIFE_SIZE_SCALE,
                    KNIFE_HEIGHT_ABOVE_FLOOR,
                    new SpriteStyle.Foreshortening(
                            Sprite.square(KNIFE_END_ON_SIZE, KNIFE_END_ON_COLOR),
                            KNIFE_END_ON_THRESHOLD,
                            KNIFE_END_ON_SCALE)));
            sprites.register(SlingShotStone.class,
                    new SpriteStyle(Sprite.circle(16, 0x808080), 0.75, 0.35, null));
            if (!HEAL_SPRITE_PATH.isBlank()) {
                sprites.register(HealPickup.class, Sprite.load(HEAL_SPRITE_PATH), PICKUP_SIZE_SCALE);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read a sprite image.", e);
        }
        sprites.register(Pickup.class,
                Sprite.diamond(PICKUP_PLACEHOLDER_SIZE, PICKUP_PLACEHOLDER_COLOR),
                PICKUP_SIZE_SCALE);
        sprites.register(MoonlightArc.class,
                new SpriteStyle(Sprite.arc(64, 16, 0x168CFF), 1.0, 0.35, null));
        sprites.register(ArchedProjectile.Horizontal.class,
                new SpriteStyle(Sprite.arc(64, 16, 0x66CCFF), 1.0, 0.35, null));
        sprites.register(ArchedProjectile.Vertical.class,
                new SpriteStyle(Sprite.arc(64, 16, 0x3366FF).rotatedClockwise(), 0.8, 0.0, null));
    }

    /**
     * Draws the world, the melee swing, and the pause overlay when paused.
     *
     * @param graphics target graphics context
     */
    private void drawFrame(Graphics2D graphics) {
        renderer.render(graphics, player, map, entityManager.getEntities(),
                canvas.getWidth(), canvas.getHeight());
        double swing = player.getSwingProgress();
        MeleeOverlay overlay = currentMeleeOverlay();
        if (swing >= 0 && overlay != null) {
            overlay.draw(graphics, swing, canvas.getWidth(), canvas.getHeight());
        }
        if (paused) {
            renderPauseOverlay(graphics);
        }
    }

    /**
     * Calculates FPS once per second.
     */
    private void updateFPS() {
        framesThisSecond++;
        long currentTime = System.nanoTime();
        if (currentTime - fpsSampleStart >= 1_000_000_000L) {
            fps = framesThisSecond;
            framesThisSecond = 0;
            fpsSampleStart = currentTime;
        }
    }

    /**
     * Returns the frame rate measured over the last full second.
     *
     * @return frames per second
     */
    public int getFPS() {
        return fps;
    }
}