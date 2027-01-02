package entity;

/**
 * Blue horizontal magical wave fired by a fully charged Moonlight Greatsword.
 * The wave travels at most 1.5 map tiles, passes through targets, and is also
 * removed early when it reaches a wall.
 */
public final class MoonlightArc extends ArchedProjectile {
    /** Maximum range measured from the launch point, in map tiles. */
    public static final double MAX_RANGE_TILES = 1.5;
    private static final double WIDTH_TILES = 0.65;
    private static final double SPEED_TILES_PER_SECOND = 8.0;

    /**
     * Creates a finite-range Moonlight Greatsword wave.
     *
     * @param x launch x coordinate, in tiles
     * @param y launch y coordinate, in tiles
     * @param angle direction, in radians
     * @param damage damage dealt to each target
     * @param owner entity that launched the wave
     */
    public MoonlightArc(double x, double y, double angle, int damage, Entity owner) {
        super(x, y, WIDTH_TILES, SPEED_TILES_PER_SECOND, angle, damage, owner, MAX_RANGE_TILES);
    }
}
