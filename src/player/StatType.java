package player;

/**
 * Stats that equipment can modify. FLAT_DAMAGE, PIERCE, and BOUNCE bonuses are
 * whole amounts; all other bonuses are fractions, so 0.10 means 10 percent.
 */
public enum StatType {
    FLAT_DAMAGE,
    DAMAGE,
    CRIT_CHANCE,
    ATTACK_SPEED,
    PROJECTILE_SPEED,
    PIERCE,
    BOUNCE,
    MOVE_SPEED,
    MAX_HEALTH,
    DAMAGE_REDUCTION
}
