package item;

import player.Player;

/**
 * Consumable that restores health.
 *
 * @param name   display name
 * @param info   display details
 * @param amount health points restored
 */
public record HealItem(String name, ItemInfo info, int amount) implements Item {

    /** {@inheritDoc} */
    @Override
    public ItemCategory category() {
        return ItemCategory.CONSUMABLE;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canApply(Player player) {
        return player.getHealth() < player.getMaxHealth();
    }

    /** {@inheritDoc} */
    @Override
    public void applyTo(Player player) {
        player.heal(amount);
    }
}
