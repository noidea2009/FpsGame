package graphics;

/**
 * Distance-based brightness shared by wall and sprite rendering, so both fade
 * to the same minimum shade at the same range. Brightness is a fixed-point
 * multiplier where {@link #SHADE_ONE} represents 1.0, which keeps per-pixel
 * work in integer math. Stateless utility.
 */
final class Shading {

    /** Fixed-point scale where 256 represents a shade multiplier of 1.0. */
    static final int SHADE_ONE = 256;

    /** Distance, in tiles, beyond which surfaces are drawn at minimum shade. */
    private static final double MAX_VIEW_DISTANCE = 12.5;

    /** Minimum shade multiplier applied regardless of distance, so far surfaces remain visible. */
    private static final double MIN_SHADE = 0.3;

    /**
     * Private constructor prevents instantiation of this stateless utility class.
     */
    private Shading() {
    }

    /**
     * Computes the fixed-point brightness multiplier for a perpendicular distance.
     *
     * @param distance perpendicular distance to the surface, in tiles
     * @return multiplier where {@link #SHADE_ONE} means full brightness
     */
    static int distanceShade(double distance) {
        double shade = Math.max(MIN_SHADE, 1.0 - (distance / MAX_VIEW_DISTANCE));
        return (int) (shade * SHADE_ONE);
    }

    /**
     * Scales the brightness of a packed color using integer math. Any alpha
     * channel in the input is dropped.
     *
     * @param rgb   packed color; only the 0xRRGGBB bits are used
     * @param shade fixed-point multiplier where {@link #SHADE_ONE} means unchanged
     * @return the shaded packed 0xRRGGBB color
     */
    static int apply(int rgb, int shade) {
        int r = (((rgb >> 16) & 0xFF) * shade) >> 8;
        int g = (((rgb >> 8) & 0xFF) * shade) >> 8;
        int b = ((rgb & 0xFF) * shade) >> 8;
        return (r << 16) | (g << 8) | b;
    }
}
