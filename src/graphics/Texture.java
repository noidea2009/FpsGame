package graphics;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Responsibility:
 * Stores wall/sprite textures
 *
 * Fields:
 * int width, height;
 * int[] pixels; // RGB packed ints
 * Methods:
 * int getPixel(int x, int y)
 * Data Types:
 * Pixel data: int[] (fast rendering)
 * Ownership:
 * Loaded once by engine or resource loader
 * Shared immutable asset
 */

/**
 * Immutable wall or sprite texture stored as packed 0xRRGGBB pixels.
 * Created from a rectangular region of an image file, so a single panel
 * can be cropped out of a larger source image. Coordinates passed to
 * {@link #getPixel(int, int)} wrap around the texture edges.
 */
public class Texture {

    /** Mask removing the alpha channel from a packed ARGB value. */
    private static final int RGB_MASK = 0xFFFFFF;

    private final int width;
    private final int height;
    private final int[] pixels;

    /**
     * Constructs a texture from existing pixel data.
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
        this.pixels = pixels;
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
     * Loads an image file and crops a square region into a texture.
     *
     * @param path       location of the image file
     * @param srcX       left edge of the crop region, in source pixels
     * @param srcY       top edge of the crop region, in source pixels
     * @param regionSize width and height of the square crop region, in source pixels
     * @return a texture containing the cropped region
     * @throws IOException              if the file cannot be read or is not a supported image
     * @throws IllegalArgumentException if the crop region extends outside the image
     */
    public static Texture load(Path path, int srcX, int srcY, int regionSize) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) {
            throw new IOException("Unsupported or unreadable image: " + path);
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
     *
     * floorMod ensures that the pixels actually warp around
     * the array includes the RGB color of each pixel
     * @param x pixel column
     * @param y pixel row
     * @return packed 0xRRGGBB color
     */
    public int getPixel(int x, int y) {
        return pixels[Math.floorMod(y, height) * width + Math.floorMod(x, width)];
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
