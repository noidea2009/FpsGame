package item;

import player.Equipment;
import player.Player;

/**
 * Item that grants stat bonuses while equipped.
 *
 * @param equipment equipment added to the player
 * @param info      display details
 */
public record EquipmentItem(Equipment equipment, ItemInfo info) implements Item {

    /** {@inheritDoc} */
    @Override
    public String name() {
        return equipment.name();
    }

    /** {@inheritDoc} */
    @Override
    public ItemCategory category() {
        return ItemCategory.EQUIPMENT;
    }

    /** {@inheritDoc} */
    @Override
    public int maxStack() {
        return 1;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canApply(Player player) {
        return player.getStats().hasFreeSlot();
    }

    /** {@inheritDoc} */
    @Override
    public void applyTo(Player player) {
        player.equip(equipment);
    }
}
