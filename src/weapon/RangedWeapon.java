package weapon;

import player.AttackMode;

/** Standard ranged weapon behaviour, producing the character's normal projectile. */
public class RangedWeapon extends Weapon {
    /** Creates a ranged weapon strategy. */
    public RangedWeapon() {
        super(AttackMode.RANGED);
    }
}
