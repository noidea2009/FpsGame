package engine;

import item.EquipmentItem;
import item.Item;
import player.EquipmentSlot;
import player.StatType;
import resource.ResourceLoader;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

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
    private static final int ICON_SIZE = 64;

    /** A read-only description of one inventory or equipment slot. */
    public record SlotView(Item item, int quantity, String name, String description,
                           String iconPath, String category, boolean usable) { }

    /** Immutable state copied from the game thread for Swing presentation. */
    public record Snapshot(List<SlotView> inventory, Map<EquipmentSlot, SlotView> equipment,
                           int occupied, int capacity, int health, int maxHealth,
                           Map<StatType, Double> bonuses) {
        public Snapshot {
            inventory = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(inventory));
            equipment = Map.copyOf(equipment);
            bonuses = Map.copyOf(bonuses);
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
    private Snapshot snapshot;
    private int selectedInventory = -1;
    private EquipmentSlot selectedEquipment;

    /**
     * Creates the UI controller.
     *
     * @param commandSink receives game actions for execution on the game thread
     * @param openStateSink receives whether at least one window remains open
     */
    public InventoryEquipmentUI(Consumer<Command> commandSink, Consumer<Boolean> openStateSink) {
        this.commandSink = commandSink;
        this.openStateSink = openStateSink;
    }

    /** Opens or closes the inventory window. Must be called on the EDT. */
    public void toggleInventory(Snapshot state) {
        requireEdt();
        snapshot = state;
        if (inventoryFrame != null && inventoryFrame.isDisplayable()) {
            inventoryFrame.dispose();
            inventoryFrame = null;
            notifyOpenState();
        } else {
            inventoryFrame = createFrame("Inventory", 690, 570);
            inventoryFrame.add(buildInventoryPanel());
            installCloseListener(inventoryFrame, true);
            inventoryFrame.setVisible(true);
            notifyOpenState();
        }
    }

    /** Opens or closes the equipment window. Must be called on the EDT. */
    public void toggleEquipment(Snapshot state) {
        requireEdt();
        snapshot = state;
        if (equipmentFrame != null && equipmentFrame.isDisplayable()) {
            equipmentFrame.dispose();
            equipmentFrame = null;
            notifyOpenState();
        } else {
            equipmentFrame = createFrame("Equipment", 560, 610);
            equipmentFrame.add(buildEquipmentPanel());
            installCloseListener(equipmentFrame, false);
            equipmentFrame.setVisible(true);
            notifyOpenState();
        }
    }

    /** Rebuilds visible window contents using a fresh game-thread snapshot. */
    public void refresh(Snapshot state) {
        requireEdt();
        snapshot = state;
        if (inventoryFrame != null && inventoryFrame.isDisplayable()) {
            inventoryFrame.getContentPane().removeAll();
            inventoryFrame.add(buildInventoryPanel());
            inventoryFrame.revalidate();
            inventoryFrame.repaint();
        }
        if (equipmentFrame != null && equipmentFrame.isDisplayable()) {
            equipmentFrame.getContentPane().removeAll();
            equipmentFrame.add(buildEquipmentPanel());
            equipmentFrame.revalidate();
            equipmentFrame.repaint();
        }
    }

    /** Reports whether either window is currently visible. */
    public boolean isAnyOpen() {
        return (inventoryFrame != null && inventoryFrame.isDisplayable())
                || (equipmentFrame != null && equipmentFrame.isDisplayable());
    }

    private JFrame createFrame(String title, int width, int height) {
        JFrame frame = new JFrame(title);
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setSize(width, height);
        frame.setLocationByPlatform(true);
        frame.getContentPane().setBackground(BACKGROUND);
        installWindowShortcuts(frame);
        return frame;
    }

    private void installWindowShortcuts(JFrame frame) {
        JRootPane root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("pressed I"), "toggleInventory");
        root.getActionMap().put("toggleInventory", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { toggleInventory(snapshot); }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("pressed C"), "toggleEquipment");
        root.getActionMap().put("toggleEquipment", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { toggleEquipment(snapshot); }
        });
    }

    private void installCloseListener(JFrame frame, boolean inventory) {
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent event) {
                if (inventory) inventoryFrame = null;
                else equipmentFrame = null;
                notifyOpenState();
            }
        });
    }

    private void notifyOpenState() {
        openStateSink.accept(isAnyOpen());
    }

    private JPanel buildInventoryPanel() {
        JPanel root = panel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JLabel header = heading("INVENTORY  •  " + snapshot.occupied() + " / " + snapshot.capacity());
        root.add(header, BorderLayout.NORTH);

        JPanel body = panel(new BorderLayout(12, 0));
        JPanel grid = new JPanel(new GridLayout(0, 4, 7, 7));
        grid.setOpaque(false);
        for (int i = 0; i < snapshot.inventory().size(); i++) {
            final int slot = i;
            SlotView view = snapshot.inventory().get(i);
            JButton cell = slotButton(view, selectedInventory == i);
            cell.addActionListener(event -> {
                selectedInventory = slot;
                refresh(snapshot);
            });
            cell.setToolTipText(view == null ? "Empty slot" : view.name() + " ×" + view.quantity());
            cell.setComponentPopupMenu(inventoryMenu(slot, view));
            grid.add(cell);
        }
        JScrollPane scroll = new JScrollPane(grid);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BACKGROUND);
        body.add(scroll, BorderLayout.CENTER);
        body.add(buildItemDetails(selectedInventory), BorderLayout.EAST);
        root.add(body, BorderLayout.CENTER);
        return root;
    }

    private JPopupMenu inventoryMenu(int index, SlotView view) {
        JPopupMenu menu = new JPopupMenu();
        if (view != null) {
            JMenuItem use = new JMenuItem("Use");
            use.setEnabled(view.item().category() == item.ItemCategory.CONSUMABLE && view.usable());
            use.addActionListener(event -> commandSink.accept(new Command(Command.Kind.USE, index, -1, null)));
            menu.add(use);
            if (view.item() instanceof EquipmentItem equipmentItem) {
                JMenuItem equip = new JMenuItem("Equip");
                equip.addActionListener(event -> commandSink.accept(
                        new Command(Command.Kind.EQUIP, index, -1, equipmentItem.equipment().slot())));
                menu.add(equip);
            }
            JMenuItem move = new JMenuItem("Move to slot…");
            move.addActionListener(event -> {
                String target = JOptionPane.showInputDialog(inventoryFrame, "Destination slot (1–" + snapshot.capacity() + "):");
                try {
                    int to = Integer.parseInt(target) - 1;
                    if (to >= 0 && to < snapshot.capacity() && to != index) {
                        commandSink.accept(new Command(Command.Kind.MOVE, index, to, null));
                    }
                } catch (NumberFormatException ignored) { }
            });
            menu.add(move);
        }
        return menu;
    }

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
        use.setEnabled(view.item().category() == item.ItemCategory.CONSUMABLE);
        use.addActionListener(event -> commandSink.accept(new Command(Command.Kind.USE, index, -1, null)));
        actions.add(use);
        if (view.item() instanceof EquipmentItem equipmentItem) {
            JButton equip = new JButton("Equip");
            equip.addActionListener(event -> commandSink.accept(
                    new Command(Command.Kind.EQUIP, index, -1, equipmentItem.equipment().slot())));
            actions.add(equip);
        }
        details.add(actions, BorderLayout.SOUTH);
        return details;
    }

    private JPanel buildEquipmentPanel() {
        JPanel root = panel(new BorderLayout(10, 10));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        root.add(heading("EQUIPMENT  •  CHARACTER"), BorderLayout.NORTH);
        JPanel center = panel(new GridLayout(2, 2, 10, 10));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            SlotView view = snapshot.equipment().get(slot);
            JPanel cell = panel(new BorderLayout(6, 6));
            cell.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(GOLD.darker()), BorderFactory.createEmptyBorder(10, 10, 10, 10)));
            cell.add(heading(slotLabel(slot)), BorderLayout.NORTH);
            JButton item = slotButton(view, selectedEquipment == slot);
            item.addActionListener(event -> {
                selectedEquipment = slot;
                refresh(snapshot);
            });
            cell.add(item, BorderLayout.CENTER);
            if (view != null) {
                JButton unequip = new JButton("Unequip");
                unequip.addActionListener(event -> commandSink.accept(
                        new Command(Command.Kind.UNEQUIP, -1, -1, slot)));
                cell.add(unequip, BorderLayout.SOUTH);
            }
            center.add(cell);
        }
        root.add(center, BorderLayout.CENTER);
        root.add(buildStatsPanel(), BorderLayout.SOUTH);
        return root;
    }

    private JPanel buildStatsPanel() {
        JPanel stats = panel(new GridLayout(0, 2, 5, 3));
        stats.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(GOLD.darker()), "PLAYER STATS"));
        stats.add(label("Health"));
        stats.add(label(snapshot.health() + " / " + snapshot.maxHealth()));
        for (StatType type : StatType.values()) {
            double value = snapshot.bonuses().getOrDefault(type, 0.0);
            if (type == StatType.DAMAGE_REDUCTION) value = Math.min(0.75, value);
            stats.add(label(statLabel(type)));
            boolean wholeAmount = type == StatType.FLAT_DAMAGE || type == StatType.PIERCE || type == StatType.BOUNCE;
            stats.add(label(wholeAmount ? String.format("%+.0f", value) : String.format("%+.0f%%", value * 100.0)));
        }
        return stats;
    }

    private static JButton slotButton(SlotView view, boolean selected) {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(82, 82));
        button.setBackground(PANEL);
        button.setForeground(TEXT);
        button.setFocusPainted(false);
        Border line = BorderFactory.createLineBorder(selected ? GOLD : new Color(75, 78, 88), selected ? 2 : 1);
        button.setBorder(line);
        if (view == null) {
            button.setText("—");
        } else {
            button.setIcon(IconCache.icon(view.iconPath()));
            button.setText(view.quantity() > 1 ? "×" + view.quantity() : "");
            button.setHorizontalTextPosition(SwingConstants.CENTER);
            button.setVerticalTextPosition(SwingConstants.BOTTOM);
        }
        return button;
    }

    private static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(BACKGROUND);
        panel.setForeground(TEXT);
        return panel;
    }

    private static JLabel heading(String text) {
        JLabel label = label(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
        label.setForeground(GOLD);
        return label;
    }

    private static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        return label;
    }

    private static String slotLabel(EquipmentSlot slot) {
        return switch (slot) {
            case MAIN_HAND -> "MAIN HAND";
            case HELMET -> "HELMET";
            case CHEST -> "CHEST";
            case BOOTS -> "BOOTS";
        };
    }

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

    private static void requireEdt() {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Swing UI must be accessed on the event-dispatch thread.");
        }
    }

    /** Loads each icon once and substitutes a neutral tile for missing assets. */
    private static final class IconCache {
        private static final Map<String, ImageIcon> CACHE = new java.util.HashMap<>();
        private static final ImageIcon PLACEHOLDER = createPlaceholder();

        private static ImageIcon icon(String path) {
            if (path == null || path.isBlank()) return PLACEHOLDER;
            return CACHE.computeIfAbsent(path, key -> {
                try {
                    BufferedImage image;
                    try (var stream = ResourceLoader.open(key)) {
                        image = ImageIO.read(stream);
                    }
                    if (image == null) return PLACEHOLDER;
                    double scale = Math.min((double) ICON_SIZE / image.getWidth(), (double) ICON_SIZE / image.getHeight());
                    int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
                    int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
                    Image scaled = image.getScaledInstance(width, height, Image.SCALE_SMOOTH);
                    return new ImageIcon(scaled);
                } catch (IOException | RuntimeException exception) {
                    System.err.println("Unable to load item icon '" + key + "': " + exception.getMessage());
                    return PLACEHOLDER;
                }
            });
        }

        private static ImageIcon createPlaceholder() {
            BufferedImage image = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setColor(new Color(70, 73, 82));
            graphics.fillRoundRect(2, 2, ICON_SIZE - 4, ICON_SIZE - 4, 8, 8);
            graphics.setColor(GOLD.darker());
            graphics.drawRoundRect(2, 2, ICON_SIZE - 4, ICON_SIZE - 4, 8, 8);
            graphics.dispose();
            return new ImageIcon(image);
        }
    }
}
