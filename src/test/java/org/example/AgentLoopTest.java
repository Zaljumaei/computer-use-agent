package org.example;

import org.example.tools.ComputerTools.*;
import org.junit.Test;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.example.AgentLoop.Status.*;
import static org.junit.Assert.*;

public class AgentLoopTest {
    private static BufferedImage image() {
        return new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
    }

    @Test public void runsMultipleActionsWithoutConsoleInput() {
        var actions = new ArrayList<Action>();
        var plan = List.of(new Click(2, 3), new Type("Berlin"), new Finish("BLOCKED: Stop"));
        AgentLoop loop = new AgentLoop((task, image) -> plan.get(actions.size() - 1), action -> {
            actions.add(action);
            return image();
        });
        assertEquals(BLOCKED, loop.run("test").status());
        assertEquals(List.of(new Screenshot(), new Click(2, 3), new Type("Berlin")), actions);
    }

    @Test public void carriesHistoryAndVerifiesOnFreshImage() {
        var actions = new ArrayList<Action>();
        var logs = new ArrayList<String>();
        var frames = new ArrayList<BufferedImage>();
        var loop = new AgentLoop((prompt, frame) -> {
            assertTrue(prompt.contains("Aufgabe"));
            assertSame(frames.getLast(), frame);
            return switch (frames.size()) {
                case 1 -> new Type("privater Text");
                case 2 -> {
                    assertTrue(prompt.contains("Type"));
                    assertFalse(prompt.contains("privater Text"));
                    yield new Finish("VERIFIED: first claim");
                }
                default -> {
                    assertTrue(prompt.contains("Verify independently"));
                    assertFalse(prompt.contains("first claim"));
                    yield new Finish("VERIFIED: Feld gefüllt");
                }
            };
        }, action -> {
            actions.add(action);
            frames.add(image());
            return frames.getLast();
        }, logs::add, 3);
        assertEquals(new AgentLoop.Result(VERIFIED, "Feld gefüllt"), loop.run("Aufgabe"));
        assertEquals(List.of(new Screenshot(), new Type("privater Text"), new Screenshot()), actions);
        assertFalse(logs.toString().contains("privater Text"));
    }

    @Test public void neverExecutesVerificationActions() {
        var count = new AtomicInteger();
        var loop = new AgentLoop((p, i) -> count.incrementAndGet() == 1
                ? new Finish("done") : new Click(1, 1), a -> {
            assertTrue(a instanceof Screenshot);
            return image();
        }, s -> {}, 5);
        assertEquals(BLOCKED, loop.run("test").status());
    }

    @Test public void stopsRepeatedScreenshots() {
        var loop = new AgentLoop((prompt, frame) -> new Screenshot(), action -> image());
        assertEquals(BLOCKED, loop.run("test").status());
    }

    @Test public void routesWebTasksAndKeepsNativeAppsOnDesktop() {
        assertTrue(AgentMode.isBrowserTask("Öffne den Browser und suche nach Berlin"));
        assertTrue(AgentMode.isBrowserTask("Open example.org"));
        assertTrue(AgentMode.isBrowserTask("Suche bei Google nach Berlin"));
        assertFalse(AgentMode.isBrowserTask("Öffne den Rechner und rechne 17 × 23 aus."));
    }

    @Test public void avoidsThirdScrollOnUnchangedScreen() {
        var count = new AtomicInteger();
        var loop = new AgentLoop((prompt, frame) -> new Scroll(2), action -> {
            if (action instanceof Scroll) count.incrementAndGet();
            return image();
        });
        assertEquals(BLOCKED, loop.run("test").status());
        assertEquals(2, count.get());
    }

    @Test public void respectsBudget() {
        var count = new AtomicInteger();
        var loop = new AgentLoop((p, i) -> {
            count.incrementAndGet();
            return new Scroll(1);
        }, a -> image(), s -> {}, 3);
        assertEquals(LIMIT, loop.run("test").status());
        assertEquals(3, count.get());
    }

    @Test public void invalidResponseCanRecoverWithoutReplayingInput() {
        var loop = new AgentLoop((p, i) -> {
            if (!p.contains("Invalid tool")) throw new IOException();
            return new Finish("BLOCKED: Ziel fehlt");
        }, a -> image(), s -> {}, 3);
        assertEquals(BLOCKED, loop.run("test").status());
    }

    @Test public void reportsSpecificReasonAndOnlyRefreshesScreen() {
        var logs = new ArrayList<String>();
        var loop = new AgentLoop((prompt, frame) -> {
            throw new InvalidResponse("No tool call returned.");
        }, action -> {
            assertTrue(action instanceof Screenshot);
            return image();
        }, logs::add, 4);
        var result = loop.run("test");
        assertEquals(ERROR, result.status());
        assertTrue(result.message().contains("No tool call returned"));
        assertTrue(logs.getLast().contains("No tool call returned"));
    }

    @Test public void repeatedErrorsStopEarly() {
        var loop = new AgentLoop((p, i) -> { throw new IOException(); }, a -> image(), s -> {}, 5);
        assertEquals(ERROR, loop.run("test").status());
    }

    @Test public void refusesDeniedAction() {
        var loop = new AgentLoop((p, i) -> new Click(1, 1), a -> {
            if (a instanceof Click) throw new SecurityException();
            return image();
        }, s -> {}, 5);
        assertEquals(STOPPED, loop.run("test").status());
    }

    @Test public void stopPreventsLateAction() {
        var ref = new java.util.concurrent.atomic.AtomicReference<AgentLoop>();
        var loop = new AgentLoop((p, i) -> {
            ref.get().stop();
            return new Click(1, 1);
        }, a -> {
            assertTrue(a instanceof Screenshot);
            return image();
        }, s -> {}, 5);
        ref.set(loop);
        assertEquals(STOPPED, loop.run("test").status());
    }
}
