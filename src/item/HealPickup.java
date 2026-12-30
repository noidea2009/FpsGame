package item;

/**
 * World pickup that uses a dedicated healing sprite.
 */
public class HealPickup extends ItemPickup {
    public HealPickup(double x, double y, HealItem item) {
        super(x, y, item);
    }
}