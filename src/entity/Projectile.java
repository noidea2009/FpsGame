package entity;

import util.GridRaycaster;
import util.RaycastHit;

import java.util.function.Predicate;

/**
 * Moving world object that travels in a straight line, bounces off walls a
 * limited number of times, and damages a limited number of targets before
 * being removed. Wall contact comes from a ray cast along the travel
 * direction, so a projectile cannot skip through a wall within a single frame.
 * Projectiles owned by the player damage entities in the manager's list;
 * projectiles owned by anything else damage only the player, which avoids
 * friendly fire between enemies. All positions and distances are in tiles.
 */
public abstract class Projectile extends Entity {

    /** Gap, in tiles, kept between a projectile's edge and the wall it struck. */
    private static final double WALL_EPSILON = 0.001;

    private final double velocity;
    private final int damage;
    private final Entity owner;

    /** Targets already damaged while piercing; fixed capacity equals the initial pierce count. */
    private final Entity[] piercedTargets;

    /** Reused filter, created once so a frame allocates nothing. */
    private final Predicate<Entity> targetFilter = this::isValidTarget;

    private double angle;
    private int bouncesLeft;
    private int piercesLeft;
    private int piercedCount;

    /**
     * Constructs a projectile.
     *
     * @param x        starting world-space x coordinate, in tiles
     * @param y        starting world-space y coordinate, in tiles
     * @param radius   collision radius, in tiles; must be positive
     * @param bounce   wall bounces allowed before the next wall contact removes the projectile; must not be negative
     * @param pierce   number of targets the projectile passes through; the hit after that removes it; must not be negative
     * @param velocity travel speed, in tiles per second; must not be negative
     * @param angle    travel direction, in radians
     * @param damage   health points removed per hit; must be positive
     * @param owner    entity that fired the projectile; never damaged by it
     * @throws IllegalArgumentException if bounce, pierce, velocity, or damage is out of range
     * @throws NullPointerException     if the owner is null
     */
    protected Projectile(double x, double y, double radius, int bounce, int pierce,
                         double velocity, double angle, int damage, Entity owner) {
        super(x, y, radius);
        if (bounce < 0 || pierce < 0 || velocity < 0.0 || damage <= 0) {
            throw new IllegalArgumentException(
                    "Bounce, pierce, and velocity must not be negative; damage must be positive.");
        }
        this.owner = java.util.Objects.requireNonNull(owner, "owner");
        this.bouncesLeft = bounce;
        this.piercesLeft = pierce;
        this.piercedTargets = new Entity[pierce];
        this.velocity = velocity;
        this.angle = angle;
        this.damage = damage;
    }

    /**
     * Returns the travel speed.
     *
     * @return speed, in tiles per second
     */
    public double getVelocity() {
        return velocity;
    }

    /**
     * Returns the current travel direction, which changes on every bounce.
     *
     * @return direction of travel, in radians
     */
    public double getAngle() {
        return angle;
    }

    /**
     * Returns the damage dealt per hit.
     *
     * @return health points removed per hit
     */
    public int getDamage() {
        return damage;
    }

    /**
     * Returns the entity that fired the projectile.
     *
     * @return the owner
     */
    public Entity getOwner() {
        return owner;
    }

    /**
     * Advances the projectile by one frame. A ray along the travel direction
     * finds the nearest wall. Targets within reach are damaged, which may
     * consume a pierce or remove the projectile. The projectile then moves up
     * to the wall, where it bounces if bounces remain and is removed otherwise.
     * Distance left in the frame after a bounce is discarded.
     *
     * @param dt      elapsed time since the previous frame, in seconds
     * @param manager manager owning this projectile
     */
    @Override
    public void update(double dt, EntityManager manager) {
        double step = velocity * dt;
        if (step <= 0.0) {
            return;
        }

        double dirX = Math.cos(angle);
        double dirY = Math.sin(angle);
        RaycastHit wall = GridRaycaster.cast(manager.getMap(), getX(), getY(), dirX, dirY);

        boolean wallInReach = wall.getDistance() - getRadius() <= step;
        double travel = Math.min(step, Math.max(0.0, wall.getDistance() - getRadius() - WALL_EPSILON));
        double reach = Math.min(step, wall.getDistance());

        if (resolveTargetHit(manager, dirX, dirY, reach)) {
            return;
        }

        setPosition(getX() + dirX * travel, getY() + dirY * travel);

        if (wallInReach) {
            handleWallContact(wall.isVertical());
        }
    }

    /**
     * Finds and damages the nearest valid target along the travel direction.
     * Player-owned projectiles search the manager's entities; all others test
     * the player only.
     *
     * @param manager manager providing entity and player queries
     * @param dirX    unit travel direction x component
     * @param dirY    unit travel direction y component
     * @param reach   maximum distance along the ray to test, in tiles
     * @return true if the projectile was consumed by the hit and deactivated
     */
    private boolean resolveTargetHit(EntityManager manager, double dirX, double dirY, double reach) {
        Entity target;
        if (owner == manager.getPlayer()) {
            target = manager.firstAlongRay(Entity.class, getX(), getY(), dirX, dirY, reach, targetFilter);
        } else {
            Entity player = manager.getPlayer();
            boolean playerHit = isValidTarget(player)
                    && EntityManager.rayHitDistance(player, getX(), getY(), dirX, dirY) <= reach;
            target = playerHit ? player : null;
        }
        return target != null && applyHit(target);
    }

    /**
     * Damages a target, then either records it as pierced or removes the projectile.
     *
     * @param victim entity that was struck; must implement {@link Damageable}
     * @return true if the projectile was deactivated by this hit
     */
    protected boolean applyHit(Entity victim) {
        ((Damageable) victim).takeDamage(damage);
        System.out.println(
                "HIT: " + victim.getClass().getSimpleName()
                        + " | Damage: " + damage
        );
        if (piercesLeft > 0) {
            piercesLeft--;
            piercedTargets[piercedCount++] = victim;
            return false;
        }
        deactivate();
        return true;
    }

    /**
     * Bounces off the struck wall, or removes the projectile when no bounces remain.
     * A hit on a vertical grid line mirrors the x component of travel
     * ({@code angle = PI - angle}); a hit on a horizontal grid line mirrors the y
     * component ({@code angle = -angle}).
     *
     * @param hitVerticalLine true if the wall struck lies on a vertical grid line
     */
    private void handleWallContact(boolean hitVerticalLine) {
        if (bouncesLeft <= 0) {
            deactivate();
            return;
        }
        bouncesLeft--;
        angle = hitVerticalLine ? Math.PI - angle : -angle;
    }

    /**
     * Decides whether an entity may be damaged. Excludes the owner, anything
     * without health, and targets already pierced. The pierced list is scanned
     * linearly, which beats hashing for the handful of entries it can hold.
     *
     * @param entity candidate entity
     * @return true if the entity is a valid target
     */
    protected boolean isValidTarget(Entity entity) {
        if (entity == owner || !(entity instanceof Damageable)) {
            return false;
        }
        for (int i = 0; i < piercedCount; i++) {
            if (piercedTargets[i] == entity) {
                return false;
            }
        }
        return true;
    }
}