package weapon;

import player.AttackMode;

/** Standard melee weapon behaviour, producing a short-lived melee strike. */
public class MeleeWeapon extends Weapon {
    /** Creates a melee weapon strategy. */
    public MeleeWeapon() {
        super(AttackMode.MELEE);
    }
}
