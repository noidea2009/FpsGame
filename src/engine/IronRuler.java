package engine;

import entity.Damageable;
import entity.EntityManager;
import player.Player;

/**
 * Temporary test weapon used to damage entities until the real weapon and
 * character class system exists. A strike is a hitscan along the attacker's
 * facing direction that damages the nearest {@link Damageable} within range and
 * line of sight. Deliberately not a weapon abstraction: it is expected to be
 * deleted when weapons are designed.
 */
public class IronRuler {

    private final int damage;
    private final double range;
    private final double cooldownSeconds;
    private double cooldownRemaining;

    /**
     * Constructs an iron ruler.
     *
     * @param damage          health points removed per hit; must be positive
     * @param range           maximum strike distance, in tiles; must be positive
     * @param cooldownSeconds minimum time between strikes, in seconds; must not be negative
     * @throws IllegalArgumentException if damage or range is not positive, or the cooldown is negative
     */
    public IronRuler(int damage, double range, double cooldownSeconds) {
        if (damage <= 0 || range <= 0.0 || cooldownSeconds < 0.0) {
            throw new IllegalArgumentException("Damage and range must be positive; cooldown must not be negative.");
        }
        this.damage = damage;
        this.range = range;
        this.cooldownSeconds = cooldownSeconds;
    }

    /**
     * Advances the cooldown timer. Call once per frame.
     *
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void update(double dt) {
        cooldownRemaining = Math.max(0.0, cooldownRemaining - dt);
    }

    /**
     * Reports whether a strike is currently allowed.
     *
     * @return true when the cooldown has elapsed
     */
    public boolean isReady() {
        return cooldownRemaining <= 0.0;
    }

    /**
     * Swings along the attacker's facing direction. The cooldown starts on every
     * swing, whether or not it hits anything.
     *
     * @param attacker player performing the strike
     * @param manager  manager providing the entity and wall queries
     * @return the damaged target, or null if the ruler was not ready or nothing was hit
     */
    public Damageable strike(Player attacker, EntityManager manager) {
        if (!isReady()) {
            return null;
        }
        cooldownRemaining = cooldownSeconds;

        double dirX = Math.cos(attacker.getDirectionAngle());
        double dirY = Math.sin(attacker.getDirectionAngle());
        Damageable target = manager.firstAlongRay(
                Damageable.class, attacker.getX(), attacker.getY(), dirX, dirY, range);

        if (target != null) {
            target.takeDamage(damage);
        }
        return target;
    }
}
