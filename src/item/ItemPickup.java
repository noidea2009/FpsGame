package item;

import entity.Entity;
import entity.Pickup;
import player.Player;

/** World pickup that moves its {@link Item} into the player's inventory. */
public class ItemPickup extends Pickup {

    private final Item item;

    /**
     * Constructs a pickup.
     *
     * @param x    world-space x coordinate, in tiles
     * @param y    world-space y coordinate, in tiles
     * @param item item collected on interaction
     */
    public ItemPickup(double x, double y, Item item) {
        super(x, y, item.name());
        this.item = item;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canInteract(Entity actor) {
        return super.canInteract(actor) && actor instanceof Player player
                && player.getInventory().canAdd(item);
    }

    /** {@inheritDoc} */
    @Override
    public void interact(Entity actor) {
        if (((Player) actor).getInventory().add(item)) {
            super.interact(actor);
        }
    }
}
