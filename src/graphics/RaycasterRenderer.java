package graphics;

import entity.Entity;
import map.WorldMap;
import player.Player;
import util.GridRaycaster;
import util.RaycastHit;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the first-person wall projection for a WorldMap using camera-plane
 * rays traced by {@link GridRaycaster}, then draws entity sprites over it with
 * {@link SpriteRenderer}. Frames are rendered into an off-screen
 * buffer at a fixed height (the render height) and a width that follows the
 * target's aspect ratio, then scaled to the target. Per-pixel cost therefore
 * stays constant however large the window is, and walls keep correct
 * proportions at any window shape. All world distances are in tiles.
 */
public class RaycasterRenderer {

    /** Shade multiplier applied to horizontal-grid-line hits, to distinguish them from vertical hits. */
    private static final double HORIZONTAL_FACE_SHADE = 0.75;

    /** Smallest wall distance used for projection, preventing division by zero. */
    private static final double MIN_WALL_DISTANCE = 0.0001;

    /** Upper bound on a projected wall strip height, keeping integer math in range. */
    private static final double MAX_WALL_HEIGHT_PIXELS = 100_000.0;

    /** Aspect ratio of the buffer before the first frame supplies a target size. */
    private static final double DEFAULT_ASPECT_RATIO = 4.0 / 3.0;

    private final int renderHeight;
    private final double halfFovTangent;
    private int renderWidth;

    /** Textures indexed by wall type; wall type N uses element (N - 1), wrapping if fewer textures exist. */
    private Texture[] textures = {Texture.solid(0xFF00FF)};

    /** Sprite styles per entity class, consulted by the sprite pass. */
    private final SpriteRegistry spriteRegistry = new SpriteRegistry();

    private final SpriteRenderer spriteRenderer = new SpriteRenderer(spriteRegistry);

    /** Off-screen frame whose pixels are written directly each frame. */
    private BufferedImage frameImage;

    /** Backing pixel array of {@link #frameImage}, packed 0xRRGGBB. */
    private int[] framePixels;

    /** Perpendicular wall distance per rendered column, used for sprite occlusion. */
    private double[] zBuffer;

    /**
     * Constructs a renderer.
     *
     * @param renderHeight internal render height in pixels; values below 1 are raised to 1
     * @param fov          horizontal field of view, in radians; must lie strictly between 0 and PI
     * @throws IllegalArgumentException if fov is outside (0, PI)
     */
    public RaycasterRenderer(int renderHeight, double fov) {
        if (fov <= 0.0 || fov >= Math.PI) {
            throw new IllegalArgumentException("Field of view must lie strictly between 0 and PI radians.");
        }
        this.renderHeight = Math.max(1, renderHeight);
        this.halfFovTangent = Math.tan(fov / 2.0);
        this.renderWidth = Math.max(1, (int) Math.round(this.renderHeight * DEFAULT_ASPECT_RATIO));
        allocateBuffers();
    }

    /**
     * Assigns the wall textures. Wall type N selects element (N - 1),
     * wrapping when fewer textures than wall types exist.
     *
     * @param textures non-empty array of wall textures
     * @throws IllegalArgumentException if the array is null or empty
     */
    public void setTextures(Texture[] textures) {
        if (textures == null || textures.length == 0) {
            throw new IllegalArgumentException("At least one texture is required.");
        }
        this.textures = textures.clone();
    }

    /**
     * Returns the registry that decides which sprite each entity class is
     * drawn with. Register a class here to make its entities visible.
     *
     * @return the sprite registry owned by this renderer
     */
    public SpriteRegistry getSpriteRegistry() {
        return spriteRegistry;
    }

    /**
     * Creates the off-screen frame image, caches its backing pixel array,
     * and sizes the depth buffer to the current render width.
     */
    private void allocateBuffers() {
        frameImage = new BufferedImage(renderWidth, renderHeight, BufferedImage.TYPE_INT_RGB);
        framePixels = ((DataBufferInt) frameImage.getRaster().getDataBuffer()).getData();
        zBuffer = new double[renderWidth];
    }

