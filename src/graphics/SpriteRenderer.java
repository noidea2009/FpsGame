package graphics;

import entity.Entity;

import java.util.Arrays;
import java.util.List;

/**
 * Draws entity sprites as camera-facing billboards into the frame buffer after
 * the wall pass. Each registered entity is projected through the inverse camera
 * matrix, sorted far to near (painter's algorithm) so nearer sprites overdraw
 * farther ones, and drawn column by column, skipping columns where a wall is
 * closer than the sprite. Sort buffers are parallel primitive arrays reused
 * across frames, so a frame allocates nothing per entity. Sprites rest on the
 * floor: the bottom edge sits where a one-tile-tall wall at the same depth
 * would meet the floor.
 */
final class SpriteRenderer {

    /**
     * Camera state needed to project world positions onto the screen.
     *
     * @param x               camera world x coordinate, in tiles
     * @param y               camera world y coordinate, in tiles
     * @param dirX            x component of the facing direction
     * @param dirY            y component of the facing direction
     * @param planeX          x component of the camera plane vector (points to screen right)
     * @param planeY          y component of the camera plane vector (points to screen right)
     * @param projectionScale pixels per tile at a perpendicular distance of one tile
     */
    record View(double x, double y, double dirX, double dirY,
                double planeX, double planeY, double projectionScale) {
    }

    /** Smallest perpendicular depth, in tiles, at which a sprite is still drawn. */
    private static final double MIN_DEPTH = 0.05;

    /** Upper bound on a projected sprite dimension, keeping integer math in range. */
    private static final double MAX_SPRITE_PIXELS = 100_000.0;

    /** Starting capacity of the per-frame draw lists. */
    private static final int INITIAL_CAPACITY = 32;

    private final SpriteRegistry registry;

    /** Draw list, ordered far to near; the four arrays below are parallel to it. */
    private Entity[] drawEntities = new Entity[INITIAL_CAPACITY];
    private SpriteStyle[] drawStyles = new SpriteStyle[INITIAL_CAPACITY];

    /** Signed distance along the camera plane, in tiles; positive is right of the view center. */
    private double[] drawLateral = new double[INITIAL_CAPACITY];

    /** Perpendicular distance to the camera plane, in tiles. */
    private double[] drawDepth = new double[INITIAL_CAPACITY];

    private int drawCount;

    /**
     * Constructs a sprite renderer.
     *
     * @param registry source of the style used for each entity class
     */
    SpriteRenderer(SpriteRegistry registry) {
        this.registry = registry;
    }

    /**
     * Draws every visible registered entity into a frame buffer.
     *
     * @param pixels   frame buffer, packed 0xRRGGBB, row-major
     * @param width    frame buffer width, in pixels
     * @param height   frame buffer height, in pixels
     * @param zBuffer  perpendicular wall distance per column, from the wall pass
     * @param view     camera used for the wall pass
     * @param entities entities to consider; inactive and unregistered ones are skipped
     */
    void render(int[] pixels, int width, int height, double[] zBuffer, View view, List<Entity> entities) {
        collectVisible(entities, view);
        for (int i = 0; i < drawCount; i++) {
            drawSprite(i, pixels, width, height, zBuffer, view.projectionScale());
        }
        // Entity references are cleared so removed entities are not retained between frames.
        Arrays.fill(drawEntities, 0, drawCount, null);
        Arrays.fill(drawStyles, 0, drawCount, null);
    }

    /**
     * Projects every drawable entity and inserts those in front of the camera
     * into the draw list, keeping it sorted by descending depth.
     *
     * @param entities candidate entities
     * @param view     camera used for projection
     */
    private void collectVisible(List<Entity> entities, View view) {
        drawCount = 0;
        double invDet = 1.0 / (view.planeX() * view.dirY() - view.dirX() * view.planeY());

        for (int i = 0; i < entities.size(); i++) {
            Entity entity = entities.get(i);
            if (!entity.isActive()) {
                continue;
            }
            SpriteStyle style = registry.find(entity.getClass());
            if (style == null) {
                continue;
            }

            double offsetX = entity.getX() - view.x();
            double offsetY = entity.getY() - view.y();
            double depth = invDet * (view.planeX() * offsetY - view.planeY() * offsetX);
            if (depth < MIN_DEPTH) {
                continue;
            }
            double lateral = invDet * (view.dirY() * offsetX - view.dirX() * offsetY);
            insertByDepth(entity, style, lateral, depth);
        }
    }

