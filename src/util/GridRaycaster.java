package util;

import map.WorldMap;

/**
 * Stateless DDA (Digital Differential Analyzer) grid traversal shared by every
 * system that needs to trace a ray through the world: wall rendering, enemy
 * line-of-sight checks, and hitscan weapons. The caster has no knowledge of the
 * player or the screen; callers supply an origin and a direction in tile units.
 */
public final class GridRaycaster {

    /**
     * Private constructor prevents instantiation of this stateless utility class.
     */
    private GridRaycaster() {
    }

    /**
     * Finds the nearest wall intersection along a ray. The traversal walks grid
     * cells one boundary at a time. The returned distance is the ray parameter
     * {@code t} in {@code origin + direction * t}: with a unit direction it is the
     * Euclidean distance, and with a camera-plane direction
     * ({@code facing + plane * cameraX}) it equals the perpendicular distance to
     * the camera plane, so no fisheye correction is required.
     * Cells outside the grid count as walls, so every ray terminates.
     *
     * @param map     world map queried for wall cells
     * @param originX ray origin x coordinate, in tiles
     * @param originY ray origin y coordinate, in tiles
     * @param dirX    ray direction x component; need not be normalized
     * @param dirY    ray direction y component; need not be normalized
     * @return the nearest wall intersection along the ray
     * @throws IllegalArgumentException if both direction components are zero
     */
    public static RaycastHit cast(WorldMap map, double originX, double originY, double dirX, double dirY) {
        if (dirX == 0 && dirY == 0) {
            throw new IllegalArgumentException("Ray direction must be non-zero.");
        }

        int mapX = (int) Math.floor(originX);
        int mapY = (int) Math.floor(originY);

        // Ray parameter needed to cross one full cell along each axis; infinite when parallel to that axis.
        double deltaDistX = (dirX == 0) ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirX);
        double deltaDistY = (dirY == 0) ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dirY);

        int stepX;
        int stepY;
        double sideDistX;
        double sideDistY;

        if (dirX < 0) {
            stepX = -1;
            sideDistX = (originX - mapX) * deltaDistX;
        } else {
            stepX = 1;
            sideDistX = (mapX + 1 - originX) * deltaDistX;
        }

        if (dirY < 0) {
            stepY = -1;
            sideDistY = (originY - mapY) * deltaDistY;
        } else {
            stepY = 1;
            sideDistY = (mapY + 1 - originY) * deltaDistY;
        }

        // A ray crosses at most width + height cells before leaving the grid,
        // where getTileOrWall reports a wall and the loop terminates.
        int maxSteps = map.getWidth() + map.getHeight() + 2;
        boolean hitVerticalLine = false;
        int tile = 0;

        for (int step = 0; step < maxSteps; step++) {
            if (sideDistX < sideDistY) {
                sideDistX += deltaDistX;
                mapX += stepX;
                hitVerticalLine = true;
            } else {
                sideDistY += deltaDistY;
                mapY += stepY;
                hitVerticalLine = false;
            }

            tile = map.getTileOrWall(mapX, mapY);
            if (tile != 0) {
                break;
            }
        }

        // The side distance was advanced past the struck boundary, so one cell step is subtracted.
        double distance = hitVerticalLine ? sideDistX - deltaDistX : sideDistY - deltaDistY;

        return new RaycastHit(
                distance,
                originX + dirX * distance,
                originY + dirY * distance,
                tile,
                hitVerticalLine);
    }
}