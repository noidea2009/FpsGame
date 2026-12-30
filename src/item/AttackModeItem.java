package item;

import player.AttackMode;
import player.Player;

/**
 * Item that switches the player's attack mode.
 *
 * @param name display name
 * @param info display details
 * @param mode mode granted on use
 */
public record AttackModeItem(String name, ItemInfo info, AttackMode mode) implements Item {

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
        return player.getAttackMode() != mode;
    }

    /** {@inheritDoc} */
    @Override
    public void applyTo(Player player) {
        player.setAttackMode(mode);
    }
}
