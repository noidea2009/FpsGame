package entity;

/**
 * Attribute of anything that has health and can be damaged: the player,
 * enemies, and later destructible props. Interactive-only or decorative
 * entities do not implement it.
 */
public interface Damageable {

    /**
     * Returns the current health.
     *
     * @return health points, never negative
     */
    int getHealth();

    /**
     * Returns the maximum health.
     *
     * @return maximum health points
     */
    int getMaxHealth();

    /**
     * Reduces health by an amount. Non-positive amounts and damage to an
     * already dead target are ignored.
     *
     * @param amount health points to remove
     */
    void takeDamage(int amount);

    /**
     * Reports whether health remains.
     *
     * @return true if health is above zero
     */
    boolean isAlive();
}
