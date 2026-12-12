package graphics;

import entity.Entity;
import entity.Projectile;

import java.util.Arrays;
import java.util.List;

/**
 * Draws entity sprites as billboards into the frame buffer after the wall
 * pass. Each registered entity is projected through the inverse camera matrix,
 * sorted far to near (painter's algorithm) so nearer sprites overdraw farther
 * ones, and drawn column by column, skipping columns where a wall is closer than
 * the sprite. Sort buffers are parallel primitive arrays reused across frames,
 * so a frame allocates nothing per entity. Sprites rest on the floor, raised by
 * the style's height above the floor: with no raise, the bottom edge sits where a
 * one-tile-tall wall at the same depth would meet the floor.
 *
 * A style with foreshortening is drawn along the entity's heading instead of
 * always facing the camera. The sprite width is multiplied by the apparent length
 * factor (the sine of the angle between heading and line of sight), mirrored when
 * the heading points toward the left of the screen, and replaced by the end-on
 * sprite when the heading points almost along the line of sight.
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

    /** Draw list, ordered far to near; the arrays below are parallel to it. */
    private Entity[] drawEntities = new Entity[INITIAL_CAPACITY];
    private SpriteStyle[] drawStyles = new SpriteStyle[INITIAL_CAPACITY];

    /** Signed distance along the camera plane, in tiles; positive is right of the view center. */
    private double[] drawLateral = new double[INITIAL_CAPACITY];

    /** Perpendicular distance to the camera plane, in tiles. */
    private double[] drawDepth = new double[INITIAL_CAPACITY];

    /**
     * Signed apparent length factor in [-1, 1]. The magnitude is the fraction of
     * the sprite's width that stays visible; a negative sign marks a sprite to mirror.
     * Camera-facing sprites hold 1.0.
     */
    private double[] drawFacing = new double[INITIAL_CAPACITY];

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
            insertByDepth(entity, style, lateral, depth, facingFactor(entity, style, offsetX, offsetY));
        }
    }

    /**
     * Computes the signed apparent length factor of an entity. The value is the
     * component of the heading perpendicular to the line of sight, which equals
     * the sine of the angle between the two: 1.0 or -1.0 when the entity travels
     * across the view, 0.0 when it travels straight toward or away from the viewer.
     * A positive value means travel toward the right of the screen. Entities
     * without foreshortening, or without a heading, face the camera and report 1.0.
     *
     * @param entity  entity being projected
     * @param style   style the entity is drawn with
     * @param offsetX world x offset from the camera to the entity, in tiles
     * @param offsetY world y offset from the camera to the entity, in tiles
     * @return signed apparent length factor in [-1, 1]
     */
    private static double facingFactor(Entity entity, SpriteStyle style, double offsetX, double offsetY) {
        if (style.foreshortening() == null || !(entity instanceof Projectile projectile)) {
            return 1.0;
        }
        double headingX = Math.cos(projectile.getAngle());
        double headingY = Math.sin(projectile.getAngle());
        double sightLength = Math.sqrt(offsetX * offsetX + offsetY * offsetY);
        return (headingY * offsetX - headingX * offsetY) / sightLength;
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
     * @param facing  signed apparent length factor in [-1, 1]
     */
    private void insertByDepth(Entity entity, SpriteStyle style, double lateral, double depth, double facing) {
        if (drawCount == drawEntities.length) {
            growDrawLists();
        }
        int slot = drawCount++;
        while (slot > 0 && drawDepth[slot - 1] < depth) {
            drawEntities[slot] = drawEntities[slot - 1];
            drawStyles[slot] = drawStyles[slot - 1];
            drawLateral[slot] = drawLateral[slot - 1];
            drawDepth[slot] = drawDepth[slot - 1];
            drawFacing[slot] = drawFacing[slot - 1];
            slot--;
        }
        drawEntities[slot] = entity;
        drawStyles[slot] = style;
        drawLateral[slot] = lateral;
        drawDepth[slot] = depth;
        drawFacing[slot] = facing;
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
        drawFacing = Arrays.copyOf(drawFacing, newCapacity);
    }

    /**
     * Converts a world-space size into a projected pixel size, capped to keep
     * integer math in range.
     *
     * @param worldSize       size, in tiles
     * @param projectionScale pixels per tile at a perpendicular distance of one tile
     * @param depth           perpendicular distance to the camera plane, in tiles
     * @return projected size in pixels
     */
    private static int toPixels(double worldSize, double projectionScale, double depth) {
        return (int) Math.min(worldSize * projectionScale / depth, MAX_SPRITE_PIXELS);
    }

    /**
     * Works out the on-screen box of one sprite from the draw list and draws it.
     * The width follows the apparent length factor. When the factor falls below the
     * style's end-on threshold, a square end-on sprite is drawn instead, vertically
     * centered where the full sprite would be. The sprite is mirrored when the
     * entity travels toward the left of the screen.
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
        SpriteStyle style = drawStyles[index];
        double depth = drawDepth[index];
        double facing = drawFacing[index];

        SpriteStyle.Foreshortening foreshortening = style.foreshortening();
        boolean endOn = foreshortening != null && Math.abs(facing) < foreshortening.endOnThreshold();

        double worldWidth = entity.getRadius() * 2.0 * style.sizeScale();
        double worldHeight = worldWidth * style.sprite().getHeight() / style.sprite().getWidth();
        int fullHeight = toPixels(worldHeight, projectionScale, depth);
        int screenHeight = endOn
                ? toPixels(worldHeight * foreshortening.endOnScale(), projectionScale, depth)
                : fullHeight;
        int screenWidth = endOn
                ? screenHeight
                : toPixels(worldWidth * Math.abs(facing), projectionScale, depth);
        if (screenWidth <= 0 || screenHeight <= 0) {
            return;
        }

        int centerX = (int) ((width / 2.0) * (1.0 + drawLateral[index] / depth));
        int left = centerX - screenWidth / 2;
        int floorY = height / 2 + (int) (0.5 * projectionScale / depth);
//        if (centerX >= 0 && centerX < width
//                && floorY >= 0 && floorY < height) {
//            pixels[floorY * width + centerX] = 0x00FF00;
//        }
        int lift = (int) (style.heightAboveFloor() * projectionScale / depth);
        // The full-size sprite rests on floorY - lift; a smaller end-on square stays centered on the same point.
        int top = floorY - lift - (fullHeight + screenHeight) / 2;
//        System.out.printf(
//                "%s scale=%.2f depth=%.2f x=%.2f y=%.2f floorY=%d top=%d bottom=%d%n",
//                entity.getClass().getSimpleName(),
//                style.sizeScale(),
//                depth,
//                entity.getX(),
//                entity.getY(),
//                floorY,
//                top,
//                top + screenHeight
//        );

        Sprite sprite = endOn ? foreshortening.endOnSprite() : style.sprite();
        boolean mirror = !endOn && facing < 0.0;
        blit(pixels, width, height, zBuffer, sprite, mirror, depth, left, top, screenWidth, screenHeight);
    }

    /**
     * Copies a sprite into the frame buffer, scaled to a screen box, clipped to
     * the frame, and hidden behind any wall closer than the sprite.
     *
     * @param pixels       frame buffer, packed 0xRRGGBB, row-major
     * @param width        frame buffer width, in pixels
     * @param height       frame buffer height, in pixels
     * @param zBuffer      perpendicular wall distance per column
     * @param sprite       image to draw
     * @param mirror       true to flip the image horizontally
     * @param depth        perpendicular distance to the camera plane, in tiles
     * @param left         screen x of the box's left edge; may lie outside the frame
     * @param top          screen y of the box's top edge; may lie outside the frame
     * @param screenWidth  box width, in pixels; must be positive
     * @param screenHeight box height, in pixels; must be positive
     */
    private static void blit(int[] pixels, int width, int height, double[] zBuffer,
                             Sprite sprite, boolean mirror, double depth,
                             int left, int top, int screenWidth, int screenHeight) {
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
            if (mirror) {
                texX = maxTexX - texX;
            }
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
