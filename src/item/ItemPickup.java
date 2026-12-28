package item;

import entity.Entity;
import entity.Pickup;
import player.Player;

/** World pickup carrying an {@link Item}. Uses the sprite registered for {@link Pickup}. */
public class ItemPickup extends Pickup {

    private final Item item;

    /**
     * Constructs a pickup.
     *
     * @param x    world-space x coordinate, in tiles
     * @param y    world-space y coordinate, in tiles
     * @param item item granted on interaction
     */
    public ItemPickup(double x, double y, Item item) {
        super(x, y, item.name());
        this.item = item;
    }

    /** {@inheritDoc} */
    @Override
    public boolean canInteract(Entity actor) {
        return super.canInteract(actor) && actor instanceof Player player && item.canApply(player);
    }

    /** {@inheritDoc} */
    @Override
    public void interact(Entity actor) {
        item.applyTo((Player) actor);
        super.interact(actor);
    }
}