    /**
     * Inserts a sprite into the draw list at its depth-ordered position
     * (insertion sort). Entity counts are small, so the quadratic worst case
     * stays cheaper than sorting boxed objects with a comparator each frame.
     *
     * @param entity  entity to draw
     * @param style   style the entity is drawn with
     * @param lateral signed distance along the camera plane, in tiles
     * @param depth   perpendicular distance to the camera plane, in tiles
     */
    private void insertByDepth(Entity entity, SpriteStyle style, double lateral, double depth) {
        if (drawCount == drawEntities.length) {
            growDrawLists();
        }
        int slot = drawCount++;
        while (slot > 0 && drawDepth[slot - 1] < depth) {
            drawEntities[slot] = drawEntities[slot - 1];
            drawStyles[slot] = drawStyles[slot - 1];
            drawLateral[slot] = drawLateral[slot - 1];
            drawDepth[slot] = drawDepth[slot - 1];
            slot--;
        }
        drawEntities[slot] = entity;
        drawStyles[slot] = style;
        drawLateral[slot] = lateral;
        drawDepth[slot] = depth;
    }

    /**
     * Doubles the capacity of every draw list array.
     */
    private void growDrawLists() {
        int newCapacity = drawEntities.length * 2;
        drawEntities = Arrays.copyOf(drawEntities, newCapacity);
        drawStyles = Arrays.copyOf(drawStyles, newCapacity);
        drawLateral = Arrays.copyOf(drawLateral, newCapacity);
        drawDepth = Arrays.copyOf(drawDepth, newCapacity);
    }

    /**
     * Draws one sprite from the draw list, clipped to the frame and hidden
     * behind any wall closer than the sprite.
     *
     * @param index           position in the draw list
     * @param pixels          frame buffer, packed 0xRRGGBB, row-major
     * @param width           frame buffer width, in pixels
     * @param height          frame buffer height, in pixels
     * @param zBuffer         perpendicular wall distance per column
     * @param projectionScale pixels per tile at a perpendicular distance of one tile
     */
    private void drawSprite(int index, int[] pixels, int width, int height,
                            double[] zBuffer, double projectionScale) {
        Entity entity = drawEntities[index];
        Sprite sprite = drawStyles[index].sprite();
        double depth = drawDepth[index];

        double worldWidth = entity.getRadius() * 2.0 * drawStyles[index].sizeScale();
        double worldHeight = worldWidth * sprite.getHeight() / sprite.getWidth();
        int screenWidth = (int) Math.min(worldWidth * projectionScale / depth, MAX_SPRITE_PIXELS);
        int screenHeight = (int) Math.min(worldHeight * projectionScale / depth, MAX_SPRITE_PIXELS);
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }

        int centerX = (int) ((width / 2.0) * (1.0 + drawLateral[index] / depth));
        int left = centerX - screenWidth / 2;
        int floorY = height / 2 + (int) (0.5 * projectionScale / depth);
        // Transparent rows below the visible pixels are pushed under the floor line, so the visible feet rest on it.
        int paddingBelow = (int) ((long) screenHeight * sprite.getTransparentRowsBelow() / sprite.getHeight());
        int top = floorY - screenHeight + paddingBelow;

        int startX = Math.max(0, left);
        int endX = Math.min(width - 1, left + screenWidth - 1);
        int startY = Math.max(0, top);
        int endY = Math.min(height - 1, top + screenHeight - 1);
        if (startX > endX || startY > endY) {
            return;
        }

        int shade = Shading.distanceShade(depth);
        int maxTexX = sprite.getWidth() - 1;
        int maxTexY = sprite.getHeight() - 1;
        double texStepX = (double) sprite.getWidth() / screenWidth;
        double texStepY = (double) sprite.getHeight() / screenHeight;

        for (int column = startX; column <= endX; column++) {
            if (depth >= zBuffer[column]) {
                continue;
            }
            int texX = Math.min((int) ((column - left) * texStepX), maxTexX);
            double texPos = (startY - top) * texStepY;
            int pixelIndex = startY * width + column;

            for (int y = startY; y <= endY; y++) {
                int texY = Math.min((int) texPos, maxTexY);
                texPos += texStepY;
                int argb = sprite.getPixelUnchecked(texX, texY);
                if (Sprite.isVisible(argb)) {
                    pixels[pixelIndex] = Shading.apply(argb, shade);
                }
                pixelIndex += width;
            }
        }
    }
}
