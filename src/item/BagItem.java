package item;

import player.Player;

/**
 * Consumable that permanently adds inventory slots.
 *
 * @param name       display name
 * @param info       display details
 * @param extraSlots slots added on use
 */
public record BagItem(String name, ItemInfo info, int extraSlots) implements Item {

    /** {@inheritDoc} */
    @Override
    public ItemCategory category() {
        return ItemCategory.CONSUMABLE;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canApply(Player player) {
        return player.getInventory().canExpand();
    }

    /** {@inheritDoc} */
    @Override
    public void applyTo(Player player) {
        player.getInventory().expand(extraSlots);
    }
}
