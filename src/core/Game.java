package core;

import engine.Engine;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.lang.reflect.InvocationTargetException;

/**
 * Entry point for the Tiny Raycaster FPS application.
 *
 * Game owns the application window and rendering surface.
 * Engine owns the game lifecycle.
 */
public class Game {

    private static final int INITIAL_WIDTH = 800;
    private static final int INITIAL_HEIGHT = 600;
    private static final int MIN_CANVAS_WIDTH = 640;
    private static final int MIN_CANVAS_HEIGHT = 480;

    private JFrame frame;
    private Canvas canvas;
    private Engine engine;

    /**
     * Initializes the game window. Must run on the AWT event thread.
     */
    private void initWindow() {

        frame = new JFrame("Tiny Raycaster FPS");

        frame.setDefaultCloseOperation(
                JFrame.EXIT_ON_CLOSE
        );

        canvas = new Canvas();

        canvas.setPreferredSize(
                new Dimension(
                        INITIAL_WIDTH,
                        INITIAL_HEIGHT
                )
        );

        canvas.setBackground(Color.BLACK);

        frame.add(canvas);

        // Sizes the window around the Canvas.
        frame.pack();

        // The layout manager ignores the canvas minimum size, so the minimum
        // is enforced on the frame itself, including the window decorations.
        Insets insets = frame.getInsets();
        frame.setMinimumSize(
                new Dimension(
                        MIN_CANVAS_WIDTH + insets.left + insets.right,
                        MIN_CANVAS_HEIGHT + insets.top + insets.bottom
                )
        );

        frame.setLocationRelativeTo(null);

        frame.setVisible(true);
    }

    /**
     * Creates and starts the game engine. Runs the game loop on the calling
     * thread, keeping the AWT event thread free to deliver input events.
     */
    private void start() {

        engine = new Engine(canvas);

        engine.start();
    }

    /**
     * Application entry point. The window is built on the AWT event thread,
     * then the game loop runs on the main thread.
     *
     * @param args command line arguments (unused)
     */
    public static void main(String[] args) {

        Game game = new Game();

        try {
            SwingUtilities.invokeAndWait(game::initWindow);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Window initialization failed.", e.getCause());
        }

        game.start();
    }
}