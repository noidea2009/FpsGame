package player;

import entity.EntityManager;
import entity.ThrowingKnives;
import input.InputHandler;
import map.WorldMap;

/**
 * Yes: Touhou
 * Playable character who attacks by throwing knives. Movement, rotation, health,
 * and interaction are inherited from {@link Player}. Each throw spawns one
 * {@link ThrowingKnives} at the player's position along the facing direction,
 * limited by a cooldown that advances in {@link #update(WorldMap, InputHandler, double)}.
 * Knife damage is dealt only to entities in the manager's list, because the
 * player owns the projectile.
 */
public class Sakuya extends Player {

    /** Health points removed by each knife hit. */
    private static final int KNIFE_DAMAGE = 10;

    /** Knife travel speed, in tiles per second. */
    private static final double KNIFE_SPEED = 8.0;

    /** Wall bounces each knife survives. */
    private static final int KNIFE_BOUNCES = 10;

    /** Targets each knife passes through before the next hit removes it. */
    private static final int KNIFE_PIERCES = 2;

    /** Minimum time between two throws, in seconds. */
    private static final double THROW_COOLDOWN_SECONDS = 0.35;

    private double cooldownRemaining;

    /**
     * Constructs the character with an initial position, facing angle, and
     * movement constants.
     *
     * @param startX        starting world-space x coordinate, in tiles
     * @param startY        starting world-space y coordinate, in tiles
     * @param startAngle    initial facing direction, in radians
     * @param moveSpeed     linear movement speed, in tiles per second
     * @param rotationSpeed rotational speed, in radians per second
     */
    public Sakuya(double startX, double startY, double startAngle,
                  double moveSpeed, double rotationSpeed) {
        super(startX, startY, startAngle, moveSpeed, rotationSpeed);
    }

    /**
     * Applies movement and rotation for one frame, then advances the throw cooldown.
     *
     * @param map   world map, passed through to movement methods for collision checks
     * @param input input handler providing current key state and accumulated mouse movement
     * @param dt    elapsed time since the previous frame, in seconds
     */
    @Override
    public void update(WorldMap map, InputHandler input, double dt) {
        super.update(map, input, dt);
        cooldownRemaining = Math.max(0.0, cooldownRemaining - dt);
    }

    /**
     * Throws a knife along the facing direction. The cooldown starts on every
     * throw. Spawning at the player's center keeps the knife inside open space,
     * so a throw while standing against a wall cannot start the knife inside the wall.
     *
     * @param manager manager that receives and updates the knife
     * @return the thrown knife, or null if the cooldown has not elapsed
     */
    public ThrowingKnives throwKnives(EntityManager manager) {
        if (cooldownRemaining > 0.0) {
            return null;
        }
        cooldownRemaining = THROW_COOLDOWN_SECONDS;

        ThrowingKnives knife = new ThrowingKnives(getX(), getY(), KNIFE_BOUNCES, KNIFE_PIERCES,
                KNIFE_SPEED, getDirectionAngle(), KNIFE_DAMAGE, this);
        manager.addEntity(knife);
        return knife;
    }
}
