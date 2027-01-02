package graphics;

import resource.ResourceLoader;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Melee animation played from numbered images (1.png, 2.png, and so on),
 * each stretched over the whole canvas. All images are loaded once.
 */
public final class FrameSequenceOverlay implements MeleeOverlay {

    private final BufferedImage[] frames;

    /**
     * Loads the animation frames.
     *
     * @param folder     asset folder containing the images
     * @param frameCount number of images, numbered from 1; must be positive
     * @throws IllegalArgumentException if frameCount is not positive
     * @throws UncheckedIOException     if an image is missing or unreadable
     */
    public FrameSequenceOverlay(String folder, int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("Frame count must be positive.");
        }
        frames = new BufferedImage[frameCount];
        for (int i = 0; i < frameCount; i++) {
            frames[i] = load(folder + "/" + (i + 1) + ".png");
        }
    }
    /**
     * Loads every consecutively numbered frame in a folder, starting at 1.png.
     *
     * @param folder asset folder containing the images
     * @throws IllegalArgumentException if the folder has no 1.png
     * @throws UncheckedIOException     if an image is unreadable
     */
    public FrameSequenceOverlay(String folder) {
        this(folder, countFrames(folder));
    }

    /**
     * Counts the consecutively numbered images in a folder.
     *
     * @param folder asset folder containing the images
     * @return number of images found before the first gap
     */
    private static int countFrames(String folder) {
        int count = 0;
        while (true) {
            try (InputStream stream = ResourceLoader.open(folder + "/" + (count + 1) + ".png")) {
                count++;
            } catch (IOException e) {
                return count;
            }
        }
    }
    /** {@inheritDoc} */
    @Override
    public void draw(Graphics2D g, double progress, int width, int height) {
        int index = Math.min((int) (progress * frames.length), frames.length - 1);
        g.drawImage(frames[index], 0, 0, width, height, null);
    }

    /**
     * Reads one image.
     *
     * @param path asset path of the image
     * @return the decoded image
     * @throws UncheckedIOException if the image is missing or unreadable
     */
    private static BufferedImage load(String path) {
        try (InputStream stream = ResourceLoader.open(path)) {
            BufferedImage image = ImageIO.read(stream);
            if (image == null) {
                throw new IOException("Unsupported image: " + path);
            }
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read frame: " + path, e);
        }
    }
}