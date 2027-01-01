package entity;

/** Slingshot stone projectile. All flight behavior is inherited from {@link Projectile}. */
public class SlingShotStone extends Projectile {

    /** Collision radius, in tiles. */
    public static final double DEFAULT_RADIUS = 0.1;

    /**
     * Constructs a stone.
     *
     * @param x        starting world-space x coordinate, in tiles
     * @param y        starting world-space y coordinate, in tiles
     * @param bounce   wall bounces allowed; must not be negative
     * @param pierce   number of targets passed through; must not be negative
     * @param velocity travel speed, in tiles per second; must not be negative
     * @param angle    travel direction, in radians
     * @param damage   health points removed per hit; must be positive
     * @param owner    entity that fired the stone
     * @throws IllegalArgumentException if bounce, pierce, velocity, or damage is out of range
     * @throws NullPointerException     if the owner is null
     */
    public SlingShotStone(double x, double y, int bounce, int pierce,
                          double velocity, double angle, int damage, Entity owner) {
        super(x, y, DEFAULT_RADIUS, bounce, pierce, velocity, angle, damage, owner);
    }
}