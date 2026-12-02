package input;

import java.awt.AWTException;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.HeadlessException;
import java.awt.IllegalComponentStateException;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;

/**
 * Captures the mouse for FPS-style look: hides the cursor and warps it back to
 * the center of a component after every frame, so relative movement never
 * runs out of screen space. Capture is unavailable (and every method is a
 * safe no-op) when the platform denies a {@link Robot}.
 */
public class MouseCapture {

    private final Component component;
    private final InputHandler input;
    private final Robot robot;
    private final Cursor invisibleCursor;
    private boolean captured;

    /**
     * Creates a mouse capture helper. Failure to create the platform
     * resources is reported on standard error and leaves capture unavailable.
     *
     * @param component component whose center the cursor is held at
     * @param input     input handler informed about mouse look state and recentering
     */
    public MouseCapture(Component component, InputHandler input) {
        this.component = component;
        this.input = input;

        Robot createdRobot = null;
        Cursor createdCursor = null;
        try {
            createdRobot = new Robot();
            createdCursor = Toolkit.getDefaultToolkit().createCustomCursor(
                    new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
                    new Point(0, 0),
                    "invisibleCursor");
        } catch (AWTException | HeadlessException | SecurityException e) {
            createdRobot = null;
            createdCursor = null;
            System.err.println("FPS mouse capture unavailable: " + e.getMessage());
        }
        this.robot = createdRobot;
        this.invisibleCursor = createdCursor;
    }

    /**
     * Reports whether the platform supports capturing the mouse.
     *
     * @return true if capture can be used
     */
    public boolean isAvailable() {
        return robot != null && invisibleCursor != null;
    }

    /**
     * Reports whether the mouse is currently captured.
     *
     * @return true while the cursor is hidden and mouse look is active
     */
    public boolean isCaptured() {
        return captured;
    }

    /**
     * Hides the cursor, enables mouse look, and centers the cursor.
     * Does nothing if capture is unavailable or already active.
     */
    public void capture() {
        if (!isAvailable() || captured) {
            return;
        }
        component.setCursor(invisibleCursor);
        captured = true;
        input.setMouseLookEnabled(true);
        recenter();
    }

    /**
     * Restores the normal cursor and disables mouse look, discarding any
     * movement accumulated so far.
     */
    public void release() {
        captured = false;
        component.setCursor(Cursor.getDefaultCursor());
        input.setMouseLookEnabled(false);
    }

    /**
     * Moves the OS cursor back to the center of the component. The warp is
     * skipped when the cursor already sits at the center: no movement event
     * would follow, and the input handler would otherwise discard the next
     * real movement instead. When a warp does occur, the event it generates
     * is flagged so it does not rotate the camera.
     */
    public void recenter() {
        if (!captured || !component.isShowing()) {
            return;
        }

        try {
            Point location = component.getLocationOnScreen();
            int centerX = location.x + component.getWidth() / 2;
            int centerY = location.y + component.getHeight() / 2;

            PointerInfo pointer = MouseInfo.getPointerInfo();
            if (pointer != null) {
                Point current = pointer.getLocation();
                if (current.x == centerX && current.y == centerY) {
                    return;
                }
            }

            input.ignoreNextMouseMovement();
            robot.mouseMove(centerX, centerY);
        } catch (IllegalComponentStateException e) {
            // Component is not currently attached to a visible window.
        }
    }
}