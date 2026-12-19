package org.example;

import org.example.config.DeepSeekConfig;
import org.example.tools.RobotDesktop;
import org.example.tools.browser.PlaywrightBrowser;

import java.awt.AWTException;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Wiederverwendbarer Einstiegspunkt. Eine Instanz bearbeitet jeweils einen Auftrag. */
public final class AgentService implements AgentRunner {
    private static final int MAX_STEPS = 50;
    private final Consumer<String> log;
    private CountDownLatch stopSignal;
    private volatile AgentLoop loop;
    private volatile RobotDesktop desktop;

    public AgentService() {
        this(message -> {});
    }

    public AgentService(Consumer<String> log) {
        this.log = Objects.requireNonNull(log);
    }

    public AgentLoop.Result run(String task) {
        return run(task, AgentMode.AUTO);
    }

    public AgentLoop.Result run(String task, AgentMode mode) {
        begin();
        return execute(task, mode);
    }

    /** Für Swing und JavaFX. Lognachrichten kommen vom Hintergrundthread. */
    public CompletableFuture<AgentLoop.Result> runAsync(String task, AgentMode mode) {
        begin();
        // Abbruch über stop(): Das interne Aufräumen muss auch bei einem verworfenen Future laufen.
        return CompletableFuture.supplyAsync(() -> execute(task, mode)).copy();
    }

    private synchronized void begin() {
        if (stopSignal != null) throw new IllegalStateException("Agent is already running.");
        stopSignal = new CountDownLatch(1);
    }

    public synchronized void stop() {
        if (stopSignal == null) return;
        stopSignal.countDown();
        if (loop != null) loop.stop();
        if (desktop != null) desktop.stop();
    }

    private synchronized void reset() {
        loop = null;
        desktop = null;
        stopSignal = null;
    }

    private AgentLoop.Result execute(String task, AgentMode mode) {
        try {
            if (task == null || task.isBlank()) {
                return new AgentLoop.Result(AgentLoop.Status.ERROR, "Please provide a task.");
            }
            AgentMode selected = mode.resolve(task);
            log.accept(selected == AgentMode.BROWSER ? "Browser mode · Playwright" : "Desktop mode · macOS");
            if (stopSignal.getCount() == 0) return stopped();

            try (DeepSeekClient client = DeepSeekConfig.load()) {
                if (selected == AgentMode.BROWSER) return runBrowser(task, client);
                return runDesktop(task, client);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return stopped();
        } catch (IOException | AWTException | RuntimeException e) {
            return new AgentLoop.Result(AgentLoop.Status.ERROR, "Agent error: " + e.getClass().getSimpleName());
        } finally {
            reset();
        }
    }

    private AgentLoop.Result runBrowser(String task, DeepSeekClient client) {
        try (PlaywrightBrowser browser = new PlaywrightBrowser(false)) {
            loop = new AgentLoop(client.browserUse(), browser, log, MAX_STEPS);
            if (stopSignal.getCount() == 0) return stopped();
            browser.open();
            return loop.run(task);
        }
    }

    private AgentLoop.Result runDesktop(String task, DeepSeekClient client)
            throws AWTException, InterruptedException {
        log.accept("Use an isolated session. DeepSeek receives screenshots of your main display.");
        log.accept("Starting in 5 seconds.");
        // Ein Stopp beendet auch die Wartezeit vor der ersten Aufnahme.
        if (stopSignal.await(5, TimeUnit.SECONDS)) return stopped();
        desktop = new RobotDesktop();
        loop = new AgentLoop(client.computerUse(), desktop, log, MAX_STEPS);
        if (stopSignal.getCount() == 0) return stopped();
        return loop.run(task);
    }

    private AgentLoop.Result stopped() {
        return new AgentLoop.Result(AgentLoop.Status.STOPPED, "Agent stopped.");
    }
}
