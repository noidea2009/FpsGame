package entity;

/**
 * Stationary rectangular projectile that simulates a melee attack. The rectangle
 * starts at the owner's center and extends along the attack angle. It damages the
 * player at most once and expires after a short lifetime. No sprite is registered
 * for this class, so the hitbox is invisible.
 */
public class MeleeStrike extends Projectile {

    /** Distance the rectangle reaches in front of the owner, in tiles. */
    private static final double LENGTH = 1.0;

    /** Width of the rectangle, in tiles. */
    private static final double WIDTH = 0.8;

    /** Time the hitbox stays active, in seconds. */
    private static final double LIFETIME_SECONDS = 0.2;

    private double remaining = LIFETIME_SECONDS;

    /**
     * Constructs a strike at the owner's position.
     *
     * @param owner  attacking entity; must not be the player
     * @param angle  attack direction, in radians
     * @param damage health points removed on contact; must be positive
     */
    public MeleeStrike(Entity owner, double angle, int damage) {
        super(owner.getX(), owner.getY(), WIDTH / 2, 0, 0, 0.0, angle, damage, owner);
    }

    /**
     * Damages the player on contact and expires the strike. Replaces the flight
     * logic of {@link Projectile}, which does nothing at zero velocity.
     *
     * @param dt      elapsed time since the previous frame, in seconds
     * @param manager manager owning this strike
     */
    @Override
    public void update(double dt, EntityManager manager) {
        Entity player = manager.getPlayer();
        if (player instanceof Damageable target && overlaps(player)) {
            target.takeDamage(getDamage());
            System.out.println("Player hit; health: " + target.getHealth());
            deactivate();
            return;
        }
        remaining -= dt;
        if (remaining <= 0.0) {
            deactivate();
        }
    }

    /**
     * Tests an entity's collision circle against the rotated rectangle by finding
     * the rectangle point closest to the circle center.
     *
     * @param other entity to test
     * @return true if the circle touches the rectangle
     */
    private boolean overlaps(Entity other) {
        double dx = other.getX() - getX();
        double dy = other.getY() - getY();
        double cos = Math.cos(getAngle());
        double sin = Math.sin(getAngle());
        double along = dx * cos + dy * sin;
        double side = dy * cos - dx * sin;
        double gapAlong = along - Math.max(0.0, Math.min(LENGTH, along));
        double gapSide = side - Math.max(-WIDTH / 2, Math.min(WIDTH / 2, side));
        return gapAlong * gapAlong + gapSide * gapSide <= other.getRadius() * other.getRadius();
    }
}