package org.example.tools;

import java.awt.Robot;
import java.awt.event.KeyEvent;
import java.util.Locale;

public class SpotlightAppSearch {
    public static void main(String[] args) throws Exception {
        String appName = "Safari";
        Robot robot = new Robot();
        robot.setAutoDelay(100);

        System.out.println("Spotlight startet in 3 Sekunden. Suche nach " + appName);
        robot.delay(3000);

        // Spotlight mit Command + Leertaste öffnen.
        robot.keyPress(KeyEvent.VK_META);
        robot.keyPress(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_META);
        robot.delay(1000);

        // Den Namen Buchstabe für Buchstabe eingeben.
        for (char letter : appName.toUpperCase(Locale.ROOT).toCharArray()) {
            int key = KeyEvent.getExtendedKeyCodeForChar(letter);
            robot.keyPress(key);
            robot.keyRelease(key);
        }

        // Kein Enter: Das Suchergebnis bleibt sichtbar.
    }
}
