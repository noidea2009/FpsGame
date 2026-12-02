package map;

import resource.ResourceLoader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parses text map files into tile grids and a player spawn position.
 * Each non-blank, non-comment line is one grid row of whitespace-separated
 * integer tiles; 0 is empty space, 1 or greater is a wall type, and a single
 * {@value #SPAWN_MARKER} marks the player spawn tile. Stateless utility.
 */
public final class MapLoader {

    /** Tile value in the map file that marks the player spawn position. */
    public static final int SPAWN_MARKER = 9;

    /** Regex matching one or more whitespace characters (spaces, tabs) separating tile values. */
    private static final Pattern TOKEN_DELIMITER = Pattern.compile("\\s+");

    /** Prefix marking a map file line as a comment to be skipped. */
    private static final String COMMENT_PREFIX = "#";

    /** Byte order mark that some editors prepend to UTF-8 files. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    /**
     * Result of loading a map file.
     *
     * @param grid   tile values indexed as {@code grid[row][column]}; the spawn tile is already replaced by 0
     * @param spawnX world-space x coordinate of the spawn tile center, in tiles
     * @param spawnY world-space y coordinate of the spawn tile center, in tiles
     */
    public record MapData(int[][] grid, double spawnX, double spawnY) {
    }

    /**
     * Private constructor prevents instantiation of this stateless utility class.
     */
    private MapLoader() {
    }

    /**
     * Reads and parses a map file. Row-length consistency and negative tile
     * values are validated later by {@link WorldMap#loadMap(int[][])}.
     *
     * @param resourcePath classpath or filesystem location of the map text file
     * @return the parsed grid and spawn position
     * @throws IOException              if the file cannot be read
     * @throws IllegalArgumentException if a token is not an integer, the file contains no rows,
     *                                  or the file does not contain exactly one spawn marker
     */
    public static MapData load(String resourcePath) throws IOException {
        List<int[]> rows = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(ResourceLoader.open(resourcePath), StandardCharsets.UTF_8))) {
            String rawLine;
            int lineNumber = 0;
            while ((rawLine = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && rawLine.startsWith(BYTE_ORDER_MARK)) {
                    rawLine = rawLine.substring(BYTE_ORDER_MARK.length());
                }
                String line = rawLine.strip();
                // Blank lines and comment lines carry no tile data.
                if (line.isEmpty() || line.startsWith(COMMENT_PREFIX)) {
                    continue;
                }
                rows.add(parseRow(line, lineNumber));
            }
        }

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Map file contains no grid rows: " + resourcePath);
        }
        return extractSpawn(rows.toArray(new int[0][]));
    }

    /**
     * Locates the single spawn marker tile, converts its grid position to the
     * world-space center of that tile, and replaces the marker with 0 so the
     * spawn tile is walkable empty space.
     *
     * @param grid parsed tile grid; modified in place to clear the marker
     * @return the grid together with the spawn position
     * @throws IllegalArgumentException if the grid contains no spawn marker or more than one
     */
    private static MapData extractSpawn(int[][] grid) {
        int foundCol = -1;
        int foundRow = -1;
        int markerCount = 0;

        for (int row = 0; row < grid.length; row++) {
            for (int col = 0; col < grid[row].length; col++) {
                if (grid[row][col] == SPAWN_MARKER) {
                    foundCol = col;
                    foundRow = row;
                    markerCount++;
                    grid[row][col] = 0;
                }
            }
        }

        if (markerCount != 1) {
            throw new IllegalArgumentException(
                    "Map must contain exactly one spawn marker (" + SPAWN_MARKER
                            + "); found " + markerCount + ".");
        }

        return new MapData(grid, foundCol + 0.5, foundRow + 0.5);
    }

    /**
     * Splits a single map file line on whitespace and converts each token
     * to an integer tile value.
     *
     * @param line       trimmed, non-empty line of the map file
     * @param lineNumber one-based line number in the file, used in error messages
     * @return the tile values of the row, in column order
     * @throws IllegalArgumentException if any token is not a valid integer
     */
    private static int[] parseRow(String line, int lineNumber) {
        String[] tokens = TOKEN_DELIMITER.split(line);
        int[] row = new int[tokens.length];

        for (int col = 0; col < tokens.length; col++) {
            try {
                row[col] = Integer.parseInt(tokens[col]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Invalid tile value '" + tokens[col] + "' at line " + lineNumber
                                + ", column " + (col + 1) + ".", e);
            }
        }
        return row;
    }
}