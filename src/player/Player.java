package player;

import entity.EntityManager;
import entity.Interactable;
import entity.LivingEntity;
import input.InputHandler;
import map.WorldMap;
import util.CollisionDetector;
import util.Vector2D;

import java.awt.event.KeyEvent;

/**
 * Represents the player's position, facing direction, and movement state
 * within the world. The player is a {@link LivingEntity}: position, collision
 * radius, and health are inherited, and this class remains the single owner of
 * the player's coordinates. All positions and distances are in tiles. Movement is
 * checked against wall collision on each axis independently, allowing motion
 * to continue along an unblocked axis even when the other axis is blocked.
 * Holds no rendering logic; exposes position and angle for consumption by the renderer.
 */
public class Player extends LivingEntity {

    /** Radians of rotation applied per pixel of horizontal mouse movement. */
    private static final double MOUSE_ROTATION_SENSITIVITY = 0.005;

    /** Starting and maximum player health. */
    private static final int DEFAULT_MAX_HEALTH = 100;

    /** Maximum distance, in tiles, at which a looked-at object can be interacted with. */
    private static final double INTERACTION_RANGE = 1.5;

    private double directionAngle;
    private final double moveSpeed;
    private final double rotationSpeed;

    /**
     * Constructs a Player with an initial position, facing angle, and
     * movement constants.
     *
     * @param startX starting world-space x coordinate, in tiles
     * @param startY starting world-space y coordinate, in tiles
     * @param startAngle initial facing direction, in radians
     * @param moveSpeed linear movement speed, in tiles per second
     * @param rotationSpeed rotational speed, in radians per second
     */
    public Player(double startX, double startY, double startAngle,
                  double moveSpeed, double rotationSpeed) {
        super(startX, startY, CollisionDetector.DEFAULT_PLAYER_RADIUS, DEFAULT_MAX_HEALTH);
        this.directionAngle = startAngle;
        this.moveSpeed = moveSpeed;
        this.rotationSpeed = rotationSpeed;
    }

    /**
     * Polls current key and mouse state and applies the corresponding
     * movement and rotation for a single frame. Intended to be called once
     * per game loop iteration.
     *
     * @param map world map, passed through to movement methods for collision checks
     * @param input input handler providing current key state and accumulated mouse movement
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void update(WorldMap map, InputHandler input, double dt) {
        applyKeyboardMovement(map, input, dt);
        applyRotation(input, dt);
    }

    /**
     * Interacts with the nearest {@link Interactable} the player is looking at
     * within interaction range. Walls block the line of sight, and the target may
     * still refuse through {@link Interactable#canInteract}.
     *
     * @param manager manager providing the entity and wall queries
     * @return the object interacted with, or null if nothing was in reach or the target refused
     */
    public Interactable interact(EntityManager manager) {
        Interactable target = manager.firstAlongRay(
                Interactable.class, getX(), getY(),
                Math.cos(directionAngle), Math.sin(directionAngle), INTERACTION_RANGE);

        if (target == null || !target.canInteract(this)) {
            return null;
        }
        target.interact(this);
        return target;
    }

    /**
     * Combines the held movement keys into one direction vector, normalizes
     * it, and moves once. Normalizing keeps diagonal movement (for example
     * W and D together) at the same speed as straight movement, and a single
     * collision resolution replaces up to four separate ones. Opposing keys cancel.
     *
     * @param map world map used for collision checks
     * @param input input handler providing current key state
     * @param dt elapsed time since the previous frame, in seconds
     */
    private void applyKeyboardMovement(WorldMap map, InputHandler input, double dt) {
        int forwardAxis = axisValue(input.isKeyDown(KeyEvent.VK_W), input.isKeyDown(KeyEvent.VK_S));
        int strafeAxis = axisValue(input.isKeyDown(KeyEvent.VK_D), input.isKeyDown(KeyEvent.VK_A));

        if (forwardAxis == 0 && strafeAxis == 0) {
            return;
        }

        Vector2D forward = Vector2D.fromAngle(directionAngle);
        Vector2D right = Vector2D.fromAngle(directionAngle + Math.PI / 2);
        Vector2D displacement = forward.scale(forwardAxis)
                .add(right.scale(strafeAxis))
                .normalize()
                .scale(moveSpeed * dt);

        applyMovement(displacement.getX(), displacement.getY(), map);
    }

