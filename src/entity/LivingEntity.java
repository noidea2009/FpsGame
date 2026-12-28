package entity;

/** Entity with health. Subclasses react to death by overriding {@link #onDeath()}. */
public abstract class LivingEntity extends Entity implements Damageable {

    private int maxHealth;
    private int health;

    /**
     * Constructs a living entity at full health.
     *
     * @param x         starting x coordinate, in tiles
     * @param y         starting y coordinate, in tiles
     * @param radius    collision radius, in tiles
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

    /** {@inheritDoc} */
    @Override
    public final int getHealth() {
        return health;
    }

    /** {@inheritDoc} */
    @Override
    public final int getMaxHealth() {
        return maxHealth;
    }

    /** {@inheritDoc} */
    @Override
    public final boolean isAlive() {
        return health > 0;
    }

    /** {@inheritDoc} */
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
     * Restores health up to the maximum. Dead entities are not revived.
     *
     * @param amount health points to restore
     */
    public final void heal(int amount) {
        if (amount > 0 && isAlive()) {
            health = Math.min(maxHealth, health + amount);
        }
    }

    /**
     * Changes the maximum health. An increase also raises current health by the
     * same amount; a decrease caps it.
     *
     * @param newMax new maximum; must be positive
     */
    protected final void setMaxHealth(int newMax) {
        if (newMax <= 0) {
            throw new IllegalArgumentException("Maximum health must be positive.");
        }
        int gain = Math.max(0, newMax - maxHealth);
        maxHealth = newMax;
        health = Math.min(newMax, health + gain);
    }

    /** Called once when health reaches zero. The default does nothing. */
    protected void onDeath() {
    }
}
