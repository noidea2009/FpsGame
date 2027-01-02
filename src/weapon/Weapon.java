package weapon;

import player.AttackMode;

/**
 * Base type for configured weapon behaviours. Equipment owns one weapon
 * strategy so combat-specific properties are not embedded in the player class.
 */
public abstract class Weapon {
    private final AttackMode attackMode;

    /**
     * Creates a weapon strategy.
     *
     * @param attackMode attack mode selected while equipped
     */
    protected Weapon(AttackMode attackMode) {
        this.attackMode = java.util.Objects.requireNonNull(attackMode, "attackMode");
    }

    /**
     * Returns the attack mode provided by this weapon.
     *
     * @return weapon attack mode
     */
    public final AttackMode attackMode() {
        return attackMode;
    }
}
