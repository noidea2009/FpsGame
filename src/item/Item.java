package item;

import player.Player;

/** Collectible thing that is stored in the inventory and applied on use. */
public interface Item {

    /** Stack limit of items without a limit of their own. */
    int DEFAULT_MAX_STACK = 20;

    /**
     * Returns the display name.
     *
     * @return item name
     */
    String name();

    /**
     * Returns the display details.
     *
     * @return description and icon path
     */
    ItemInfo info();

    /**
     * Returns the item kind.
     *
     * @return category
     */
    ItemCategory category();

    /**
     * Returns the most units one slot can hold.
     *
     * @return stack limit
     */
    default int maxStack() {
        return DEFAULT_MAX_STACK;
    }

    /**
     * Reports whether using the item would have an effect.
     *
     * @param player using player
     * @return true if {@link #applyTo(Player)} may be called
     */
    boolean canApply(Player player);

    /**
     * Applies the effect.
     *
     * @param player using player
     */
    void applyTo(Player player);
}
