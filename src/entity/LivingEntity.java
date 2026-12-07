package entity;

/**
 * Entity with health. Holds the health logic once, so the player and every
 * enemy type share it instead of each repeating it. Subclasses react to death by
 * overriding {@link #onDeath()}.
 */
public abstract class LivingEntity extends Entity implements Damageable {

    private final int maxHealth;
    private int health;

    /**
     * Constructs a living entity at full health.
     *
     * @param x         starting world-space x coordinate, in tiles
     * @param y         starting world-space y coordinate, in tiles
     * @param radius    collision radius, in tiles; must be positive
     * @param maxHealth maximum and starting health; must be positive
     * @throws IllegalArgumentException if the radius or maximum health is not positive
     */
    protected LivingEntity(double x, double y, double radius, int maxHealth) {
        super(x, y, radius);
        if (maxHealth <= 0) {
            throw new IllegalArgumentException("Maximum health must be positive.");
        }
        this.maxHealth = maxHealth;
        this.health = maxHealth;
    }

    /**
     * Returns the current health.
     *
     * @return health points, never negative
     */
    @Override
    public final int getHealth() {
        return health;
    }

    /**
     * Returns the maximum health.
     *
     * @return maximum health points
     */
    @Override
    public final int getMaxHealth() {
        return maxHealth;
    }

    /**
     * Reports whether health remains.
     *
     * @return true if health is above zero
     */
    @Override
    public final boolean isAlive() {
        return health > 0;
    }

    /**
     * Reduces health, clamped at zero, and triggers {@link #onDeath()} once when
     * health reaches zero. Non-positive amounts and damage to a dead entity are ignored.
     *
     * @param amount health points to remove
     */
    @Override
    public final void takeDamage(int amount) {
        if (amount <= 0 || !isAlive()) {
            return;
        }
        health = Math.max(0, health - amount);
        if (health == 0) {
            onDeath();
        }
    }

    /**
     * Called exactly once when health reaches zero. The default does nothing.
     */
    protected void onDeath() {
    }
}
