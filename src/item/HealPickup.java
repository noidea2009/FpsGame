package item;

/** Healing pickup, drawn with a dedicated sprite. */
public class HealPickup extends ItemPickup {

    /**
     * Constructs a healing pickup.
     *
     * @param x    world-space x coordinate, in tiles
     * @param y    world-space y coordinate, in tiles
     * @param item healing item collected on interaction
     */
    public HealPickup(double x, double y, HealItem item) {
        super(x, y, item);
    }
}
