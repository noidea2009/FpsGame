package inventory;

import item.Item;

import java.util.Objects;

/**
 * Immutable quantity of one item occupying a single inventory slot.
 *
 * @param item     item held
 * @param quantity number of units, from 1 to the item's stack limit
 */
public record ItemStack(Item item, int quantity) {

    /**
     * Validates the components.
     *
     * @throws NullPointerException     if the item is null
     * @throws IllegalArgumentException if the quantity is outside the stack limit
     */
    public ItemStack {
        Objects.requireNonNull(item, "item");
        if (quantity < 1 || quantity > item.maxStack()) {
            throw new IllegalArgumentException("Invalid quantity: " + quantity);
        }
    }
}
