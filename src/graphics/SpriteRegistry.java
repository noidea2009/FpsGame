package graphics;

import entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Maps entity classes to the {@link SpriteStyle} used to draw them. Keeping the
 * mapping on the rendering side leaves the entity package free of graphics
 * dependencies. Adding a new enemy type with its own look takes one
 * {@link #register} call and no change to the renderer.
 *
 * Lookup walks up the class hierarchy, so a subclass without its own
 * registration is drawn with the nearest registered superclass style (a
 * {@code FastSlime extends Enemy} shows the Enemy sprite until it is registered
 * itself). Entity classes with no registration anywhere in their hierarchy are
 * not drawn, which suits invisible triggers. Resolved lookups are cached per
 * class, so the per-frame cost is one hash lookup per entity.
 */
public final class SpriteRegistry {

    /** Explicit registrations, keyed by the exact class they were registered for. */
    private final Map<Class<? extends Entity>, SpriteStyle> registered = new HashMap<>();

    /** Lookup results keyed by the queried class; a null value records a class with no style. */
    private final Map<Class<? extends Entity>, SpriteStyle> resolved = new HashMap<>();

    /**
     * Registers the sprite drawn for an entity class and all of its subclasses
     * that have no registration of their own. Registering the same class again
     * replaces the earlier style.
     *
     * @param type      entity class the sprite applies to
     * @param sprite    image drawn for the class
     * @param sizeScale drawn sprite width divided by hitbox diameter; must be positive
     * @throws NullPointerException     if the type or sprite is null
     * @throws IllegalArgumentException if the size scale is not positive
     */
    public void register(Class<? extends Entity> type, Sprite sprite, double sizeScale) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        registered.put(type, new SpriteStyle(sprite, sizeScale));
        resolved.clear();
    }

    /**
     * Finds the style for an entity class, falling back to the nearest
     * registered superclass.
     *
     * @param type concrete class of the entity being drawn
     * @return the style to draw with, or null if neither the class nor any
     *         superclass is registered
     */
    public SpriteStyle find(Class<? extends Entity> type) {
        SpriteStyle style = resolved.get(type);
        if (style == null && !resolved.containsKey(type)) {
            style = resolveThroughHierarchy(type);
            resolved.put(type, style);
        }
        return style;
    }

    /**
     * Walks from a class up through its superclasses until a registration is found.
     *
     * @param type class to start from
     * @return the first registered style found, or null if none exists below {@link Entity}
     */
    private SpriteStyle resolveThroughHierarchy(Class<?> type) {
        for (Class<?> current = type;
             current != null && Entity.class.isAssignableFrom(current);
             current = current.getSuperclass()) {
            SpriteStyle style = registered.get(current);
            if (style != null) {
                return style;
            }
        }
        return null;
    }
}
