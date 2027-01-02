package player;

import entity.Projectile;
import entity.SlingShotStone;
import item.EquipmentItem;
import weapon.ChargeableWeapon;

import java.awt.Color;

/** Slingshot user limited to ranged weapons. */
public class Ranger extends Player {

    // TODO: Weapon skills, each an on/off toggle. Skills will replace the item hotbar (number keys).
    //  - Fire additional projectiles.
    //  - Pierce enemies.
    //  - Small-area AoE on enemy hit (not triggered by wall hits).
    //  Cost idea: a meter that drains faster with more active skills and refills on enemy hits.

    private static final AttackProfile RANGED = new AttackProfile(10, 0.4);
    private static final double STONE_SPEED = 10.0;

    /**
     * Constructs a ranger holding the default weapon.
     *
     * @param startX        starting x coordinate, in tiles
     * @param startY        starting y coordinate, in tiles
     * @param startAngle    initial facing direction, in radians
     * @param moveSpeed     movement speed, in tiles per second
     * @param rotationSpeed rotational speed, in radians per second
     * @param defaultWeapon ranged weapon equipped at the start
     * @throws IllegalArgumentException if the default weapon is not ranged
     */
    public Ranger(double startX, double startY, double startAngle,
                  double moveSpeed, double rotationSpeed, EquipmentItem defaultWeapon) {
        // Melee gear is rejected, so the melee profile is never read.
        super(startX, startY, startAngle, moveSpeed, rotationSpeed, RANGED, RANGED);
        if (!canEquip(defaultWeapon.equipment())) {
            throw new IllegalArgumentException("Default weapon must be ranged.");
        }
        getEquipment().equip(defaultWeapon);
    }

    /** {@inheritDoc} */
    @Override
    public boolean canEquip(Equipment piece) {
        return piece.slot() != EquipmentSlot.MAIN_HAND || piece.attackMode() == AttackMode.RANGED
                || piece.weapon() instanceof ChargeableWeapon;
    }

    /** {@inheritDoc} */
    @Override
    protected Projectile createProjectile(int damage) {
        PlayerStats stats = getStats();
        return new SlingShotStone(getX(), getY(),
                (int) stats.bonus(StatType.BOUNCE),
                (int) stats.bonus(StatType.PIERCE),
                stats.scaled(StatType.PROJECTILE_SPEED, STONE_SPEED),
                getDirectionAngle(), damage, this);
    }

    /** {@inheritDoc} */
    @Override
    public Color getMeleeColor() {
        return Color.GRAY;
    }

    @Override
    protected double getProjectileSpeed() {
        return getStats().scaled(StatType.PROJECTILE_SPEED, STONE_SPEED);
    }

    @Override
    protected int getProjectilePierces() {
        return Math.max(0, (int) getStats().bonus(StatType.PIERCE));
    }

    @Override
    protected int getProjectileBounces() {
        return Math.max(0, (int) getStats().bonus(StatType.BOUNCE));
    }
}