package org.example;

import org.example.tools.ComputerTools.Action;
import org.example.tools.ComputerTools.Screenshot;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** Zählt erfolglose Aktionen nur solange die Ansicht nahezu gleich bleibt. */
final class ProgressTracker {
    private final Map<Action, Integer> attempts = new HashMap<>();
    private int unchanged;

    boolean shouldSkip(Action action) {
        return attempts.getOrDefault(action, 0) >= 2;
    }

    boolean stalled() { return unchanged >= 6; }

    String observe(Action action, BufferedImage before, BufferedImage after) {
        if (before == null || changed(before, after)) {
            reset();
            return "";
        }
        unchanged++;
        if (action instanceof Screenshot) return "";
        int count = attempts.merge(action, 1, Integer::sum);
        if (count < 2) return "";
        return "No visible change after two attempts. Use another tool or finish BLOCKED.";
    }

    void reset() {
        attempts.clear();
        unchanged = 0;
    }

    // Stichprobe statt vollständigem Pixelvergleich. Kleine Änderungen wie ein Cursor zählen kaum.
    private boolean changed(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return true;
        int differences = 0;
        for (int row = 0; row < 100; row++) {
            for (int col = 0; col < 100; col++) {
                int x = col * a.getWidth() / 100;
                int y = row * a.getHeight() / 100;
                if (a.getRGB(x, y) != b.getRGB(x, y) && ++differences > 15) return true;
            }
        }
        return false;
    }
}
