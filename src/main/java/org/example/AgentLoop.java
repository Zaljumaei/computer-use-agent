package org.example;

import org.example.tools.ComputerTools.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import org.example.memory.AgentMemory;
import org.example.tools.files.FileTools;
import org.example.tools.files.FileTools.FileAction;
import java.nio.file.Path;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;


public final class AgentLoop {
    public record Decision(Action action, AgentMemory.Update memory) {}

    public interface Planner {
        Action decide(String prompt, BufferedImage image) throws IOException;

        default Decision plan(String prompt, BufferedImage image) throws IOException {
            return new Decision(decide(prompt, image), AgentMemory.EMPTY);
        }
    }

    public interface Environment {
        BufferedImage execute(Action action);

        // Der Browser liefert zusätzlich zum Bild die Namen und IDs der Elemente.
        default String observation() { return ""; }
    }

    public enum Status { VERIFIED, BLOCKED, LIMIT, STOPPED, ERROR }
    public record Result(Status status, String message) {}

    private final Planner model;
    private final Environment environment;
    private final Consumer<String> log;
    private final int limit;
    private final FileTools files;
    private volatile boolean stopped;

    public AgentLoop(Planner planner, Environment environment) {
        this(planner, environment, System.out::println, 50);
    }

    public AgentLoop(Planner planner, Environment environment,
                     Consumer<String> log, int limit) {
        this(planner, environment, log, limit, new FileTools(Path.of("output")));
    }

    public AgentLoop(Planner planner, Environment environment, Consumer<String> log,
                     int limit, FileTools files) {
        this.files = files;
        if (limit < 1) throw new IllegalArgumentException("Step limit must be positive");
        this.model = planner;
        this.environment = environment;
        this.log = log;
        this.limit = limit;
    }

    public void stop() { stopped = true; }

    private void checkRunning() {
        if (stopped || Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    private BufferedImage executeAndCapture(Action action) {
        checkRunning();
        return environment.execute(action);
    }

    public Result run(String task) {
        if (task.isBlank()) throw new IllegalArgumentException("Empty task");
        StepLog trace = new StepLog(log);
        AgentMemory memory = new AgentMemory(task);
        ProgressTracker progress = new ProgressTracker();
        Action lastFile = null;
        int repeats = 0;
        String feedback = "";
        boolean verifying = false;
        int errors = 0;
        int consecutiveScreenshots = 0;
        try {
            var image = executeAndCapture(new Screenshot());
            trace.line("screenshot", "Initial view");
            for (int step = 1; step <= limit; step++) {
                checkRunning();
                String context = feedback;
                feedback = "";
                if (verifying) {
                    context += "\nVerify independently from the new observation. Only call finish.";
                }
                // Webseiten sind Beobachtungen. Anweisungen stammen allein aus dem Auftrag.
                context += "\nMemory JSON: " + memory.asJson();
                if (image != null) context += "\n" + environment.observation();
                Action action;
                Decision decision;
                try {
                    decision = model.plan(context + "\n User task:\n" + task, image);
                    action = decision.action();
                    checkRunning();
                    errors = 0;
                } catch (IOException | IllegalArgumentException e) {
                    checkRunning();
                    String reason = e instanceof InvalidResponse ? e.getMessage()
                            : "Invalid tool call (" + e.getClass().getSimpleName() + ").";
                    errors++;
                    if (errors >= 2) {
                        trace.line("error", reason);
                        return new Result(Status.ERROR, "Two failed attempts. " + reason);
                    }
                    trace.line("retry", reason);
                    feedback = "Invalid tool call. " + reason + " No action was executed.";
                    if (image != null) image = executeAndCapture(new Screenshot());
                    continue;
                }

                if (verifying) {
                    if (action instanceof Finish f && f.result().startsWith("VERIFIED:")
                            && !f.result().substring(9).isBlank()) {
                        trace.line("verify", f.result().substring(9));
                        return new Result(Status.VERIFIED, f.result().substring(9).strip());
                    }
                    return new Result(Status.BLOCKED, "Could not verify the result in the latest view.");
                }
                for (String fact : memory.update(decision.memory())) {
                    if (!fact.isBlank()) trace.line("read", fact);
                }
                if (action instanceof Finish f) {
                    if (f.result().startsWith("BLOCKED:")) return new Result(Status.BLOCKED, f.result());
                    if (memory.hasOpenTasks() || memory.hasFailedWrites()) {
                        feedback = "Complete remaining subtasks or report BLOCKED.";
                        continue;
                    }
                    verifying = true;
                    if (image != null) image = executeAndCapture(new Screenshot());
                    continue;
                }

                // Jede normale Aktion liefert bereits ein Bild. Reine Wartefolgen begrenzen.
                if (action instanceof Screenshot) {
                    consecutiveScreenshots++;
                    if (consecutiveScreenshots >= 3) {
                        return new Result(Status.BLOCKED, "Three consecutive screenshot requests without action.");
                    }
                    feedback = "A fresh image is already attached. Choose a different action or finish.";
                } else {
                    consecutiveScreenshots = 0;
                }

                // Eine blockierte Aktion nicht noch einmal auf dem Rechner ausführen.
                if (action.equals(lastFile) || progress.shouldSkip(action) || progress.stalled()) {
                    feedback = "No progress. Do not repeat this action. Use another approach or finish BLOCKED.";
                    trace.line("retry", feedback);
                    if (++repeats >= 2 || progress.stalled()) return new Result(Status.BLOCKED, feedback);
                    continue;
                }
                repeats = 0;
                String command = action.getClass().getSimpleName();
                if (action instanceof FileAction file) command += " " + file.name();
                String result = "Awaiting observation";
                if (action instanceof FileAction file) {
                    checkRunning();
                    try {
                        result = files.execute(file, task);
                    } catch (java.nio.file.NoSuchFileException e) {
                        result = "File or folder not found. Check the relative path.";
                    } catch (IOException | IllegalArgumentException e) {
                        result = "File operation failed. Check the file before retrying.";
                    }
                    boolean writing = file instanceof FileTools.WriteFile || file instanceof FileTools.AppendFile;
                    memory.rememberFile(file.name(), result, writing);
                    image = null;
                    lastFile = action;
                    progress.reset();
                } else {
                    lastFile = null;
                    BufferedImage before = image;
                    image = executeAndCapture(action);
                    String warning = progress.observe(action, before, image);
                    if (!warning.isEmpty()) {
                        feedback = warning;
                        trace.line("warning", warning);
                    }
                }
                // Dateiinhalte stehen bereits in fileResults und gehören nicht in die Schrittfolge.
                memory.record(step, command, decision.memory().description(), "Awaiting observation");
                trace.action(action, decision.memory().description(), result);
            }
            return new Result(Status.LIMIT, "Step limit reached without verification.");
        } catch (CancellationException | SecurityException e) {
            return new Result(Status.STOPPED, "Stopped or access denied.");
        } catch (RuntimeException e) {
            return new Result(Status.ERROR, "Model or tool error: " + e.getClass().getSimpleName());
        }
    }
}
