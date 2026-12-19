package org.example.tools;

import org.example.tools.ComputerTools.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

/** Run main manually in IntelliJ. Uses the real RobotDesktop, no API or agent. */
public final class ManualDesktopCheck {
    private static final String TEXT = "Hallo aus Köln!";
    private static final Color MARKER = new Color(32, 164, 105);
    private final JFrame window = new JFrame("Desktop-Test · Esc beendet den Test");
    private final JButton start = new JButton("Test starten");
    private final JButton target = new JButton("Hier soll Java klicken");
    private final JTextField input = new JTextField();
    private final JTextArea lines = new JTextArea(7, 40);
    private final JScrollPane scroll = new JScrollPane(lines);
    private final JTextArea report = new JTextArea(10, 52);
    private final JPanel marker = new JPanel();
    private final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
            .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
    private boolean clicked;
    private int failures;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ManualDesktopCheck().showWindow());
    }

    private void showWindow() {
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.getRootPane().registerKeyboardAction(event -> System.exit(0),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 5));
        panel.add(new JLabel("Nach dem Start Maus und Tastatur etwa 10 Sekunden ruhen lassen."));
        panel.add(start);
        marker.setBackground(MARKER);
        panel.add(marker);
        panel.add(target);
        panel.add(input);
        target.addActionListener(event -> {
            clicked = true;
            target.setText("Klick angekommen!");
        });
        lines.setEditable(false);
        for (int i = 1; i <= 60; i++) lines.append("Scroll-Test · Zeile " + i + "\n");
        lines.setCaretPosition(0);
        report.setEditable(false);
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        content.add(panel, BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
        content.add(new JScrollPane(report), BorderLayout.SOUTH);
        window.setContentPane(content);
        window.pack();
        window.setResizable(false);
        window.setLocation(screen.x + (screen.width - window.getWidth()) / 2,
                screen.y + (screen.height - window.getHeight()) / 2);
        start.addActionListener(event -> {
            start.setEnabled(false);
            new Thread(this::runChecks, "Desktop-Test").start();
        });
        window.setVisible(true);
    }

    private void runChecks() {
        try {
            RobotDesktop desktop = new RobotDesktop();
            log("Test läuft. Fenster im Vordergrund lassen.");
            Thread.sleep(1000);

            Point sample = center(marker);
            BufferedImage screenshot = desktop.execute(new Screenshot());
            Color pixel = new Color(screenshot.getRGB(sample.x, sample.y));
            check("Screenshot: grüner Balken", pixel.getGreen() > pixel.getRed() + 50
                    && pixel.getGreen() > pixel.getBlue() + 20);

            Point button = click(desktop, target);
            Point mouse = MouseInfo.getPointerInfo().getLocation();
            check("Mausposition", mouse.distance(screen.x + button.x, screen.y + button.y) < 5);
            check("Klick auf Schaltfläche", onUi(() -> clicked));

            click(desktop, input);
            boolean focused = onUi(input::isFocusOwner);
            check("Klick ins Textfeld", focused);
            if (focused) {
                requireInputFocus();
                desktop.execute(new Type(TEXT));
                check("Texteingabe über Zwischenablage", onUi(input::getText).equals(TEXT));
                Thread.sleep(650);
                requireInputFocus();
                desktop.execute(new PressKey(Key.BACK_SPACE));
                check("Rücktaste entfernt das !", onUi(input::getText).equals("Hallo aus Köln"));
            } else {
                log("Übersprungen: Texteingabe und Rücktaste (kein Fokus).");
            }

            click(desktop, scroll.getViewport());
            int before = onUi(() -> scroll.getVerticalScrollBar().getValue());
            requireActiveWindow();
            desktop.execute(new Scroll(3));
            int after = onUi(() -> scroll.getVerticalScrollBar().getValue());
            check("Scrollen nach unten", after > before);
            log("Fertig. Fehlgeschlagene Prüfungen: " + failures);
        } catch (Exception e) {
            log("Abbruch: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private Point click(RobotDesktop desktop, Component component) throws Exception {
        Thread.sleep(650);
        requireActiveWindow();
        Point point = center(component);
        desktop.execute(new Click(point.x, point.y));
        return point;
    }

    private Point center(Component component) throws Exception {
        return onUi(() -> {
            Point point = component.getLocationOnScreen();
            point.translate(component.getWidth() / 2 - screen.x, component.getHeight() / 2 - screen.y);
            return point;
        });
    }

    private void requireActiveWindow() throws Exception {
        if (!onUi(window::isActive)) throw new IllegalStateException("Testfenster hat den Fokus verloren");
    }

    private void requireInputFocus() throws Exception {
        requireActiveWindow();
        if (!onUi(input::isFocusOwner)) throw new IllegalStateException("Textfeld hat den Fokus verloren");
    }

    private void check(String name, boolean passed) {
        if (!passed) failures++;
        log((passed ? "OK · " : "FEHLER · ") + name);
    }

    private void log(String message) {
        System.out.println(message);
        SwingUtilities.invokeLater(() -> report.append(message + "\n"));
    }

    // Swing-Komponenten nur im UI-Thread auslesen. Robot läuft separat.
    private <T> T onUi(Callable<T> read) throws Exception {
        FutureTask<T> task = new FutureTask<>(read);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }
}
