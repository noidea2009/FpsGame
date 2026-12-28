package item;

import player.AttackMode;
import player.Player;

/**
 * Consumable that switches the player's single attack mode.
 *
 * @param name display name
 * @param mode mode granted on pickup
 */
public record AttackModeItem(String name, AttackMode mode) implements Item {

    /** {@inheritDoc} */
    @Override
    public boolean canApply(Player player) {
        return player.getAttackMode() != mode;
    }

    /** {@inheritDoc} */
    @Override
    public void applyTo(Player player) {
        player.setAttackMode(mode);
    }
}
