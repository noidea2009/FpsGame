package util;

import map.WorldMap;

/**
 * Stateless utility performing circle-vs-grid collision checks between a
 * player-sized body and wall tiles in a WorldMap, plus axis-separated
 * "sliding" movement shared by every moving actor (player, enemies). All
 * distances are in tiles. Contact along one axis does not block movement along
 * the other, producing a sliding effect against walls.
 */
public class CollisionDetector {

    /** Default player collision radius, in tiles. */
    public static final double DEFAULT_PLAYER_RADIUS = 0.2;

    /**
     * Private constructor prevents instantiation of this stateless utility class.
     */
    private CollisionDetector() {
    }

    /**
     * Determines whether a body of the given radius, centered at the given
     * world-space position, is free of wall overlap. The four corners of the
     * square bounding the body are checked against the grid, so a wall corner
     * touching the body diagonally is detected as well as flat contact.
     *
     * @param x      world-space x coordinate of the body center, in tiles
     * @param y      world-space y coordinate of the body center, in tiles
     * @param radius collision radius, in tiles
     * @param map    world map providing wall queries
     * @return true if the position is free of wall overlap, false if any sampled corner falls on a wall
     */
    public static boolean canMoveTo(double x, double y, double radius, WorldMap map) {
        return !(map.isWall(x - radius, y - radius)
                || map.isWall(x + radius, y - radius)
                || map.isWall(x - radius, y + radius)
                || map.isWall(x + radius, y + radius));
    }

    /**
     * Determines whether a body of the default player radius, centered at
     * the given world-space position, is free of wall overlap.
     *
     * @param x   world-space x coordinate of the body center, in tiles
     * @param y   world-space y coordinate of the body center, in tiles
     * @param map world map providing wall queries
     * @return true if the position is free of wall overlap, false otherwise
     */
    public static boolean canMoveTo(double x, double y, WorldMap map) {
        return canMoveTo(x, y, DEFAULT_PLAYER_RADIUS, map);
    }

    /**
     * Applies a candidate displacement to a position, checking the x and y
     * components against wall collision separately. Each axis commits only if
     * the resulting position, combined with the already-resolved position on
     * the other axis, is free of wall overlap. This produces sliding contact
     * along walls rather than a full stop on diagonal contact.
     *
     * @param x      current world-space x coordinate, in tiles
     * @param y      current world-space y coordinate, in tiles
     * @param deltaX candidate change in x, in tiles
     * @param deltaY candidate change in y, in tiles
     * @param radius collision radius, in tiles
     * @param map    world map providing wall queries
     * @return the resolved position after sliding collision
     */
    public static Vector2D moveWithSliding(double x, double y, double deltaX, double deltaY,
                                           double radius, WorldMap map) {
        double resolvedX = x;
        double resolvedY = y;

        if (canMoveTo(x + deltaX, y, radius, map)) {
            resolvedX = x + deltaX;
        }
        if (canMoveTo(resolvedX, y + deltaY, radius, map)) {
            resolvedY = y + deltaY;
        }
        return new Vector2D(resolvedX, resolvedY);
    }

    /**
     * Applies sliding movement using the default player radius.
     *
     * @param x      current world-space x coordinate, in tiles
     * @param y      current world-space y coordinate, in tiles
     * @param deltaX candidate change in x, in tiles
     * @param deltaY candidate change in y, in tiles
     * @param map    world map providing wall queries
     * @return the resolved position after sliding collision
     */
    public static Vector2D moveWithSliding(double x, double y, double deltaX, double deltaY, WorldMap map) {
        return moveWithSliding(x, y, deltaX, deltaY, DEFAULT_PLAYER_RADIUS, map);
    }
}