package entity;

import util.GridRaycaster;

/**
 * Crescent-shaped energy wave that passes through targets and vanishes at walls.
 * The hitbox spans the full width of the wave across the travel direction. The
 * nested subclasses let the sprite registry give each shape its own sprite.
 */
public abstract class ArchedProjectile extends Projectile {

    /** Most entities one wave can damage. */
    private static final int MAX_TARGETS = 16;
    /** Maximum travel distance, or positive infinity for wall-bounded waves. */
    private final double maxTravelDistance;
    /** Distance already travelled from the launch point, in tiles. */
    private double travelled;

    /**
     * Constructs a wave.
     *
     * @param x        starting x coordinate, in tiles
     * @param y        starting y coordinate, in tiles
     * @param width    width across the travel direction, in tiles; must be positive
     * @param velocity travel speed, in tiles per second; must not be negative
     * @param angle    travel direction, in radians
     * @param damage   health points removed per hit; must be positive
     * @param owner    entity that created the wave
     */
    protected ArchedProjectile(double x, double y, double width, double velocity,
                               double angle, int damage, Entity owner) {
        this(x, y, width, velocity, angle, damage, owner, Double.POSITIVE_INFINITY);
    }

    /**
     * Constructs a wave with a finite travel limit.
     *
     * @param x launch x coordinate, in tiles
     * @param y launch y coordinate, in tiles
     * @param width wave width, in tiles
     * @param velocity speed, in tiles per second
     * @param angle direction, in radians
     * @param damage damage per target
     * @param owner attacking entity
     * @param maxTravelDistance maximum distance from launch, in tiles
     */
    protected ArchedProjectile(double x, double y, double width, double velocity,
                               double angle, int damage, Entity owner, double maxTravelDistance) {
        super(x, y, width / 2, 0, MAX_TARGETS - 1, velocity, angle, damage, owner);
        if (!(maxTravelDistance > 0.0) || !Double.isFinite(maxTravelDistance)) {
            throw new IllegalArgumentException("Maximum travel distance must be positive and finite.");
        }
        this.maxTravelDistance = maxTravelDistance;
    }

    /** {@inheritDoc} */
    @Override
    public void update(double dt, EntityManager manager) {
        double step = getVelocity() * dt;
        double dirX = Math.cos(getAngle());
        double dirY = Math.sin(getAngle());
        double wallDistance = GridRaycaster.cast(manager.getMap(), getX(), getY(), dirX, dirY).getDistance();
        double remainingRange = maxTravelDistance - travelled;
        double travel = Math.min(step, Math.min(wallDistance, remainingRange));

        Entity player = manager.getPlayer();
        if (getOwner() == player) {
            for (Entity target : manager.getEntities()) {
                if (target.isActive()) {
                    tryHit(target, dirX, dirY, travel);
                }
                if (!isActive()) {
                    return;
                }
            }
        } else {
            tryHit(player, dirX, dirY, travel);
        }

        travelled += travel;
        if (step >= wallDistance || travel >= remainingRange) {
            deactivate();
            return;
        }
        setPosition(getX() + dirX * travel, getY() + dirY * travel);
    }

    /**
     * Damages a valid target lying within the area swept during this frame.
     *
     * @param target candidate entity
     * @param dirX   unit travel direction x component
     * @param dirY   unit travel direction y component
     * @param travel distance covered this frame, in tiles
     */
    private void tryHit(Entity target, double dirX, double dirY, double travel) {
        if (!isValidTarget(target)) {
            return;
        }
        double dx = target.getX() - getX();
        double dy = target.getY() - getY();
        double along = dx * dirX + dy * dirY;
        double side = Math.abs(dy * dirX - dx * dirY);
        double reach = target.getRadius();
        if (along >= -reach && along <= travel + reach && side <= getRadius() + reach) {
            applyHit(target);
        }
    }

    /** Wide, low wave. */
    public static final class Horizontal extends ArchedProjectile {

        private static final double WIDTH = 1.0;
        private static final double SPEED = 9.0;

        /**
         * Constructs a horizontal wave.
         *
         * @param x      starting x coordinate, in tiles
         * @param y      starting y coordinate, in tiles
         * @param angle  travel direction, in radians
         * @param damage health points removed per hit; must be positive
         * @param owner  entity that created the wave
         */
        public Horizontal(double x, double y, double angle, int damage, Entity owner) {
            super(x, y, WIDTH, SPEED, angle, damage, owner);
        }
    }

    /** Narrow, tall wave. */
    public static final class Vertical extends ArchedProjectile {

        private static final double WIDTH = 0.3;
        private static final double SPEED = 6.0;

        /**
         * Constructs a vertical wave.
         *
         * @param x      starting x coordinate, in tiles
         * @param y      starting y coordinate, in tiles
         * @param angle  travel direction, in radians
         * @param damage health points removed per hit; must be positive
         * @param owner  entity that created the wave
         */
        public Vertical(double x, double y, double angle, int damage, Entity owner) {
            super(x, y, WIDTH, SPEED, angle, damage, owner);
        }
    }
}