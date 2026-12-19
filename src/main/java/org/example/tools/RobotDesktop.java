package org.example.tools;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.concurrent.CancellationException;
import org.example.AgentLoop;
import org.example.tools.ComputerTools.*;

// Only construct inside an isolated desktop session. Never send captures automatically.
public final class RobotDesktop implements AgentLoop.Environment {
    private final Robot robot;
    private final Rectangle bounds;
    private volatile boolean stopped;

    public RobotDesktop() throws AWTException {
        var screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        bounds = screen.getDefaultConfiguration().getBounds();
        robot = new Robot(screen);
        robot.setAutoDelay(40);
    }

    public void stop() { stopped = true; }

    private void checkRunning() {
        if (stopped || Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    @Override
    public synchronized BufferedImage execute(Action action) {
        checkRunning();
        if (action instanceof Finish) throw new IllegalArgumentException("Ergebnis im Agenten prüfen");
        switch (action) {
            case Click c -> {
                if (c.x() >= bounds.width || c.y() >= bounds.height)
                    throw new IllegalArgumentException("Ziel außerhalb des Bildschirms");
                robot.mouseMove(bounds.x + c.x(), bounds.y + c.y());
                checkRunning();
                robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            }
            case Scroll s -> robot.mouseWheel(s.steps());
            case PressKey k -> tap(switch (k.key()) {
                case ENTER -> KeyEvent.VK_ENTER;
                case TAB -> KeyEvent.VK_TAB;
                case ESCAPE -> KeyEvent.VK_ESCAPE;
                case BACK_SPACE -> KeyEvent.VK_BACK_SPACE;
                case UP -> KeyEvent.VK_UP;
                case DOWN -> KeyEvent.VK_DOWN;
                case LEFT -> KeyEvent.VK_LEFT;
                case RIGHT -> KeyEvent.VK_RIGHT;
            });
            case Type t -> paste(t.text());
            case OpenSpotlight ignored -> openSpotlight();
            case Screenshot ignored -> {}
            default -> throw new IllegalArgumentException("Keine Desktopaktion");
        }
        checkRunning();
        robot.delay(350);
        checkRunning();
        return robot.createScreenCapture(bounds);
    }

    private void openSpotlight() {
        robot.keyPress(KeyEvent.VK_META);
        try {
            tap(KeyEvent.VK_SPACE);
        } finally {
            // Command auch bei einem Fehler wieder loslassen.
            robot.keyRelease(KeyEvent.VK_META);
        }
        robot.delay(500);
    }

    private void tap(int key) {
        robot.keyPress(key);
        robot.keyRelease(key);
    }

    private void paste(String text) {
        var clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        var previous = clipboard.getContents(null);
        var selection = new StringSelection(text);
        clipboard.setContents(selection, null);
        try {
            int modifier = System.getProperty("os.name").startsWith("Mac") ? KeyEvent.VK_META : KeyEvent.VK_CONTROL;
            robot.keyPress(modifier);
            try {
                checkRunning();
                tap(KeyEvent.VK_V);
            } finally {
                robot.keyRelease(modifier);
            }
            robot.delay(150);
        } finally {
            if (clipboard.getContents(null) == selection)
                clipboard.setContents(previous == null ? new StringSelection("") : previous, null);
        }
    }
}