    /**
     * Applies keyboard and mouse rotation for a single frame.
     *
     * @param input input handler providing key state and accumulated mouse movement
     * @param dt elapsed time since the previous frame, in seconds
     */
    private void applyRotation(InputHandler input, double dt) {
        if (input.isKeyDown(KeyEvent.VK_LEFT)) {
            rotate(-rotationSpeed * dt);
        }
        if (input.isKeyDown(KeyEvent.VK_RIGHT)) {
            rotate(rotationSpeed * dt);
        }

        double mouseDeltaX = input.getMouseDeltaX();
        if (mouseDeltaX != 0.0) {
            rotate(mouseDeltaX * MOUSE_ROTATION_SENSITIVITY);
        }
    }

    /**
     * Converts a pair of opposing key states into a signed axis value.
     *
     * @param positive true if the key for the positive direction is held
     * @param negative true if the key for the negative direction is held
     * @return 1 for positive only, -1 for negative only, 0 for neither or both
     */
    private static int axisValue(boolean positive, boolean negative) {
        return (positive ? 1 : 0) - (negative ? 1 : 0);
    }

    /**
     * Advances position along the current facing direction.
     *
     * @param map world map used for collision checks
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void moveForward(WorldMap map, double dt) {
        moveRelative(0.0, moveSpeed * dt, map);
    }

    /**
     * Moves position opposite to the current facing direction.
     *
     * @param map world map used for collision checks
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void moveBackward(WorldMap map, double dt) {
        moveRelative(Math.PI, moveSpeed * dt, map);
    }

    /**
     * Moves position perpendicular to the facing direction, toward the left
     * side, at the configured move speed.
     *
     * @param map world map used for collision checks
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void strafeLeft(WorldMap map, double dt) {
        moveRelative(-Math.PI / 2, moveSpeed * dt, map);
    }

    /**
     * Moves position perpendicular to the facing direction, toward the right
     * side, at the configured move speed.
     *
     * @param map world map used for collision checks
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void strafeRight(WorldMap map, double dt) {
        moveRelative(Math.PI / 2, moveSpeed * dt, map);
    }

    /**
     * Moves a distance along a direction offset from the facing direction.
     * Shared by all four directional movement methods.
     *
     * @param angleOffset offset from the facing direction, in radians (0 = forward, PI/2 = right)
     * @param distance distance to move, in tiles
     * @param map world map used for collision checks
     */
    private void moveRelative(double angleOffset, double distance, WorldMap map) {
        double angle = directionAngle + angleOffset;
        applyMovement(Math.cos(angle) * distance, Math.sin(angle) * distance, map);
    }

    /**
     * Applies a candidate displacement through the shared sliding collision
     * resolution of {@link LivingEntity}'s base entity, so contact with a wall on
     * one axis does not prevent motion on the other.
     *
     * @param deltaX candidate change in x coordinate, in tiles
     * @param deltaY candidate change in y coordinate, in tiles
     * @param map world map used for collision checks
     */
    private void applyMovement(double deltaX, double deltaY, WorldMap map) {
        moveWithCollision(deltaX, deltaY, map);
    }

    /**
     * Adjusts the facing direction by a given delta and normalizes the
     * result to the range [0, 2π).
     *
     * @param deltaAngle change in facing direction, in radians; positive
     *                   values rotate clockwise
     */
    public void rotate(double deltaAngle) {
        directionAngle += deltaAngle;
        double twoPi = 2 * Math.PI;
        directionAngle = ((directionAngle % twoPi) + twoPi) % twoPi;
    }

    /**
     * Returns the current facing direction.
     *
     * @return facing angle, in radians, within the range [0, 2π)
     */
    public double getDirectionAngle() {
        return directionAngle;
    }
}
