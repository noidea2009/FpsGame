package player;

import entity.Projectile;
import entity.ThrowingKnives;

import java.awt.Color;

/** Knife user: throws knives at range and slashes with a gray blade in melee. */
public class Sakuya extends Player {

    private static final AttackProfile RANGED = new AttackProfile(10, 0.55);
    private static final AttackProfile MELEE = new AttackProfile(15, 0.4);
    private static final double KNIFE_SPEED = 8.0;
    private static final int KNIFE_BOUNCES = 3;
    private static final int KNIFE_PIERCES = 2;

    /**
     * Constructs the character.
     *
     * @param startX        starting x coordinate, in tiles
     * @param startY        starting y coordinate, in tiles
     * @param startAngle    initial facing direction, in radians
     * @param moveSpeed     movement speed, in tiles per second
     * @param rotationSpeed rotational speed, in radians per second
     */
    public Sakuya(double startX, double startY, double startAngle,
                  double moveSpeed, double rotationSpeed) {
        super(startX, startY, startAngle, moveSpeed, rotationSpeed, RANGED, MELEE);
    }

    /** {@inheritDoc} */
    @Override
    protected Projectile createProjectile(int damage) {
        return new ThrowingKnives(getX(), getY(),
                getProjectileBounces(), getProjectilePierces(), getProjectileSpeed(),
                getDirectionAngle(), damage, this);
    }

    /** {@inheritDoc} */
    @Override
    protected double getProjectileSpeed() {
        return getStats().scaled(StatType.PROJECTILE_SPEED, KNIFE_SPEED);
    }

    /** {@inheritDoc} */
    @Override
    protected int getProjectilePierces() {
        return Math.max(0, KNIFE_PIERCES + (int) getStats().bonus(StatType.PIERCE));
    }

    /** {@inheritDoc} */
    @Override
    protected int getProjectileBounces() {
        return Math.max(0, KNIFE_BOUNCES + (int) getStats().bonus(StatType.BOUNCE));
    }

    /** {@inheritDoc} */
    @Override
    public Color getMeleeColor() {
        return Color.GRAY;
    }
}
