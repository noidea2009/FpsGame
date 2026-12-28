package item;

import player.Equipment;
import player.Player;

/**
 * Item that occupies an equipment slot and grants permanent stat bonuses.
 *
 * @param equipment equipment added to the player
 */
public record EquipmentItem(Equipment equipment) implements Item {

    /** {@inheritDoc} */
    @Override
    public String name() {
        return equipment.name();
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
