package graphics;

import resource.ResourceLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * Immutable billboard image with per-pixel transparency, stored as packed
 * 0xAARRGGBB pixels. Unlike {@link Texture}, alpha is kept, so shaped cutouts
 * (an enemy silhouette, a placeholder circle) draw without a rectangular
 * background. Pixels are stored column-major (all pixels of one column are
 * contiguous) because the sprite renderer draws one vertical strip at a time.
 * A pixel is drawn only when its alpha reaches {@link #ALPHA_THRESHOLD}; there
 * is no blending, which keeps the inner draw loop to one write per pixel.
 */
public final class Sprite {

    /** Smallest alpha value, out of 255, at which a pixel is drawn. */
    public static final int ALPHA_THRESHOLD = 128;

    /** Alpha channel of a fully opaque packed ARGB value. */
    private static final int OPAQUE_ALPHA = 0xFF000000;

    /** Mask removing the alpha channel from a packed ARGB value. */
    private static final int RGB_MASK = 0xFFFFFF;

    private final int width;
    private final int height;

    /** Column-major pixel data: index = x * height + y. */
    private final int[] pixels;

    /** Index of the lowest pixel row containing a visible pixel; height - 1 if no pixel is visible. */
    private final int lowestVisibleRow;
    /**
     * Constructs a sprite from existing pixel data. The data is copied into
     * column-major storage, so later changes to the supplied array do not
     * affect the sprite.
     *
     * @param width  sprite width in pixels; must be positive
     * @param height sprite height in pixels; must be positive
     * @param argb   packed 0xAARRGGBB values in row-major order; length must equal width * height
     * @throws IllegalArgumentException if dimensions are not positive or the array length does not match
     */
    public Sprite(int width, int height, int[] argb) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Sprite dimensions must be positive.");
        }
        if (argb == null || argb.length != width * height) {
            throw new IllegalArgumentException("Pixel array length must equal width * height.");
        }
        this.width = width;
        this.height = height;
        this.pixels = new int[argb.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                this.pixels[x * height + y] = argb[y * width + x];
            }
        }
        this.lowestVisibleRow = findLowestVisibleRow(argb, width, height);
    }

    /**
     * Loads an image asset as a sprite, keeping its alpha channel.
     *
     * @param resourcePath classpath or filesystem location of the image
     * @return a sprite containing the whole image
     * @throws IOException if the asset cannot be read or is not a supported image
     */
    public static Sprite load(String resourcePath) throws IOException {
        BufferedImage image;
        try (InputStream stream = ResourceLoader.open(resourcePath)) {
            image = ImageIO.read(stream);
        }
        if (image == null) {
            throw new IOException("Unsupported or unreadable image: " + resourcePath);
        }
        return fromImage(image);
    }

    /**
     * Converts an already-loaded image into a sprite, keeping its alpha channel.
     *
     * @param image source image
     * @return a sprite containing the whole image
     */
    public static Sprite fromImage(BufferedImage image) {
        int imageWidth = image.getWidth();
        int imageHeight = image.getHeight();
        int[] argb = image.getRGB(0, 0, imageWidth, imageHeight, null, 0, imageWidth);
        return new Sprite(imageWidth, imageHeight, argb);
    }

    /**
     * Creates a placeholder sprite shaped as a filled circle on a transparent background.
     *
     * @param diameter circle diameter, and sprite width and height, in pixels; must be positive
     * @param rgb      packed 0xRRGGBB fill color
     * @return a square sprite containing the circle
     * @throws IllegalArgumentException if the diameter is not positive
     */
    public static Sprite circle(int diameter, int rgb) {
        requirePositiveSize(diameter);
        double radius = diameter / 2.0;
        int[] argb = new int[diameter * diameter];
        for (int y = 0; y < diameter; y++) {
            for (int x = 0; x < diameter; x++) {
                double offsetX = x + 0.5 - radius;
                double offsetY = y + 0.5 - radius;
                if (offsetX * offsetX + offsetY * offsetY <= radius * radius) {
                    argb[y * diameter + x] = OPAQUE_ALPHA | (rgb & RGB_MASK);
                }
            }
        }
        return new Sprite(diameter, diameter, argb);
    }
    // add: import java.util.Arrays;

    /**
     * Creates a placeholder sprite shaped as a filled square.
     *
     * @param size square width and height, in pixels; must be positive
     * @param rgb  packed 0xRRGGBB fill color
     * @return a square sprite filled with one opaque color
     * @throws IllegalArgumentException if the size is not positive
     */
    public static Sprite square(int size, int rgb) {
        requirePositiveSize(size);
        int[] argb = new int[size * size];
        Arrays.fill(argb, OPAQUE_ALPHA | (rgb & RGB_MASK));
        return new Sprite(size, size, argb);
    }

    /**
     * Returns a copy rotated 90 degrees clockwise, so a sprite pointing up
     * points right afterwards and a 30x40 image becomes 40x30.
     *
     * @return the rotated sprite
     */
    public Sprite rotatedClockwise() {
        int[] rotated = new int[pixels.length];
        // Rotated row y is source column y read bottom to top; storage is column-major, so each row is one reversed run.
        for (int destY = 0; destY < width; destY++) {
            for (int destX = 0; destX < height; destX++) {
                rotated[destY * height + destX] = pixels[destY * height + (height - 1 - destX)];
            }
        }
        return new Sprite(height, width, rotated);
    }
    /**
     * Creates a placeholder sprite shaped as a filled diamond on a transparent background.
     *
     * @param size diamond width and height, and sprite width and height, in pixels; must be positive
     * @param rgb  packed 0xRRGGBB fill color
     * @return a square sprite containing the diamond
     * @throws IllegalArgumentException if the size is not positive
     */
    public static Sprite diamond(int size, int rgb) {
        requirePositiveSize(size);
        double radius = size / 2.0;
        int[] argb = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double offsetX = Math.abs(x + 0.5 - radius);
                double offsetY = Math.abs(y + 0.5 - radius);
                if (offsetX + offsetY <= radius) {
                    argb[y * size + x] = OPAQUE_ALPHA | (rgb & RGB_MASK);
                }
            }
        }
        return new Sprite(size, size, argb);
    }
    /**
     * Creates a crescent that bulges upward and tapers at both ends.
     *
     * @param width  sprite width, in pixels; must be positive
     * @param height sprite height, in pixels; must be positive
     * @param rgb    packed 0xRRGGBB fill color
     * @return a sprite containing the crescent
     * @throws IllegalArgumentException if a dimension is not positive
     */
    public static Sprite arc(int width, int height, int rgb) {
        requirePositiveSize(width);
        requirePositiveSize(height);
        int[] argb = new int[width * height];
        for (int x = 0; x < width; x++) {
            double u = 2 * (x + 0.5) / width - 1;
            int top = (int) (u * u * height);
            int bottom = (int) Math.ceil((0.4 + 0.6 * u * u) * height);
            for (int y = top; y < Math.min(bottom, height); y++) {
                argb[y * width + x] = OPAQUE_ALPHA | (rgb & RGB_MASK);
            }
        }
        return new Sprite(width, height, argb);
    }

    /**
     * Scans the row-major source pixels from the bottom up for the first row
     * containing a pixel opaque enough to be drawn.
     *
     * @param argb   packed 0xAARRGGBB values in row-major order
     * @param width  sprite width in pixels
     * @param height sprite height in pixels
     * @return index of the lowest row with a visible pixel, or height - 1 if every pixel is transparent
     */
    private static int findLowestVisibleRow(int[] argb, int width, int height) {
        for (int y = height - 1; y >= 0; y--) {
            for (int x = 0; x < width; x++) {
                if (isVisible(argb[y * width + x])) {
                    return y;
                }
            }
        }
        return height - 1;
    }

    /**
     * Returns the number of fully transparent pixel rows below the lowest visible
     * pixel. The sprite renderer uses it to place the visible feet on the floor
     * instead of the bottom edge of the image.
     *
     * @return count of empty rows at the bottom of the image, zero if the bottom row is visible
     */
    int getTransparentRowsBelow() {
        return height - 1 - lowestVisibleRow;
    }
    /**
     * Rejects non-positive placeholder dimensions.
     *
     * @param size dimension to validate, in pixels
     * @throws IllegalArgumentException if the size is not positive
     */
    private static void requirePositiveSize(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Placeholder size must be positive.");
        }
    }

    /**
     * Reports whether a packed ARGB pixel is opaque enough to be drawn.
     *
     * @param argb packed 0xAARRGGBB pixel
     * @return true if the alpha channel reaches {@link #ALPHA_THRESHOLD}
     */
    static boolean isVisible(int argb) {
        return (argb >>> 24) >= ALPHA_THRESHOLD;
    }

    /**
     * Returns the packed color at a pixel position without wrapping or bounds
     * handling. Intended for the sprite renderer's inner loop, where coordinates
     * are already guaranteed to lie within the sprite.
     *
     * @param x pixel column, in the range [0, width - 1]
     * @param y pixel row, in the range [0, height - 1]
     * @return packed 0xAARRGGBB color
     */
    int getPixelUnchecked(int x, int y) {
        return pixels[x * height + y];
    }

    /**
     * Returns the sprite width.
     *
     * @return width in pixels
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the sprite height.
     *
     * @return height in pixels
     */
    public int getHeight() {
        return height;
    }
}
