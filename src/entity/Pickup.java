package entity;

/**
 * Collectible world object. Not walk-over: the player must look at it within
 * reach and press the interact key. Interacting removes the pickup. The item
 * effect is not implemented yet, so the label only identifies the pickup.
 */
public class Pickup extends Entity implements Interactable {

    /** Default collision radius, in tiles. */
    public static final double DEFAULT_RADIUS = 0.25;

    private final String label;

    /**
     * Constructs a pickup.
     *
     * @param x     world-space x coordinate, in tiles
     * @param y     world-space y coordinate, in tiles
     * @param label short name identifying the pickup
     */
    public Pickup(double x, double y, String label) {
        super(x, y, DEFAULT_RADIUS);
        this.label = label;
    }

    /**
     * Returns the pickup's label.
     *
     * @return short name identifying the pickup
     */
    public String getLabel() {
        return label;
    }

    /**
     * Reports whether the pickup can still be collected.
     *
     * @param actor entity attempting the interaction
     * @return true while the pickup is active
     */
    @Override
    public boolean canInteract(Entity actor) {
        return isActive();
    }

    /**
     * Collects the pickup by deactivating it.
     *
     * @param actor entity performing the interaction
     */
    @Override
    public void interact(Entity actor) {
        deactivate();
    }
}
