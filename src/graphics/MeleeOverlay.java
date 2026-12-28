package graphics;

import java.awt.Color;
import java.awt.Graphics2D;

/** Draws a melee swing as a bar sweeping diagonally across the screen. */
public final class MeleeOverlay {

    /** Prevents instantiation. */
    private MeleeOverlay() {
    }

    /**
     * Draws the bar, moving from the upper right to the lower left.
     *
     * @param g        target graphics context; its transform is left unchanged
     * @param progress swing progress in [0, 1]
     * @param color    weapon color
     * @param width    canvas width, in pixels
     * @param height   canvas height, in pixels
     */
    public static void draw(Graphics2D g, double progress, Color color, int width, int height) {
        Graphics2D copy = (Graphics2D) g.create();
        try {
            int length = width / 2;
            int thickness = Math.max(4, height / 14);
            copy.translate(width * (0.8 - 0.6 * progress), height * (0.25 + 0.5 * progress));
            copy.rotate(-Math.PI / 4);
            copy.setColor(color);
            copy.fillRect(-length / 2, -thickness / 2, length, thickness);
        } finally {
            copy.dispose();
        }
    }
}