    /**
     * Resizes the internal buffers when the target's aspect ratio calls for a
     * different render width. Does nothing when the width is unchanged.
     *
     * @param targetWidth  width of the drawing target, in pixels
     * @param targetHeight height of the drawing target, in pixels
     */
    private void fitBufferToAspect(int targetWidth, int targetHeight) {
        int desiredWidth = Math.max(1,
                (int) Math.round(renderHeight * (double) targetWidth / targetHeight));
        if (desiredWidth != renderWidth) {
            renderWidth = desiredWidth;
            allocateBuffers();
        }
    }

    /**
     * Renders one first-person frame. One camera-plane ray is cast per
     * rendered column and the matching texture column is sampled down the
     * projected wall strip. Entity sprites are then drawn over the walls,
     * hidden where a wall is closer. The finished frame is drawn scaled to the
     * target size with nearest-neighbor sampling.
     *
     * @param g            target graphics context to draw into
     * @param player       the player supplying ray origin and facing direction
     * @param map          the world map raycast against
     * @param entities     entities to draw as sprites; those without a registered style are skipped
     * @param targetWidth  width of the drawing target, in pixels
     * @param targetHeight height of the drawing target, in pixels
     */
    public void render(Graphics2D g, Player player, WorldMap map, List<Entity> entities,
                       int targetWidth, int targetHeight) {
        if (targetWidth <= 0 || targetHeight <= 0) {
            return;
        }
        fitBufferToAspect(targetWidth, targetHeight);
        Arrays.fill(framePixels, 0);

        double dirX = Math.cos(player.getDirectionAngle());
        double dirY = Math.sin(player.getDirectionAngle());
        // The camera plane is perpendicular to the facing direction, pointing to the player's right.
        double planeX = -dirY * halfFovTangent;
        double planeY = dirX * halfFovTangent;
        double projectionScale = (renderWidth / 2.0) / halfFovTangent;

        for (int column = 0; column < renderWidth; column++) {
            double cameraX = (2.0 * (column + 0.5) / renderWidth) - 1.0;
            double rayDirX = dirX + planeX * cameraX;
            double rayDirY = dirY + planeY * cameraX;

            RaycastHit hit = GridRaycaster.cast(map, player.getX(), player.getY(), rayDirX, rayDirY);
            zBuffer[column] = hit.getDistance();
            drawWallColumn(column, hit, rayDirX, rayDirY, projectionScale);
        }

        spriteRenderer.render(framePixels, renderWidth, renderHeight, zBuffer,
                new SpriteRenderer.View(player.getX(), player.getY(), dirX, dirY,
                        planeX, planeY, projectionScale),
                entities);

        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(frameImage, 0, 0, targetWidth, targetHeight, null);
    }

    /**
     * Draws one textured, shaded wall strip into the frame buffer.
     *
     * @param column          rendered column index
     * @param hit             wall intersection found for this column
     * @param rayDirX         x component of the column's ray direction
     * @param rayDirY         y component of the column's ray direction
     * @param projectionScale pixels per tile at a perpendicular distance of one tile
     */
    private void drawWallColumn(int column, RaycastHit hit, double rayDirX, double rayDirY,
                                double projectionScale) {
        int lineHeight = computeWallLineHeight(hit.getDistance(), projectionScale);
        if (lineHeight <= 0) {
            return;
        }

        Texture texture = selectTexture(hit.getWallType());
        int unclippedTop = (renderHeight - lineHeight) / 2;
        int drawStart = Math.max(0, unclippedTop);
        int drawEnd = Math.min(renderHeight - 1, unclippedTop + lineHeight - 1);

        int texX = computeTextureColumn(hit, rayDirX, rayDirY, texture.getWidth());
        int shade = computeShade(hit.getDistance(), hit.isVertical());

        double texStep = (double) texture.getHeight() / lineHeight;
        double texPos = (drawStart - unclippedTop) * texStep;
        int maxTexY = texture.getHeight() - 1;
        int pixelIndex = drawStart * renderWidth + column;

        for (int y = drawStart; y <= drawEnd; y++) {
            int texY = Math.min((int) texPos, maxTexY);
            texPos += texStep;
            framePixels[pixelIndex] = Shading.apply(texture.getPixelUnchecked(texX, texY), shade);
            pixelIndex += renderWidth;
        }
    }

