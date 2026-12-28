package entity;

/**
 * Short-lived rectangular hitbox extending from the owner along the attack
 * angle. A player-owned strike damages each touched entity once; any other
 * strike damages only the player. No sprite is registered for this class.
 */
public class MeleeStrike extends Projectile {

    private static final double LENGTH = 1.0;
    private static final double WIDTH = 0.8;
    private static final double LIFETIME_SECONDS = 0.2;
    /** Most entities one strike can damage. */
    private static final int MAX_TARGETS = 16;

    private double remaining = LIFETIME_SECONDS;

    /**
     * Constructs a strike at the owner's position.
     *
     * @param owner  attacking entity
     * @param angle  attack direction, in radians
     * @param damage health points removed on contact; must be positive
     */
    public MeleeStrike(Entity owner, double angle, int damage) {
        super(owner.getX(), owner.getY(), WIDTH / 2, 0, MAX_TARGETS - 1, 0.0, angle, damage, owner);
    }

    /** {@inheritDoc} */
    @Override
    public void update(double dt, EntityManager manager) {
        Entity player = manager.getPlayer();
        if (getOwner() == player) {
            for (Entity target : manager.getEntities()) {
                if (target.isActive() && tryHit(target) && !isActive()) {
                    return;
                }
            }
        } else if (tryHit(player)) {
            deactivate();
        }
        remaining -= dt;
        if (remaining <= 0.0) {
            deactivate();
        }
    }

    /**
     * Damages a target that is valid, not yet hit, and inside the hitbox.
     *
     * @param target candidate entity
     * @return true if damage was applied
     */
    private boolean tryHit(Entity target) {
        if (!isValidTarget(target) || !overlaps(target)) {
            return false;
        }
        applyHit(target);
        return true;
    }

    /**
     * Tests an entity's collision circle against the rotated rectangle.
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
