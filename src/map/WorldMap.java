package map;

/**
 * Stores a 2D grid-based world and exposes read-only spatial queries
 * for movement, collision, and rendering systems. World-space units are
 * tiles: one tile spans exactly 1.0 world unit on each axis, so the tile at
 * grid column {@code c} and row {@code r} covers world x in [c, c + 1) and
 * world y in [r, r + 1). Tiles are stored in a single row-major array.
 */
public class WorldMap {

    /** Tile value reported for any cell outside the grid; behaves as a wall of type 1. */
    public static final int OUT_OF_BOUNDS_TILE = 1;

    private int[] tiles = new int[0];
    private int width;
    private int height;

    /**
     * Loads and validates grid data into the map.
     * Rejects null data, non-rectangular rows, empty dimensions,
     * and negative tile values, then copies the data into internal storage so
     * later changes to the supplied array do not affect the map.
     *
     * @param data two-dimensional array representing wall layout, indexed as
     *             {@code data[row][column]}; 0 indicates empty space, 1 or greater indicates a wall type
     * @throws IllegalArgumentException if data is null, empty, non-rectangular,
     *                                  or contains negative tile values
     */
    public void loadMap(int[][] data) {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Grid data cannot be null or empty.");
        }
        int expectedRowLength = data[0] == null ? 0 : data[0].length;
        if (expectedRowLength == 0) {
            throw new IllegalArgumentException("Grid rows cannot be empty.");
        }

        int[] flattened = new int[data.length * expectedRowLength];
        for (int row = 0; row < data.length; row++) {
            if (data[row] == null || data[row].length != expectedRowLength) {
                throw new IllegalArgumentException(
                        "Grid row " + row + " has inconsistent length; expected " + expectedRowLength + "."
                );
            }
            for (int col = 0; col < expectedRowLength; col++) {
                if (data[row][col] < 0) {
                    throw new IllegalArgumentException(
                            "Negative tile value at row " + row + ", column " + col + "."
                    );
                }
                flattened[row * expectedRowLength + col] = data[row][col];
            }
        }

        this.tiles = flattened;
        this.height = data.length;
        this.width = expectedRowLength;
    }

    /**
     * Determines whether a world-space position falls inside a wall tile.
     * Coordinates are floored (not truncated) to a tile index, so negative
     * coordinates correctly resolve to out-of-bounds cells. Positions outside
     * the grid boundaries are treated as walls, preventing movement past the
     * edge of the map.
     *
     * @param x world-space x coordinate, in tiles
     * @param y world-space y coordinate, in tiles
     * @return true if the position is a wall or out of bounds, false if the tile is empty space
     */
    public boolean isWall(double x, double y) {
        return getTileOrWall((int) Math.floor(x), (int) Math.floor(y)) != 0;
    }

    /**
     * Determines whether a grid-space cell contains a wall.
     * Indices outside the grid boundaries are treated as walls.
     *
     * @param gridX grid-space column index
     * @param gridY grid-space row index
     * @return true if the cell is a wall or out of bounds, false if the tile is empty space
     */
    public boolean isWallAtGrid(int gridX, int gridY) {
        return getTileOrWall(gridX, gridY) != 0;
    }

    /**
     * Retrieves the tile value at a grid-space position without requiring a
     * bounds check by the caller. Cells outside the grid report
     * {@link #OUT_OF_BOUNDS_TILE}, so a caller stepping through the grid one
     * cell at a time (such as a DDA raycasting loop) can read the tile and
     * test for a wall with a single lookup per iteration.
     *
     * @param gridX grid-space column index
     * @param gridY grid-space row index
     * @return tile value at the position; 0 for empty space, 1 or greater for wall type,
     *         {@link #OUT_OF_BOUNDS_TILE} outside the grid
     */
    public int getTileOrWall(int gridX, int gridY) {
        if (gridX < 0 || gridX >= width || gridY < 0 || gridY >= height) {
            return OUT_OF_BOUNDS_TILE;
        }
        return tiles[gridY * width + gridX];
    }

    /**
     * Retrieves the tile value at a given in-bounds grid-space position.
     *
     * @param x grid-space column index
     * @param y grid-space row index
     * @return tile value at the given position; 0 for empty space, 1 or greater for wall type
     * @throws IndexOutOfBoundsException if x or y falls outside the grid
     */
    public int getTile(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            throw new IndexOutOfBoundsException(
                    "Tile (" + x + ", " + y + ") is outside the " + width + "x" + height + " grid."
            );
        }
        return tiles[y * width + x];
    }

    /**
     * Returns the number of columns in the grid.
     *
     * @return grid width in tiles
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the number of rows in the grid.
     *
     * @return grid height in tiles
     */
    public int getHeight() {
        return height;
    }
}