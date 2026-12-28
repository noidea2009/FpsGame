package item;

import player.Player;

/**
 * Consumable that restores health without using an equipment slot.
 *
 * @param name   display name
 * @param amount health points restored
 */
public record HealItem(String name, int amount) implements Item {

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
