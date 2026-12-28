package item;

import player.Player;

/** Effect granted to a player by collecting an {@link ItemPickup}. */
public interface Item {

    /**
     * Returns the display name.
     *
     * @return item name
     */
    String name();

    /**
     * Reports whether the item would currently have an effect and can be taken.
     *
     * @param player collecting player
     * @return true if {@link #applyTo(Player)} may be called
     */
    boolean canApply(Player player);

    /**
     * Applies the effect.
     *
     * @param player collecting player
     */
    void applyTo(Player player);
}
