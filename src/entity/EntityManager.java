package entity;

import map.WorldMap;
import util.GridRaycaster;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import util.PathFinder;

/**
 * Owns every non-player entity and updates, queries, and removes them. The
 * player is held as a read-only reference typed as {@link Entity}: the player
 * object owns its own coordinates, and the manager reads them through that
 * reference, so no copy can drift out of date. The player is deliberately not
 * part of the entity list, which keeps sprite rendering and swarm queries free of
 * special cases.
 *
 * Entities are stored in an {@link ArrayList}. Iteration order carries no
 * meaning, so removal swaps the removed element with the last one, which keeps
 * removal O(1) per entity and the whole sweep O(n).
 */
public class EntityManager {

    private final List<Entity> entities = new ArrayList<>();
    private final List<Entity> entitiesView = Collections.unmodifiableList(entities);
    private final Entity player;
    private final WorldMap map;
    private final PathFinder pathFinder;

    /**
     * Constructs a manager.
     *
     * @param player the player entity; read for its coordinates, never added to the list
     * @param map    world map used for wall collision and line-of-sight checks
     * @throws NullPointerException if either argument is null
     */
    public EntityManager(Entity player, WorldMap map) {
        this.player = Objects.requireNonNull(player, "player");
        this.map = Objects.requireNonNull(map, "map");
        this.pathFinder = new PathFinder(map);

    }

    /**
     * Returns the player entity, for enemies that seek or attack it.
     *
     * @return the player, whose coordinates are owned by the player object
     */
    public Entity getPlayer() {
        return player;
    }

    /**
     * Returns the world map.
     *
     * @return world map used for wall queries
     */
    public WorldMap getMap() {
        return map;
    }

    /**
     * Returns the path planner shared by all enemies.
     *
     * @return the path planner
     */
    public PathFinder getPathFinder() {
        return pathFinder;
    }

    /**
     * Adds an entity. May be called during {@link #update(double)}; an entity
     * added then is updated in the same pass.
     *
     * @param entity entity to add
     * @throws NullPointerException     if the entity is null
     * @throws IllegalArgumentException if the entity is the player
     */
    public void addEntity(Entity entity) {
        Objects.requireNonNull(entity, "entity");
        if (entity == player) {
            throw new IllegalArgumentException("The player is not managed through the entity list.");
        }
        entities.add(entity);
    }

    /**
     * Marks an entity for removal. The entity leaves the list at the end of the
     * current or next update, so calling this during iteration is safe.
     *
     * @param entity entity to remove
     */
    public void removeEntity(Entity entity) {
        entity.deactivate();
    }

    /**
     * Returns a read-only view of the live entity list, intended for the
     * renderer and for systems that scan neighbors. The view reflects later
     * additions and removals and must not be modified.
     *
     * @return unmodifiable view of all managed entities
     */
    public List<Entity> getEntities() {
        return entitiesView;
    }

    /**
     * Updates every active entity, then removes the inactive ones.
     *
     * @param dt elapsed time since the previous frame, in seconds
     */
    public void update(double dt) {
        pathFinder.beginFrame();
        // Index loop: entities added during an update are visited without a concurrent-modification error.
        for (int i = 0; i < entities.size(); i++) {
            Entity entity = entities.get(i);
            if (entity.isActive()) {
                entity.update(dt, this);
            }
        }
        sweepInactive();
    }

    /**
     * Removes inactive entities by swapping each with the last element. The scan
     * runs backward, so the element swapped into a slot was already checked and
     * is known to be active.
     */
    private void sweepInactive() {
        for (int i = entities.size() - 1; i >= 0; i--) {
            if (!entities.get(i).isActive()) {
                int last = entities.size() - 1;
                entities.set(i, entities.get(last));
                entities.remove(last);
            }
        }
    }

    private static final Predicate<Entity> ANY_ENTITY = entity -> true;

    /**
     * Finds the nearest active entity of a given type that a ray strikes, with no extra filtering.
     *
     * @param type        attribute or class the entity must be an instance of
     * @param originX     ray origin x coordinate, in tiles
     * @param originY     ray origin y coordinate, in tiles
     * @param dirX        ray direction x component; must form a unit vector with dirY
     * @param dirY        ray direction y component; must form a unit vector with dirX
     * @param maxDistance maximum distance along the ray, in tiles
     * @param <T>         type of the requested attribute
     * @return the nearest struck entity cast to the requested type, or null if none is hit
     */
    public <T> T firstAlongRay(Class<T> type, double originX, double originY,
                               double dirX, double dirY, double maxDistance) {
        return firstAlongRay(type, originX, originY, dirX, dirY, maxDistance, ANY_ENTITY);
    }

    /**
     * Finds the nearest active entity of a given type that a ray strikes and that
     * the filter accepts. Walls block the ray. Rejected entities are skipped
     * entirely, so they never shadow an accepted entity behind them.
     *
     * @param type        attribute or class the entity must be an instance of
     * @param originX     ray origin x coordinate, in tiles
     * @param originY     ray origin y coordinate, in tiles
     * @param dirX        ray direction x component; must form a unit vector with dirY
     * @param dirY        ray direction y component; must form a unit vector with dirX
     * @param maxDistance maximum distance along the ray, in tiles
     * @param filter      extra condition an entity must satisfy to be considered
     * @param <T>         type of the requested attribute
     * @return the nearest accepted entity cast to the requested type, or null if none is hit
     */
    public <T> T firstAlongRay(Class<T> type, double originX, double originY,
                               double dirX, double dirY, double maxDistance,
                               Predicate<? super Entity> filter) {
        double wallDistance = GridRaycaster.cast(map, originX, originY, dirX, dirY).getDistance();
        double nearestDistance = Math.min(maxDistance, wallDistance);
        Entity nearest = null;

        for (int i = 0; i < entities.size(); i++) {
            Entity entity = entities.get(i);
            if (!entity.isActive() || !type.isInstance(entity) || !filter.test(entity)) {
                continue;
            }
            double hitDistance = rayHitDistance(entity, originX, originY, dirX, dirY);
            if (hitDistance <= nearestDistance) {
                nearestDistance = hitDistance;
                nearest = entity;
            }
        }
        return type.cast(nearest);
    }

    /**
     * Intersects a ray with an entity's collision circle.
     *
     * @param entity  entity whose circle is tested
     * @param originX ray origin x coordinate, in tiles
     * @param originY ray origin y coordinate, in tiles
     * @param dirX    ray direction x component; unit length with dirY
     * @param dirY    ray direction y component; unit length with dirX
     * @return distance along the ray to the circle's near edge (0 if the origin is
     *         inside the circle), or {@link Double#POSITIVE_INFINITY} on a miss
     */
     static double rayHitDistance(Entity entity, double originX, double originY,
                                         double dirX, double dirY) {
        double toX = entity.getX() - originX;
        double toY = entity.getY() - originY;
        double radiusSquared = entity.getRadius() * entity.getRadius();
        double distanceSquared = toX * toX + toY * toY;

        if (distanceSquared <= radiusSquared) {
            return 0.0;
        }

        // Projection of the offset onto the ray; negative means the entity is behind the origin.
        double along = toX * dirX + toY * dirY;
        if (along < 0.0) {
            return Double.POSITIVE_INFINITY;
        }

        double perpendicularSquared = distanceSquared - along * along;
        if (perpendicularSquared > radiusSquared) {
            return Double.POSITIVE_INFINITY;
        }
        return along - Math.sqrt(radiusSquared - perpendicularSquared);
    }

}
