package engine;

import item.EquipmentItem;
import item.Item;
import item.ItemCategory;
import player.EquipmentSlot;
import player.StatSheet;
import player.StatType;
import resource.ResourceLoader;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Owns the independent inventory and equipment windows. All Swing components
 * are created and updated on the event-dispatch thread; game mutations are
 * forwarded to the engine through immutable commands.
 */
public final class InventoryEquipmentUI {
    private static final Color BACKGROUND = new Color(27, 29, 35);
    private static final Color PANEL = new Color(40, 43, 51);
    private static final Color GOLD = new Color(205, 166, 75);
    private static final Color TEXT = new Color(230, 225, 211);
    /** Side length of every item cell and icon, in pixels. */
    private static final int SLOT_SIZE = 64;
    private static final int SLOT_GAP = 7;
    private static final int GRID_COLUMNS = 4;

    /** A read-only description of one inventory or equipment slot. */
    public record SlotView(Item item, int quantity, String name, String description,
                           String iconPath, String category, boolean usable) { }

    /** Immutable state copied from the game thread for Swing presentation. */
    public record Snapshot(List<SlotView> inventory, Map<EquipmentSlot, SlotView> equipment,
                           int occupied, int capacity, int health, int maxHealth,
                           StatSheet stats) {
        /** Copies the collections. */
        public Snapshot {
            inventory = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(inventory));
            equipment = Map.copyOf(equipment);
        }
    }

    /** UI request that the engine executes on its game thread. */
    public record Command(Kind kind, int from, int to, EquipmentSlot equipmentSlot) {
        /** Supported inventory and equipment operations. */
        public enum Kind { USE, EQUIP, UNEQUIP, MOVE }
    }

    private final Consumer<Command> commandSink;
    private final Consumer<Boolean> openStateSink;
    private JFrame inventoryFrame;
    private JFrame equipmentFrame;
    /** Scroll pane of the inventory grid. */
    private JScrollPane inventoryScroll;
    /** Scroll pane of the available-equipment grid; null without a selected slot. */
    private JScrollPane pickerScroll;
    private Snapshot snapshot;
    private int selectedInventory = -1;
    private EquipmentSlot selectedEquipment;

    /**
     * Creates the UI controller.
     *
     * @param commandSink   receives game actions for execution on the game thread
     * @param openStateSink receives whether at least one window remains open
     */
    public InventoryEquipmentUI(Consumer<Command> commandSink, Consumer<Boolean> openStateSink) {
        this.commandSink = commandSink;
        this.openStateSink = openStateSink;
    }

    /**
     * Opens or closes the inventory window. Must be called on the EDT.
     *
     * @param state current player state
     */
    public void toggleInventory(Snapshot state) {
        requireEdt();
        snapshot = state;
        if (inventoryFrame != null && inventoryFrame.isDisplayable()) {
            inventoryFrame.dispose();
            inventoryFrame = null;
        } else {
            inventoryFrame = createFrame("Inventory", 570, 570);
            inventoryFrame.add(buildInventoryPanel());
            installCloseListener(inventoryFrame, true);
            inventoryFrame.setVisible(true);
        }
        notifyOpenState();
    }

    /**
     * Opens or closes the equipment window. Must be called on the EDT.
     *
     * @param state current player state
     */
    public void toggleEquipment(Snapshot state) {
        requireEdt();
        snapshot = state;
        if (equipmentFrame != null && equipmentFrame.isDisplayable()) {
            equipmentFrame.dispose();
            equipmentFrame = null;
        } else {
            equipmentFrame = createFrame("Equipment", 680, 610);
            equipmentFrame.add(buildEquipmentPanel());
            installCloseListener(equipmentFrame, false);
            equipmentFrame.setVisible(true);
        }
        notifyOpenState();
    }

    /**
     * Rebuilds visible window contents from a fresh game-thread snapshot.
     *
     * @param state current player state
     */
    public void refresh(Snapshot state) {
        requireEdt();
        snapshot = state;
        rebuild(inventoryFrame, this::buildInventoryPanel, () -> inventoryScroll);
        rebuild(equipmentFrame, this::buildEquipmentPanel, () -> pickerScroll);
    }

    /**
     * Reports whether either window is currently open.
     *
     * @return true if a window is displayable
     */
    public boolean isAnyOpen() {
        return (inventoryFrame != null && inventoryFrame.isDisplayable())
                || (equipmentFrame != null && equipmentFrame.isDisplayable());
    }

    /**
     * Replaces the contents of an open window and keeps the scroll position.
     *
     * @param frame   window to rebuild; ignored if not open
     * @param builder creates the new contents
     * @param scroll  supplies the window's scroll pane, which may be null
     */
    private void rebuild(JFrame frame, Supplier<JPanel> builder, Supplier<JScrollPane> scroll) {
        if (frame == null || !frame.isDisplayable()) {
            return;
        }
        JScrollPane previous = scroll.get();
        int position = previous == null ? 0 : previous.getVerticalScrollBar().getValue();
        frame.getContentPane().removeAll();
        frame.add(builder.get());
        frame.validate();
        JScrollPane current = scroll.get();
        if (current != null) {
            current.getVerticalScrollBar().setValue(position);
        }
        frame.repaint();
    }

    /**
     * Creates a styled window with the toggle shortcuts installed.
     *
     * @param title  window title
     * @param width  window width, in pixels
     * @param height window height, in pixels
     * @return the new window
     */
    private JFrame createFrame(String title, int width, int height) {
        JFrame frame = new JFrame(title);
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setSize(width, height);
        frame.setLocationByPlatform(true);
        frame.getContentPane().setBackground(BACKGROUND);
        installWindowShortcuts(frame);
        return frame;
    }

    /**
     * Binds the I and C keys inside a window.
     *
     * @param frame window receiving the shortcuts
     */
    private void installWindowShortcuts(JFrame frame) {
        bindKey(frame, "pressed I", () -> toggleInventory(snapshot));
        bindKey(frame, "pressed C", () -> toggleEquipment(snapshot));
    }

    /**
     * Binds one window-wide key stroke to an action.
     *
     * @param frame  window receiving the binding
     * @param stroke key stroke description
     * @param action action to run
     */
    private static void bindKey(JFrame frame, String stroke, Runnable action) {
        JRootPane root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke), stroke);
        root.getActionMap().put(stroke, new AbstractAction() {
            /** {@inheritDoc} */
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                action.run();
            }
        });
    }

    /**
     * Clears the window reference and reports the open state on close.
     *
     * @param frame     window to watch
     * @param inventory true for the inventory window
     */
    private void installCloseListener(JFrame frame, boolean inventory) {
        frame.addWindowListener(new WindowAdapter() {
            /** {@inheritDoc} */
            @Override public void windowClosed(WindowEvent event) {
                // A replaced window can report closing late, so only the current one is cleared.
                if (inventory && inventoryFrame == frame) inventoryFrame = null;
                else if (!inventory && equipmentFrame == frame) equipmentFrame = null;
                notifyOpenState();
            }
        });
    }

    /** Sends the current open state to the engine. */
    private void notifyOpenState() {
        openStateSink.accept(isAnyOpen());
    }

    /**
     * Builds the inventory window contents.
     *
     * @return the root panel
     */
    private JPanel buildInventoryPanel() {
        JPanel root = panel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        root.add(heading("INVENTORY  •  " + snapshot.occupied() + " / " + snapshot.capacity()),
                BorderLayout.NORTH);

        JPanel grid = grid();
        for (int i = 0; i < snapshot.inventory().size(); i++) {
            final int slot = i;
            SlotView view = snapshot.inventory().get(i);
            JButton cell = slotButton(view, selectedInventory == i);
            cell.addActionListener(event -> {
                selectedInventory = slot;
                refresh(snapshot);
            });
            cell.setComponentPopupMenu(inventoryMenu(slot, view));
            grid.add(cell);
        }
        inventoryScroll = scrollable(grid);
        root.add(inventoryScroll, BorderLayout.CENTER);
        root.add(buildItemDetails(selectedInventory), BorderLayout.EAST);
        return root;
    }

    /**
     * Builds the right-click menu of an inventory cell.
     *
     * @param index inventory slot index
     * @param view  slot contents, or null if empty
     * @return the menu, without entries for an empty slot
     */
    private JPopupMenu inventoryMenu(int index, SlotView view) {
        JPopupMenu menu = new JPopupMenu();
        if (view == null) {
            return menu;
        }
        JMenuItem use = new JMenuItem("Use");
        use.setEnabled(canUse(view));
        use.addActionListener(event -> send(Command.Kind.USE, index, -1, null));
        menu.add(use);
        if (view.item() instanceof EquipmentItem equipmentItem) {
            JMenuItem equip = new JMenuItem("Equip");
            equip.addActionListener(event ->
                    send(Command.Kind.EQUIP, index, -1, equipmentItem.equipment().slot()));
            menu.add(equip);
        }
        JMenuItem move = new JMenuItem("Move to slot…");
        move.addActionListener(event -> {
            String target = JOptionPane.showInputDialog(inventoryFrame,
                    "Destination slot (1–" + snapshot.capacity() + "):");
            try {
                int to = Integer.parseInt(target) - 1;
                if (to >= 0 && to < snapshot.capacity() && to != index) {
                    send(Command.Kind.MOVE, index, to, null);
                }
            } catch (NumberFormatException ignored) {
                // Cancelled or non-numeric input leaves the inventory unchanged.
            }
        });
        menu.add(move);
        return menu;
    }

    /**
     * Builds the side panel describing the selected inventory item.
     *
     * @param index selected slot index, or -1
     * @return the details panel
     */
    private JPanel buildItemDetails(int index) {
        JPanel details = panel(new BorderLayout(8, 8));
        details.setPreferredSize(new Dimension(205, 0));
        details.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        SlotView view = index >= 0 && index < snapshot.inventory().size()
                ? snapshot.inventory().get(index) : null;
        if (view == null) {
            details.add(heading("ITEM DETAILS"), BorderLayout.NORTH);
            details.add(label("Select an item to inspect it."), BorderLayout.CENTER);
            return details;
        }
        JPanel top = panel(new BorderLayout(8, 8));
        top.add(new JLabel(IconCache.icon(view.iconPath())), BorderLayout.WEST);
        JPanel names = panel(new GridLayout(0, 1));
        names.add(heading(view.name()));
        names.add(label(view.category()));
        top.add(names, BorderLayout.CENTER);
        details.add(top, BorderLayout.NORTH);
        JTextArea description = new JTextArea(view.description());
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setForeground(TEXT);
        description.setBackground(PANEL);
        details.add(description, BorderLayout.CENTER);
        JPanel actions = panel(new GridLayout(0, 1, 5, 5));
        JButton use = new JButton("Use");
        use.setEnabled(canUse(view));
        use.addActionListener(event -> send(Command.Kind.USE, index, -1, null));
        actions.add(use);
        if (view.item() instanceof EquipmentItem equipmentItem) {
            JButton equip = new JButton("Equip");
            equip.setEnabled(view.usable());
            equip.addActionListener(event ->
                    send(Command.Kind.EQUIP, index, -1, equipmentItem.equipment().slot()));
            actions.add(equip);
        }
        details.add(actions, BorderLayout.SOUTH);
        return details;
    }

    /**
     * Builds the equipment window contents: equipped slots, the available
     * items for the selected slot, and player stats.
     *
     * @return the root panel
     */
    private JPanel buildEquipmentPanel() {
        JPanel root = panel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        root.add(heading("EQUIPMENT  •  CHARACTER"), BorderLayout.NORTH);
        JPanel slots = panel(new GridLayout(2, 2, 10, 10));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            SlotView view = snapshot.equipment().get(slot);
            JPanel cell = panel(new BorderLayout(6, 6));
            cell.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(GOLD.darker()),
                    BorderFactory.createEmptyBorder(10, 10, 10, 10)));
            cell.add(heading(slotLabel(slot)), BorderLayout.NORTH);
            JButton button = slotButton(view, selectedEquipment == slot);
            button.addActionListener(event -> {
                selectedEquipment = slot;
                refresh(snapshot);
            });
            JPanel holder = panel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            holder.add(button);
            cell.add(holder, BorderLayout.CENTER);
            if (view != null) {
                JButton unequip = new JButton("Unequip");
                unequip.addActionListener(event -> send(Command.Kind.UNEQUIP, -1, -1, slot));
                cell.add(unequip, BorderLayout.SOUTH);
            }
            slots.add(cell);
        }
        root.add(scrollable(slots), BorderLayout.CENTER);
        root.add(buildPickerPanel(), BorderLayout.EAST);
        root.add(buildStatsPanel(), BorderLayout.SOUTH);
        return root;
    }

    /**
     * Builds the grid of inventory items that fit the selected equipment slot.
     * Clicking an item equips it.
     *
     * @return the picker panel
     */
    private JPanel buildPickerPanel() {
        JPanel picker = panel(new BorderLayout(6, 6));
        int width = GRID_COLUMNS * (SLOT_SIZE + SLOT_GAP) + 20;
        picker.setPreferredSize(new Dimension(width, 0));
        pickerScroll = null;
        if (selectedEquipment == null) {
            picker.add(label("Select a slot to see items."), BorderLayout.NORTH);
            return picker;
        }
        picker.add(heading("AVAILABLE  •  " + slotLabel(selectedEquipment)), BorderLayout.NORTH);
        JPanel grid = grid();
        for (int i = 0; i < snapshot.inventory().size(); i++) {
            SlotView view = snapshot.inventory().get(i);
            if (view != null && view.item() instanceof EquipmentItem equipmentItem
                    && equipmentItem.equipment().slot() == selectedEquipment) {
                final int index = i;
                final EquipmentSlot slot = selectedEquipment;
                JButton cell = slotButton(view, false);
                cell.addActionListener(event -> send(Command.Kind.EQUIP, index, -1, slot));
                grid.add(cell);
            }
        }
        if (grid.getComponentCount() == 0) {
            picker.add(label("No matching items in inventory."), BorderLayout.CENTER);
        } else {
            pickerScroll = scrollable(grid);
            picker.add(pickerScroll, BorderLayout.CENTER);
        }
        return picker;
    }

    /**
     * Builds the table of final player stats.
     *
     * @return stats panel
     */
    private JPanel buildStatsPanel() {
        JPanel panel = panel(new GridLayout(0, 2, 5, 3));
        panel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(GOLD.darker()), "PLAYER STATS"));
        StatSheet sheet = snapshot.stats();
        addStat(panel, "Health", snapshot.health() + " / " + snapshot.maxHealth());
        addStat(panel, "Damage", Integer.toString(sheet.damage()));
        addStat(panel, "Attacks per second", String.format("%.2f", sheet.attacksPerSecond()));
        addStat(panel, "Critical chance", String.format("%.0f%%", sheet.critChance() * 100));
        addStat(panel, "Damage reduction", String.format("%.0f%%", sheet.damageReduction() * 100));
        addStat(panel, "Movement speed", String.format("%.2f", sheet.moveSpeed()));
        addStat(panel, "Projectile speed", String.format("%.2f", sheet.projectileSpeed()));
        addStat(panel, "Pierce", Integer.toString(sheet.pierce()));
        addStat(panel, "Bounce", Integer.toString(sheet.bounce()));
        return panel;
    }

    /**
     * Adds one name and value row.
     *
     * @param panel two-column target panel
     * @param name  stat name
     * @param value formatted value
     */
    private static void addStat(JPanel panel, String name, String value) {
        panel.add(label(name));
        panel.add(label(value));
    }
    /**
     * Forwards a command to the engine.
     *
     * @param kind operation
     * @param from source inventory index, or -1
     * @param to   destination inventory index, or -1
     * @param slot equipment slot, or null
     */
    private void send(Command.Kind kind, int from, int to, EquipmentSlot slot) {
        commandSink.accept(new Command(kind, from, to, slot));
    }

    /**
     * Reports whether the Use action applies to an item.
     *
     * @param view slot contents
     * @return true for a consumable that would have an effect
     */
    private static boolean canUse(SlotView view) {
        return view.item().category() == ItemCategory.CONSUMABLE && view.usable();
    }

    /**
     * Creates an empty item grid with a fixed column count.
     *
     * @return the grid panel
     */
    private static JPanel grid() {
        return panel(new GridLayout(0, GRID_COLUMNS, SLOT_GAP, SLOT_GAP));
    }

    /**
     * Wraps content in a scroll pane without stretching it, so cells keep
     * their fixed size. Scroll bars appear only when the content does not fit.
     *
     * @param content component to scroll
     * @return the scroll pane
     */
    private static JScrollPane scrollable(JComponent content) {
        JPanel holder = panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        holder.add(content);
        JScrollPane scroll = new JScrollPane(holder);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(SLOT_SIZE / 2);
        return scroll;
    }

    /**
     * Creates a fixed-size item cell with a tooltip.
     *
     * @param view     slot contents, or null if empty
     * @param selected true to highlight the cell
     * @return the cell
     */
    private static JButton slotButton(SlotView view, boolean selected) {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(SLOT_SIZE, SLOT_SIZE));
        button.setBackground(PANEL);
        button.setForeground(TEXT);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createLineBorder(
                selected ? GOLD : new Color(75, 78, 88), selected ? 2 : 1));
        if (view == null) {
            button.setText("—");
            button.setToolTipText("Empty slot");
        } else {
            button.setIcon(IconCache.icon(view.iconPath()));
            button.setText(view.quantity() > 1 ? "×" + view.quantity() : "");
            button.setToolTipText(view.name() + " ×" + view.quantity());
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
            // A negative gap draws the quantity over the bottom of the icon.
            button.setIconTextGap(-button.getFontMetrics(button.getFont()).getHeight());
        }
        return button;
    }

    /**
     * Creates a panel with the window colors.
     *
     * @param layout panel layout
     * @return the panel
     */
    private static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(BACKGROUND);
        panel.setForeground(TEXT);
        return panel;
    }

    /**
     * Creates a bold gold label.
     *
     * @param text label text
     * @return the label
     */
    private static JLabel heading(String text) {
        JLabel label = label(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
        label.setForeground(GOLD);
        return label;
    }

    /**
     * Creates a standard label.
     *
     * @param text label text
     * @return the label
     */
    private static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        return label;
    }

    /**
     * Returns the display name of an equipment slot.
     *
     * @param slot equipment slot
     * @return display name
     */
    private static String slotLabel(EquipmentSlot slot) {
        return switch (slot) {
            case MAIN_HAND -> "MAIN HAND";
            case HELMET -> "HELMET";
            case CHEST -> "CHEST";
            case BOOTS -> "BOOTS";
        };
    }

    /**
     * Returns the display name of a stat.
     *
     * @param type stat
     * @return display name
     */
    private static String statLabel(StatType type) {
        return switch (type) {
            case FLAT_DAMAGE -> "Flat damage";
            case DAMAGE -> "Damage";
            case CRIT_CHANCE -> "Critical chance";
            case ATTACK_SPEED -> "Attack speed";
            case PROJECTILE_SPEED -> "Projectile speed";
            case PIERCE -> "Pierce";
            case BOUNCE -> "Bounce";
            case MOVE_SPEED -> "Movement speed";
            case MAX_HEALTH -> "Max health";
            case DAMAGE_REDUCTION -> "Damage reduction";
        };
    }

    /**
     * Rejects calls made off the event-dispatch thread.
     *
     * @throws IllegalStateException if the caller is on another thread
     */
    private static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Swing UI must be accessed on the event-dispatch thread.");
        }
    }

    /** Loads each icon once and substitutes a neutral tile for missing assets. */
    private static final class IconCache {
        private static final Map<String, ImageIcon> CACHE = new java.util.HashMap<>();
        private static final ImageIcon PLACEHOLDER = createPlaceholder();

        /**
         * Returns the cached icon for an asset, loading it on first use.
         *
         * @param path asset path; blank for the placeholder
         * @return the icon scaled to fit one cell
         */
        private static ImageIcon icon(String path) {
            if (path == null || path.isBlank()) return PLACEHOLDER;
            return CACHE.computeIfAbsent(path, key -> {
                try {
                    BufferedImage image;
                    try (var stream = ResourceLoader.open(key)) {
                        image = ImageIO.read(stream);
                    }
                    if (image == null) return PLACEHOLDER;
                    double scale = Math.min((double) SLOT_SIZE / image.getWidth(),
                            (double) SLOT_SIZE / image.getHeight());
                    int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
                    int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
                    return new ImageIcon(image.getScaledInstance(width, height, Image.SCALE_SMOOTH));
                } catch (IOException | RuntimeException exception) {
                    System.err.println("Unable to load item icon '" + key + "': " + exception.getMessage());
                    return PLACEHOLDER;
                }
            });
        }

        /**
         * Draws the tile used for missing icons.
         *
         * @return the placeholder icon
         */
        private static ImageIcon createPlaceholder() {
            BufferedImage image = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setColor(new Color(70, 73, 82));
            graphics.fillRoundRect(2, 2, SLOT_SIZE - 4, SLOT_SIZE - 4, 8, 8);
            graphics.setColor(GOLD.darker());
            graphics.drawRoundRect(2, 2, SLOT_SIZE - 4, SLOT_SIZE - 4, 8, 8);
            graphics.dispose();
            return new ImageIcon(image);
        }
    }
}