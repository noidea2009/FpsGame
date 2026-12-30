package engine;

import entity.*;
import graphics.*;
import input.InputHandler;
import input.MouseCapture;
import map.MapLoader;
import map.WorldMap;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferStrategy;
import java.io.IOException;
import java.io.UncheckedIOException;
import item.*;
import player.*;
import player.Sakuya;
import util.CollisionDetector;
import java.awt.event.MouseEvent;
import java.util.Map;

/**
 * Main game engine.
 *
 * Handles:
 * - Game initialization
 * - Input
 * - Update loop
 * - Rendering
 * - Frame timing
 * - Pause handling
 * - Program shutdown
 */
public class Engine {

    private static final double MAX_DELTA_TIME = 0.25;
    private static final long SLEEP_PRECISION_MARGIN_NANOS = 2_000_000L;

    private static final int BUFFER_COUNT = 2;
    private static final int MAX_BUFFER_RETRIES = 3;

    private static final int TARGET_FPS = 60;

    /** Internal render height in pixels; render width follows the window's aspect ratio. */
    private static final int RENDER_HEIGHT = 480;

    /** Horizontal field of view, in radians. */
    private static final double FIELD_OF_VIEW = Math.toRadians(60.0);

    /** Player movement speed, in tiles per second. */
    private static final double PLAYER_MOVE_SPEED = 3.125;

    /** Player keyboard rotation speed, in radians per second. */
    private static final double PLAYER_ROTATION_SPEED = 1.5;

    /** Player facing angle at spawn, in radians. */
    private static final double PLAYER_START_ANGLE = 0.0;

    /** Filesystem or classpath location of the map file loaded at startup. */
    private static final String MAP_FILE_PATH = "maps/level1.txt";

    /** Filesystem or classpath location of the wall texture loaded at startup. */
    private static final String WALL_TEXTURE_PATH = "Textures/scifiwall_white_s42.png";

    /** Side length, in source pixels, of the panel cropped from the wall texture. */
    private static final int WALL_PANEL_SIZE = 170;

    private static final Color PAUSE_OVERLAY_COLOR = new Color(0, 0, 0, 140);
    private static final String PAUSE_TEXT = "PAUSED";
    private static final int MIN_PAUSE_FONT_SIZE = 24;
    private static final int PAUSE_FONT_WIDTH_DIVISOR = 25;

    private final Canvas canvas;

    private BufferStrategy bufferStrategy;

    private volatile boolean running;
    private volatile boolean paused;

    private int fps;
    private long fpsSampleStart;
    private int framesThisSecond;

    private WorldMap map;
    private Sakuya player;
    private RaycasterRenderer renderer;
    private InputHandler input;
    private MouseCapture mouseCapture;

    private Font pauseFont;
    private int pauseFontSize = -1;

    /** entity related */
    private static final int INTERACT_KEY = KeyEvent.VK_E;
    private static final int TEST_ENEMY_HEALTH = 30;
    private static final double TEST_ENEMY_SPEED = 1.5;
    private static final double TEST_ENEMY_ATTACK_RANGE = 1.0;
    /** Distances, in tiles, ahead of the spawn point at which test entities are placed. */
    private static final double TEST_ENEMY_OFFSET = 2.0;
    /** Sakuya realted */
    /** Filesystem or classpath location of the knife sprite; the image shows the knife upright, tip pointing up. */
    private static final String KNIFE_SPRITE_PATH = "Textures/knife_blue.png";

    /** Drawn knife length divided by its hitbox diameter. */
    private static final double KNIFE_SIZE_SCALE = 2.0;

    /** Height, in tiles, of the knife sprite's bottom edge above the floor. */
    private static final double KNIFE_HEIGHT_ABOVE_FLOOR = 0.3;

    /** Apparent length factor below which the knife is drawn as a square. */
    private static final double KNIFE_END_ON_THRESHOLD = 0.2;

    /** Square height divided by the full knife sprite height. */
    private static final double KNIFE_END_ON_SCALE = 0.25;

    /** Side length, in pixels, of the end-on square sprite. */
    private static final int KNIFE_END_ON_SIZE = 4;

    /** Fill color of the end-on square, packed 0xRRGGBB. */
    private static final int KNIFE_END_ON_COLOR = 0x808080;

    private EntityManager entityManager;


    /** Filesystem or classpath location of the slime enemy sprite. */
    private static final String SLIME_SPRITE_PATH = "Textures/enemy_1007_slime-0.png";

