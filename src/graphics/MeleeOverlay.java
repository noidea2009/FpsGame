package graphics;

import java.awt.Graphics2D;

/** Screen-space animation of a melee swing. */
public interface MeleeOverlay {

    /**
     * Draws one frame of the swing.
     *
     * @param g        target graphics context
     * @param progress swing progress in [0, 1]
     * @param width    canvas width, in pixels
     * @param height   canvas height, in pixels
     */
    void draw(Graphics2D g, double progress, int width, int height);
}