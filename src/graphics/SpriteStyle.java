package graphics;

import java.util.Objects;

/**
 * How one entity type is drawn: the sprite image and how large it appears
 * relative to the entity's collision hitbox. A scale below 1.0 draws the sprite
 * smaller than the hitbox, a scale above 1.0 larger. The sprite keeps its own
 * aspect ratio, so the scale only sets the drawn width and the height follows.
 *
 * @param sprite    image drawn for the entity type
 * @param sizeScale drawn sprite width divided by hitbox diameter; must be positive
 */
public record SpriteStyle(Sprite sprite, double sizeScale) {

    /**
     * Validates the components.
     *
     * @throws NullPointerException     if the sprite is null
     * @throws IllegalArgumentException if the size scale is not a positive finite number
     */
    public SpriteStyle {
        Objects.requireNonNull(sprite, "sprite");
        if (!(sizeScale > 0.0) || Double.isInfinite(sizeScale)) {
            throw new IllegalArgumentException("Size scale must be a positive finite number.");
        }
    }
}
