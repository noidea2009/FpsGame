package graphics;

import java.util.Objects;

/**
 * How one entity type is drawn: the sprite image, how large it appears
 * relative to the entity's collision hitbox, how high it floats above the
 * floor, and optionally how it is foreshortened along the entity's heading.
 * A scale below 1.0 draws the sprite smaller than the hitbox, a scale above 1.0
 * larger. The sprite keeps its own aspect ratio, so the scale only sets the
 * drawn width and the height follows.
 *
 * @param sprite           image drawn for the entity type; with foreshortening, the image must show
 *                         the entity side-on with its front pointing right
 * @param sizeScale        drawn sprite width divided by hitbox diameter; must be positive
 * @param heightAboveFloor height of the sprite's bottom edge above the floor, in tiles; must not be negative
 * @param foreshortening   heading-based foreshortening, or null to always face the camera
 */
public record SpriteStyle(Sprite sprite, double sizeScale, double heightAboveFloor,
                          Foreshortening foreshortening) {

    /**
     * Describes how a sprite shrinks as the entity's heading turns toward or
     * away from the viewer. The sprite's width is multiplied by the apparent
     * length factor, which is 1.0 when the entity travels across the line of
     * sight and approaches 0.0 when it travels along it. Below the threshold the
     * end-on sprite replaces the squeezed sprite.
     *
     * @param endOnSprite    sprite drawn as a square when the heading points almost along the line of sight
     * @param endOnThreshold apparent length factor below which the end-on sprite is used; in [0, 1)
     * @param endOnScale     end-on square height divided by the full sprite height; must be positive
     */
    public record Foreshortening(Sprite endOnSprite, double endOnThreshold, double endOnScale) {

        /**
         * Validates the components.
         *
         * @throws NullPointerException     if the end-on sprite is null
         * @throws IllegalArgumentException if the threshold is outside [0, 1) or the scale is not a positive finite number
         */
        public Foreshortening {
            Objects.requireNonNull(endOnSprite, "endOnSprite");
            if (!(endOnThreshold >= 0.0 && endOnThreshold < 1.0)) {
                throw new IllegalArgumentException("End-on threshold must lie in [0, 1).");
            }
            if (!(endOnScale > 0.0) || Double.isInfinite(endOnScale)) {
                throw new IllegalArgumentException("End-on scale must be a positive finite number.");
            }
        }
    }

    /**
     * Validates the components.
     *
     * @throws NullPointerException     if the sprite is null
     * @throws IllegalArgumentException if the size scale is not a positive finite number
     *                                  or the height above the floor is negative or not finite
     */
    public SpriteStyle {
        Objects.requireNonNull(sprite, "sprite");
        if (!(sizeScale > 0.0) || Double.isInfinite(sizeScale)) {
            throw new IllegalArgumentException("Size scale must be a positive finite number.");
        }
        if (!(heightAboveFloor >= 0.0) || Double.isInfinite(heightAboveFloor)) {
            throw new IllegalArgumentException("Height above floor must be a non-negative finite number.");
        }
    }

    /**
     * Constructs a camera-facing style resting on the floor.
     *
     * @param sprite    image drawn for the entity type
     * @param sizeScale drawn sprite width divided by hitbox diameter; must be positive
     * @throws NullPointerException     if the sprite is null
     * @throws IllegalArgumentException if the size scale is not a positive finite number
     */
    public SpriteStyle(Sprite sprite, double sizeScale) {
        this(sprite, sizeScale, 0.0, null);
    }
}
