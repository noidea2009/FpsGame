package graphics;

import resource.ResourceLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/**
 * Immutable wall or sprite texture stored as packed 0xRRGGBB pixels.
 * Created from a rectangular region of an image file, so a single panel
 * can be cropped out of a larger source image. Pixels are stored column-major
 * (all pixels of one column are contiguous) because the renderer draws walls
 * as vertical strips, which makes each strip read sequential memory.
 * Coordinates passed to {@link #getPixel(int, int)} wrap around the texture edges.
 */
public class Texture {

    /** Mask removing the alpha channel from a packed ARGB value. */
    private static final int RGB_MASK = 0xFFFFFF;

    private final int width;
    private final int height;

    /** Column-major pixel data: index = x * height + y. */
    private final int[] pixels;

    /**
     * Constructs a texture from existing pixel data. The data is copied into
     * column-major storage, so later changes to the supplied array do not affect the texture.
     *
     * @param width  texture width in pixels; must be positive
     * @param height texture height in pixels; must be positive
     * @param pixels packed 0xRRGGBB values in row-major order; length must equal width * height
     * @throws IllegalArgumentException if dimensions are not positive or the pixel array length does not match
     */
    public Texture(int width, int height, int[] pixels) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Texture dimensions must be positive.");
        }
        if (pixels == null || pixels.length != width * height) {
            throw new IllegalArgumentException("Pixel array length must equal width * height.");
        }
        this.width = width;
        this.height = height;
        this.pixels = new int[pixels.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                this.pixels[x * height + y] = pixels[y * width + x];
            }
        }
    }

    /**
     * Creates a 1x1 texture of a single color. Serves as a fallback
     * when no image-based texture has been assigned.
     *
     * @param rgb packed 0xRRGGBB color
     * @return a solid-color texture
     */
    public static Texture solid(int rgb) {
        return new Texture(1, 1, new int[]{rgb & RGB_MASK});
    }

    /**
     * Loads an image asset and crops a square region into a texture.
     *
     * @param resourcePath classpath or filesystem location of the image
     * @param srcX         left edge of the crop region, in source pixels
     * @param srcY         top edge of the crop region, in source pixels
     * @param regionSize   width and height of the square crop region, in source pixels
     * @return a texture containing the cropped region
     * @throws IOException              if the asset cannot be read or is not a supported image
     * @throws IllegalArgumentException if the crop region extends outside the image
     */
    public static Texture load(String resourcePath, int srcX, int srcY, int regionSize) throws IOException {
        BufferedImage image;
        try (InputStream stream = ResourceLoader.open(resourcePath)) {
            image = ImageIO.read(stream);
        }
        if (image == null) {
            throw new IOException("Unsupported or unreadable image: " + resourcePath);
        }
        return fromImage(image, srcX, srcY, regionSize, regionSize);
    }

    /**
     * Crops a rectangular region of an already-loaded image into a texture.
     *
     * @param image        source image
     * @param srcX         left edge of the crop region, in source pixels
     * @param srcY         top edge of the crop region, in source pixels
     * @param regionWidth  crop region width in pixels
     * @param regionHeight crop region height in pixels
     * @return a texture containing the cropped region, alpha discarded
     * @throws IllegalArgumentException if the region is empty or extends outside the image
     */
    public static Texture fromImage(BufferedImage image, int srcX, int srcY,
                                    int regionWidth, int regionHeight) {
        if (regionWidth <= 0 || regionHeight <= 0
                || srcX < 0 || srcY < 0
                || srcX + regionWidth > image.getWidth()
                || srcY + regionHeight > image.getHeight()) {
            throw new IllegalArgumentException("Crop region lies outside the source image.");
        }

        int[] argb = image.getRGB(srcX, srcY, regionWidth, regionHeight, null, 0, regionWidth);
        for (int i = 0; i < argb.length; i++) {
            argb[i] &= RGB_MASK;
        }
        return new Texture(regionWidth, regionHeight, argb);
    }

    /**
     * Returns the packed color at a pixel position. Coordinates outside
     * the texture wrap around, so the texture tiles indefinitely.
     * {@link Math#floorMod(int, int)} keeps negative coordinates wrapping
     * correctly instead of producing negative array indices.
     *
     * @param x pixel column
     * @param y pixel row
     * @return packed 0xRRGGBB color
     */
    public int getPixel(int x, int y) {
        return pixels[Math.floorMod(x, width) * height + Math.floorMod(y, height)];
    }

    /**
     * Returns the packed color at a pixel position without wrapping or bounds
     * handling. Intended for the renderer's inner loop, where coordinates are
     * already guaranteed to lie within the texture.
     *
     * @param x pixel column, in the range [0, width - 1]
     * @param y pixel row, in the range [0, height - 1]
     * @return packed 0xRRGGBB color
     */
    int getPixelUnchecked(int x, int y) {
        return pixels[x * height + y];
    }

    /**
     * Returns the texture width.
     *
     * @return width in pixels
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the texture height.
     *
     * @return height in pixels
     */
    public int getHeight() {
        return height;
    }
}