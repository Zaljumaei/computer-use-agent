package org.example;

import org.example.config.DeepSeekConfig;
import org.example.tools.RobotDesktop;
import org.example.tools.browser.PlaywrightBrowser;
import java.util.Arrays;
import java.awt.AWTException;
import java.io.IOException;

public class Main {
    public static void main(String[] args) {
        boolean forceBrowser = args.length > 0 && args[0].equals("--browser");
        boolean forceDesktop = args.length > 0 && args[0].equals("--desktop");
        if (forceBrowser || forceDesktop) {
            args = Arrays.copyOfRange(args, 1, args.length);
        }
        String task = String.join(" ", args).strip();
        if (task.isEmpty() && !forceBrowser && !forceDesktop) {
            task = "Finde heraus, wie das Wetter morgen in Düsseldorf wird, und schreib eine Zeile dazu in notizen.txt.";
        }
        if (task.isEmpty()) {
            System.out.println("Please provide a task as a program argument.");
            return;
        }
        if (forceBrowser || (!forceDesktop && isBrowserTask(task))) {
            System.out.println("Browser mode · Playwright");
            runBrowser(task);
            return;
        }
        System.out.println("Desktop mode · macOS");
        try (var client = DeepSeekConfig.load()) {
            ComputerUseClient model = client.computerUse();
            RobotDesktop desktop = new RobotDesktop();
            AgentLoop loop = new AgentLoop(model, desktop);
            registerEmergencyStop(loop, desktop);

            System.out.println("Use an isolated session. DeepSeek receives screenshots of your main display.");
            System.out.println("Starting in 5 seconds. Stop via the IDE or Ctrl+C.");
            Thread.sleep(5000);

            AgentLoop.Result result = loop.run(task);
            reportFailure(result);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | AWTException | RuntimeException e) {
            System.err.println("Startup failed. Check configuration and desktop permissions.");
            System.exit(1);
        }
    }

    // Die Auswahl erfolgt vor der ersten Aufnahme. Explizite Optionen haben Vorrang.
    static boolean isBrowserTask(String task) {
        String text = task.toLowerCase(java.util.Locale.ROOT);
        if (text.contains("https://") || text.contains("http://")) return true;
        return text.matches("(?s).*\\b(browser|webseite|website|webseite[n]|websites|web|internet|"
                + "google|googeln|google[n]|wikipedia|youtube|edge|chrome|online|url)\\b.*")
                || text.matches("(?s).*\\b[a-z0-9-]+[.](de|com|org|net|io|dev|eu)\\b.*");
    }

    private static void runBrowser(String task) {
        if (task.isBlank()) {
            System.err.println("Provide a task after --browser.");
            return;
        }
        AgentLoop.Result result;
        try (var client = DeepSeekConfig.load();
             var browser = new PlaywrightBrowser(false)) {
            browser.open();
            AgentLoop loop = new AgentLoop(client.browserUse(), browser);
            result = loop.run(task);
        } catch (IOException | RuntimeException e) {
            System.err.println("Browser or model error: " + e.getClass().getSimpleName());
            System.exit(1);
            return;
        }
        reportFailure(result);
    }

    private static void reportFailure(AgentLoop.Result result) {
        if (result.status() == AgentLoop.Status.VERIFIED) return;
        System.err.println(result.status() + " · " + result.message().replaceAll("\\p{Cntrl}", " "));
        System.exit(1);
    }

    // Beim Beenden des Programms auch laufende Desktopaktionen stoppen.
    private static void registerEmergencyStop(AgentLoop loop, RobotDesktop desktop) {
        Thread stopThread = new Thread(() -> {
            loop.stop();
            desktop.stop();
        });
        Runtime.getRuntime().addShutdownHook(stopThread);
    }
}