    /** Drawn slime width divided by its hitbox diameter; below 1.0 draws the sprite smaller than the hitbox. */
    private static final double SLIME_SIZE_SCALE = 3.0;

    /** Width and height, in pixels, of the placeholder shape drawn for pickups. */
    private static final int PICKUP_PLACEHOLDER_SIZE = 32;

    /** Fill color of the pickup placeholder, packed 0xRRGGBB. */
    private static final int PICKUP_PLACEHOLDER_COLOR = 0xFFD700;

    /** Drawn pickup width divided by its hitbox diameter. */
    private static final double PICKUP_SIZE_SCALE = 1.0;

    private static final String HEAL_SPRITE_PATH = "Textures/heal.png";

    private static final double HEAL_SIZE_SCALE = 1.0;
    // Imports: graphics.* is already present; add java.util.Map and java.awt.Color if missing.
    private static final Map<Class<? extends Player>, MeleeOverlay> MELEE_OVERLAYS = Map.of(
            Sakuya.class, new FrameSequenceOverlay("Textures/sakuya_melee", 10));    /**
     * Creates the engine, loading the map and textures and wiring up input.
     *
     * @param canvas rendering surface that also receives keyboard and mouse input
     * @throws UncheckedIOException if the map file or wall texture cannot be read
     */
    public Engine(Canvas canvas) {
        this.canvas = canvas;
        this.fps = TARGET_FPS;

        initScene();
        mouseCapture = new MouseCapture(canvas, input);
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

        player = new Sakuya(
                mapData.spawnX(),
                mapData.spawnY(),
                PLAYER_START_ANGLE,
                PLAYER_MOVE_SPEED,
                PLAYER_ROTATION_SPEED
        );
        entityManager = new EntityManager(player, map);
        spawnTestEntities();
        renderer = new RaycasterRenderer(RENDER_HEIGHT, FIELD_OF_VIEW);
        registerSprites(); //must come after renderer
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
            throw new IllegalStateException(
                    "Unable to create BufferStrategy."
            );
        }
    }

    /**
     * Main game loop.
     */
    private void gameLoop() {

        long previousTime = System.nanoTime();

        final long targetFrameTime =
                1_000_000_000L / TARGET_FPS;

        while (running) {

            long currentTime = System.nanoTime();

            double deltaTime =
                    (currentTime - previousTime)
                            / 1_000_000_000.0;

            previousTime = currentTime;

            deltaTime =
                    Math.min(
                            deltaTime,
                            MAX_DELTA_TIME
                    );

            handleInput();

            update(deltaTime);

            render();

            // Releasing the mouse on pause clears the captured state, so no separate pause check is needed.
            if (mouseCapture.isCaptured()) {
                mouseCapture.recenter();
            }

            updateFPS();

            long frameTime =
                    System.nanoTime() - currentTime;

            long remainingNanos =
                    targetFrameTime - frameTime;

            if (remainingNanos >
                    SLEEP_PRECISION_MARGIN_NANOS) {

                try {

                    long sleepMillis =
                            (remainingNanos -
                                    SLEEP_PRECISION_MARGIN_NANOS)
                                    / 1_000_000L;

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
     * Starts a new input frame and applies engine-level input: ESC toggles
     * pause, and losing window focus pauses automatically.
     */
    private void handleInput() {
        input.beginFrame();
        boolean focusLost = input.consumeFocusLost();

        if (input.wasKeyPressed(KeyEvent.VK_ESCAPE)) {
            setPaused(!paused);
        } else if (focusLost) {
            setPaused(true);
        }
    }

    /**
     * Updates all game objects.
     *
     * @param deltaTime elapsed time since the previous frame, in seconds
     */
    private void update(double deltaTime) {

        if (paused) {
            return;
        }

        player.update(
                map,
                input,
                deltaTime
        );
        handlePlayerActions(deltaTime);
        entityManager.update(deltaTime);
    }
    /**
     * Places one enemy and one pickup in front of the spawn point for testing.
     */
    private void spawnTestEntities() {
        addIfFree(new Slime(player.getX() + TEST_ENEMY_OFFSET, player.getY(),
                TEST_ENEMY_HEALTH, TEST_ENEMY_SPEED, TEST_ENEMY_ATTACK_RANGE));
        double x = player.getX();
        double y = player.getY();
        addIfFree(new ItemPickup(x + 1, y, new AttackModeItem("Blade", AttackMode.MELEE)));
        addIfFree(new ItemPickup(x, y + 1, new EquipmentItem(new Equipment("Swift boots",
                java.util.Map.of(StatType.MOVE_SPEED, 0.10)))));
        addIfFree(new HealPickup(x + 1, y + 1, new HealItem("Medkit", 25)));}

    /**
     * Adds an entity only if its position is free of walls.
     *
     * @param entity entity to add
     */
    private void addIfFree(Entity entity) {
        if (CollisionDetector.canMoveTo(entity.getX(), entity.getY(), entity.getRadius(), map)) {
            entityManager.addEntity(entity);
        } else {
            System.err.println("Test entity not spawned; blocked at "
                    + entity.getX() + ", " + entity.getY());
        }
    }

    /**
     * Results are printed to the console while no HUD exists.
     *
     * @param deltaTime elapsed time since the previous frame, in seconds
     */
    private void handlePlayerActions(double deltaTime) {

        if (input.isMouseButtonDown(MouseEvent.BUTTON1)) {
            player.attack(entityManager);        }


        if (input.wasKeyPressed(INTERACT_KEY)) {
            Interactable used = player.interact(entityManager);
            if (used != null) {
                System.out.println("Interacted with " + used.getClass().getSimpleName());
            }
        }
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

        graphics.fillRect(
                0,
                0,
                width,
                height
        );

        graphics.setColor(Color.WHITE);
        graphics.setFont(getPauseFont(width));

        int textWidth =
                graphics.getFontMetrics()
                        .stringWidth(PAUSE_TEXT);

        int textHeight =
                graphics.getFontMetrics()
                        .getAscent();

        graphics.drawString(
                PAUSE_TEXT,
                (width - textWidth) / 2,
                (height + textHeight) / 2
        );
    }

    /**
     * Returns the pause text font for a canvas width, creating a new font only
     * when the size changes instead of on every frame.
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
     * Renders the current frame. The draw is repeated if the back buffer
     * contents were restored mid-draw, and the whole frame is repeated if the
     * buffer contents were lost before display, as the BufferStrategy contract requires.
     */
    private void render() {

        if (bufferStrategy == null) {
            return;
        }

        do {
            do {
                Graphics2D graphics =
                        (Graphics2D) bufferStrategy.getDrawGraphics();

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
     * Registers the sprite drawn for each entity type. Enemy subclasses without
     * their own registration use the Enemy sprite. Pickups use a placeholder shape.
     * Knives are drawn side-on along their heading and as a gray square when
     * pointing at the viewer.
     *
     * @throws UncheckedIOException if a sprite image cannot be read
     */
    private void registerSprites() {
        SpriteRegistry sprites = renderer.getSpriteRegistry();

        try {
            sprites.register(
                    Enemy.class,
                    Sprite.load(SLIME_SPRITE_PATH),
                    SLIME_SIZE_SCALE
            );

            sprites.register(
                    ThrowingKnives.class,
                    new SpriteStyle(
                            Sprite.load(KNIFE_SPRITE_PATH).rotatedClockwise(),
                            KNIFE_SIZE_SCALE,
                            KNIFE_HEIGHT_ABOVE_FLOOR,
                            new SpriteStyle.Foreshortening(
                                    Sprite.square(KNIFE_END_ON_SIZE, KNIFE_END_ON_COLOR),
                                    KNIFE_END_ON_THRESHOLD,
                                    KNIFE_END_ON_SCALE
                            )
                    )
            );

            sprites.register(
                    HealPickup.class,
                    Sprite.load(HEAL_SPRITE_PATH),
                    HEAL_SIZE_SCALE
            );

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Failed to read a sprite image.", e
            );
        }

        sprites.register(
                Pickup.class,
                Sprite.diamond(PICKUP_PLACEHOLDER_SIZE, PICKUP_PLACEHOLDER_COLOR),
                PICKUP_SIZE_SCALE
        );
    }
    /**
     * Draws the world, and the pause overlay when paused. The renderer
     * covers the whole canvas, so no separate clear is needed.
     *
     * @param graphics target graphics context
     */
    private void drawFrame(Graphics2D graphics) {
        renderer.render(graphics, player, map, entityManager.getEntities(),
                canvas.getWidth(), canvas.getHeight());
        double swing = player.getSwingProgress();
        if (swing >= 0) {
            MELEE_OVERLAYS.get(player.getClass())
                    .draw(graphics, swing, canvas.getWidth(), canvas.getHeight());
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