    /**
     * Chooses the texture for a wall type.
     *
     * @param wallType tile value returned by WorldMap.getTileOrWall()
     * @return texture assigned to the wall type, wrapping if the type exceeds the texture count
     */
    private Texture selectTexture(int wallType) {
        return textures[Math.floorMod(wallType - 1, textures.length)];
    }

    /**
     * Converts a ray hit into a texture column. The position along the
     * struck wall face, as a fraction of one tile, maps onto the full
     * texture width, so each tile displays the whole texture once. The column
     * is mirrored on faces whose left-to-right screen direction runs against
     * the texture's left-to-right direction: vertical hits by rays travelling
     * toward negative x, and horizontal hits by rays travelling toward positive y.
     *
     * @param hit          ray hit result
     * @param rayDirX      x component of the ray direction
     * @param rayDirY      y component of the ray direction
     * @param textureWidth width of the texture being sampled, in pixels
     * @return texture column in the range [0, textureWidth - 1]
     */
    private int computeTextureColumn(RaycastHit hit, double rayDirX, double rayDirY, int textureWidth) {
        double wallCoordinate = hit.isVertical() ? hit.getHitY() : hit.getHitX();
        double fraction = wallCoordinate - Math.floor(wallCoordinate);
        int texX = (int) (fraction * textureWidth);

        boolean mirror = hit.isVertical() ? rayDirX < 0 : rayDirY > 0;
        if (mirror) {
            texX = textureWidth - texX - 1;
        }
        return Math.max(0, Math.min(textureWidth - 1, texX));
    }

    /**
     * Computes the fixed-point brightness multiplier for a wall column
     * from distance and grid-line orientation.
     *
     * @param distance   perpendicular distance to the wall, in tiles
     * @param isVertical true if the hit occurred on a vertical grid line
     * @return multiplier where {@link Shading#SHADE_ONE} means full brightness
     */
    private int computeShade(double distance, boolean isVertical) {
        double faceShade = isVertical ? 1.0 : HORIZONTAL_FACE_SHADE;
        return (int) (Shading.distanceShade(distance) * faceShade);
    }

    /**
     * Converts a perpendicular wall distance into a projected screen-space
     * wall height. A one-tile-tall wall at a perpendicular distance of one
     * tile spans {@code projectionScale} pixels, derived from the render width
     * and field of view, so proportions stay correct at any aspect ratio.
     *
     * @param perpendicularDistance perpendicular distance to the wall, in tiles
     * @param projectionScale       pixels per tile at a perpendicular distance of one tile
     * @return projected wall height in pixels
     */
    private int computeWallLineHeight(double perpendicularDistance, double projectionScale) {
        double distance = Math.max(perpendicularDistance, MIN_WALL_DISTANCE);
        return (int) Math.min(projectionScale / distance, MAX_WALL_HEIGHT_PIXELS);
    }

    /**
     * Returns the current internal render width.
     *
     * @return render width in pixels
     */
    public int getRenderWidth() {
        return renderWidth;
    }

    /**
     * Returns the fixed internal render height.
     *
     * @return render height in pixels
     */
    public int getRenderHeight() {
        return renderHeight;
    }

    /**
     * Returns the per-column perpendicular wall distances from the latest frame.
     * The array is the renderer's own storage and must be treated as read-only;
     * it is replaced whenever the render width changes.
     *
     * @return wall distances in tiles, one entry per rendered column
     */
    public double[] getZBuffer() {
        return zBuffer;
    }
}
