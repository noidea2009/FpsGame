package entity;

/**
 * Thrown knife projectile. Flight, bouncing, piercing, and damage are inherited
 * from {@link Projectile}; this class fixes the small knife hitbox so every
 * knife hits only what the blade actually crosses. The renderer draws knives by
 * class through the sprite registry, so registering this class with a
 * foreshortened style makes the sprite follow the knife's heading.
 */
public class ThrowingKnives extends Projectile {

    /** Collision radius, in tiles. */
    public static final double DEFAULT_RADIUS = 0.1;

    /**
     * Constructs a knife.
     *
     * @param x        starting world-space x coordinate, in tiles
     * @param y        starting world-space y coordinate, in tiles
     * @param bounce   wall bounces allowed before the next wall contact removes the knife; must not be negative
     * @param pierce   number of targets the knife passes through; must not be negative
     * @param velocity travel speed, in tiles per second; must not be negative
     * @param angle    travel direction, in radians
     * @param damage   health points removed per hit; must be positive
     * @param owner    entity that threw the knife; never damaged by it
     * @throws IllegalArgumentException if bounce, pierce, velocity, or damage is out of range
     * @throws NullPointerException     if the owner is null
     */
    public ThrowingKnives(double x, double y, int bounce, int pierce,
                          double velocity, double angle, int damage, Entity owner) {
        super(x, y, DEFAULT_RADIUS, bounce, pierce, velocity, angle, damage, owner);
    }
}
