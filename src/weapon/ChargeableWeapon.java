package weapon;

import player.AttackMode;

/**
 * Melee weapon that replaces its ordinary strike with a charged attack after
 * the configured hold duration.
 */
public final class ChargeableWeapon extends MeleeWeapon {
    private final double chargeSeconds;
    private final int chargedBaseDamage;

    /**
     * Creates a chargeable melee weapon.
     *
     * @param chargeSeconds hold duration required to charge, in seconds
     * @param chargedBaseDamage unmodified damage used by the charged attack
     * @throws IllegalArgumentException if the duration is not positive and finite or damage is not positive
     */
    public ChargeableWeapon(double chargeSeconds, int chargedBaseDamage) {
        if (!(chargeSeconds > 0.0) || !Double.isFinite(chargeSeconds) || chargedBaseDamage <= 0) {
            throw new IllegalArgumentException("Charge duration and charged damage must be positive.");
        }
        this.chargeSeconds = chargeSeconds;
        this.chargedBaseDamage = chargedBaseDamage;
    }

    /** @return required hold duration, in seconds */
    public double chargeSeconds() {
        return chargeSeconds;
    }

    /** @return unmodified charged attack damage */
    public int chargedBaseDamage() {
        return chargedBaseDamage;
    }
}
