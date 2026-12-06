package entity;

/**
 * Enemy entity. Health, damage, and death handling come from {@link LivingEntity};
 * dying deactivates the enemy so the manager removes it. Behavior (seek,
 * separation, wall avoidance, wander) is not implemented yet, so speed and attack
 * range are stored for the upcoming swarm logic and are not used by any system.
 */
public class Enemy extends LivingEntity {

    /** Default collision radius, in tiles. */
    public static final double DEFAULT_RADIUS = 0.3;

    private final double moveSpeed;
    private final double attackRange;

    /**
     * Constructs an enemy at full health.
     *
     * @param x           starting world-space x coordinate, in tiles
     * @param y           starting world-space y coordinate, in tiles
     * @param maxHealth   maximum and starting health; must be positive
     * @param moveSpeed   movement speed, in tiles per second
     * @param attackRange distance from the target at which the enemy can attack, in tiles
     * @throws IllegalArgumentException if maxHealth is not positive
     */
    public Enemy(double x, double y, int maxHealth, double moveSpeed, double attackRange) {
        super(x, y, DEFAULT_RADIUS, maxHealth);
        this.moveSpeed = moveSpeed;
        this.attackRange = attackRange;
    }

    /**
     * Returns the movement speed.
     *
     * @return speed, in tiles per second
     */
    public double getMoveSpeed() {
        return moveSpeed;
    }

    /**
     * Returns the attack range.
     *
     * @return attack range, in tiles
     */
    public double getAttackRange() {
        return attackRange;
    }

    /**
     * Deactivates the enemy so the manager removes it at the end of the update.
     */
    @Override
    protected void onDeath() {
        deactivate();
    }
}
