package player;

import inventory.Inventory;
import item.EquipmentItem;

import java.util.EnumMap;
import java.util.Map;

/**
 * Tracks equipped items and keeps {@link PlayerStats} in step with them.
 * Bonuses are recalculated from the equipped set after every change, so each
 * piece counts exactly once.
 */
public final class EquipmentManager {

    private final Map<EquipmentSlot, EquipmentItem> equipped = new EnumMap<>(EquipmentSlot.class);
    private final Inventory inventory;
    private final PlayerStats stats;
    private final Runnable onChange;

    /**
     * Constructs a manager with every slot empty.
     *
     * @param inventory receives replaced and unequipped items
     * @param stats     bonus totals to maintain
     * @param onChange  action run after the totals are updated
     */
    EquipmentManager(Inventory inventory, PlayerStats stats, Runnable onChange) {
        this.inventory = inventory;
        this.stats = stats;
        this.onChange = onChange;
    }

    /**
     * Returns the item in a slot.
     *
     * @param slot equipment slot
     * @return the equipped item, or null if the slot is empty
     */
    public EquipmentItem get(EquipmentSlot slot) {
        return equipped.get(slot);
    }

    /**
     * Equips an item. The item must already be removed from the inventory,
     * which guarantees a free slot for any replaced piece.
     *
     * @param item item to equip
     */
    public void equip(EquipmentItem item) {
        EquipmentItem previous = equipped.put(item.equipment().slot(), item);
        if (previous != null) {
            inventory.add(previous);
        }
        refresh();
    }

    /**
     * Returns an equipped item to the inventory.
     *
     * @param slot equipment slot
     * @return false if the slot is empty or the inventory is full
     */
    public boolean unequip(EquipmentSlot slot) {
        EquipmentItem item = equipped.get(slot);
        if (item == null || !inventory.add(item)) {
            return false;
        }
        equipped.remove(slot);
        refresh();
        return true;
    }

    /**
     * Returns the attack mode of the main hand item.
     *
     * @return the weapon's mode, or ranged with an empty main hand
     */
    public AttackMode attackMode() {
        EquipmentItem weapon = equipped.get(EquipmentSlot.MAIN_HAND);
        return weapon == null ? AttackMode.RANGED : weapon.equipment().attackMode();
    }

    /** Rebuilds the bonus totals and runs the change action. */
    private void refresh() {
        stats.clear();
        for (EquipmentItem item : equipped.values()) {
            stats.add(item.equipment());
        }
        onChange.run();
    }
}
