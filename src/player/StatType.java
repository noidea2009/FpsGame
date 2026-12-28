package player;

/**
 * Stats that equipment can modify. PIERCE and BOUNCE bonuses are whole counts;
 * all other bonuses are fractions, so 0.10 means 10 percent.
 */
public enum StatType {
    DAMAGE,
    CRIT_CHANCE,
    ATTACK_SPEED,
    PROJECTILE_SPEED,
    PIERCE,
    BOUNCE,
    MOVE_SPEED,
    MAX_HEALTH
}
