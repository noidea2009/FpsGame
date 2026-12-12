package entity;

import map.WorldMap;
import util.CollisionDetector;
import util.Vector2D;

/**
 * Base class for every object that exists at a position in the world: the
 * player, enemies, pickups, and decorations. Stores only the state all of them
 * share (position, collision radius, active flag). Optional attributes are
 * attached through the {@link Damageable} and {@link Interactable} interfaces, so
 * an object carries only the attributes it actually has. All positions and
 * distances are in tiles. This package never depends on the player package, so
 * the player can extend this class without creating a package cycle.
 */
public abstract class Entity {

    private double x;
    private double y;
    private final double radius;
    private boolean active = true;

    /**
     * Constructs an entity at a position.
     *
     * @param x      starting world-space x coordinate, in tiles
     * @param y      starting world-space y coordinate, in tiles
     * @param radius collision radius, in tiles; must be positive
     * @throws IllegalArgumentException if the radius is not positive
     */
    protected Entity(double x, double y, double radius) {
        if (radius <= 0.0) {
            throw new IllegalArgumentException("Entity radius must be positive.");
        }
        this.x = x;
        this.y = y;
        this.radius = radius;
    }

    /**
     * Returns the current world-space x coordinate.
     *
     * @return x coordinate, in tiles
     */
    public final double getX() {
        return x;
    }

    /**
     * Returns the current world-space y coordinate.
     *
     * @return y coordinate, in tiles
     */
    public final double getY() {
        return y;
    }

    /**
     * Returns the collision radius used for wall collision and ray hit tests.
     *
     * @return radius, in tiles
     */
    public final double getRadius() {
        return radius;
    }

    /**
     * Reports whether the entity still participates in the world. Inactive
     * entities are skipped by every system and removed by the manager at the end
     * of its next update.
     *
     * @return true while the entity is active
     */
    public final boolean isActive() {
        return active;
    }

    /**
     * Marks the entity for removal. Removal itself is deferred to the end of the
     * manager's update, so deactivating during iteration is safe.
     */
    public final void deactivate() {
        active = false;
    }

    /**
     * Calculates the squared distance between the centers of two entities.
     * Avoids the square root, so it suits range comparisons.
     *
     * @param other entity to measure to
     * @return squared distance, in tiles squared
     */
    public final double distanceSquaredTo(Entity other) {
        double dx = other.x - x;
        double dy = other.y - y;
        return dx * dx + dy * dy;
    }

    /**
     * Calculates the distance between the centers of two entities.
     *
     * @param other entity to measure to
     * @return distance, in tiles
     */
    public final double distanceTo(Entity other) {
        return Math.sqrt(distanceSquaredTo(other));
    }

    /**
     * Places the entity at an exact position without any collision check. Intended
     * for subclasses that resolve their own collision, such as projectiles that
     * stop precisely at a wall hit point.
     *
     * @param newX new world-space x coordinate, in tiles
     * @param newY new world-space y coordinate, in tiles
     */
    protected final void setPosition(double newX, double newY) {
        x = newX;
        y = newY;
    }

    /**
     * Moves the entity by a displacement using sliding wall collision with the
     * entity's own radius. Contact on one axis does not block movement on the other.
     *
     * @param deltaX candidate change in x, in tiles
     * @param deltaY candidate change in y, in tiles
     * @param map    world map providing wall queries
     */
    protected final void moveWithCollision(double deltaX, double deltaY, WorldMap map) {
        Vector2D resolved = CollisionDetector.moveWithSliding(x, y, deltaX, deltaY, radius, map);
        x = resolved.getX();
        y = resolved.getY();
    }

    /**
     * Advances the entity by one frame. The default does nothing, so static
     * entities need no override. Entities that need the player, the map, or
     * neighboring entities read them from the manager.
     *
     * @param dt      elapsed time since the previous frame, in seconds
     * @param manager manager owning this entity
     */
    public void update(double dt, EntityManager manager) {
    }
}
