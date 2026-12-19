package org.example;

import org.example.memory.AgentMemory;
import org.example.tools.files.FileTools;
import org.example.tools.files.FileTools.*;
import org.example.tools.ComputerTools.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.util.List;
import static org.junit.Assert.*;

public class MemoryTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void updatesFactsByKeyAndDropsOldChunks() {
        var memory = new AgentMemory("Test");
        for (String fact : List.of("item.price=10", "item.price=12")) {
            memory.update(new AgentMemory.Update("", "", List.of(fact), List.of(), List.of()));
        }
        memory.rememberFile("first.txt", "old chunk", false);
        memory.rememberFile("next.txt", "new chunk", false);
        assertFalse(memory.asJson().contains("old chunk"));
        assertFalse(memory.asJson().contains("10"));
        assertTrue(memory.asJson().contains("12"));
    }

    @Test public void keepsFactsWhenStepsExpire() {
        var memory = new AgentMemory("Test");
        memory.update(new AgentMemory.Update("", "", List.of("8°C"), List.of(), List.of("Schreiben")));
        for (int i = 1; i <= 12; i++) memory.record(i, "step-" + i, "", "");
        assertFalse(memory.asJson().contains("\"step-1\""));
        assertTrue(memory.asJson().contains("8°C"));
        assertTrue(memory.hasOpenTasks());
    }

    @Test public void protectsExistingAndUnrequestedFiles() throws Exception {
        var files = new FileTools(folder.getRoot().toPath());
        String name = "notizen.txt";
        files.execute(new WriteFile(name, "Alt"), name);
        files.execute(new WriteFile(name, "Neu"), name);
        assertEquals("Alt\n", new com.fasterxml.jackson.databind.ObjectMapper().readTree(files.execute(new ReadFile(name), name)).get("content").asText());
        assertThrows(SecurityException.class, () -> files.execute(new ReadFile("../notizen.txt"), name));
        assertThrows(SecurityException.class, () -> files.execute(new ReadFile("fremd.txt"), name));
    }

    @Test public void weatherSurvivesWindowChangeAndWritesOnce() throws Exception {
        var directory = folder.getRoot().toPath();
        var file = directory.resolve("notizen.txt");
        Files.writeString(file, "Alte Notiz");
        String forecast = "Düsseldorf morgen: 8°C, bewölkt.";
        var model = new AgentLoop.Planner() {
            int turn;
            public Action decide(String prompt, BufferedImage image) { throw new AssertionError(); }

            public AgentLoop.Decision plan(String prompt, BufferedImage image) {
                turn++;
                if (turn == 1) {
                    var update = new AgentMemory.Update("", "Wetter abgelesen", List.of(forecast),
                            List.of("Wetter"), List.of("Speichern"));
                    return new AgentLoop.Decision(new AppendFile("notizen.txt", forecast), update);
                }
                assertNull(image);
                assertTrue(prompt.contains(forecast));
                assertTrue(prompt.contains("Verified on disk"));
                if (turn == 2) return new AgentLoop.Decision(new AppendFile("notizen.txt", forecast), AgentMemory.EMPTY);
                var done = new AgentMemory.Update("Gespeichert", "", List.of(), List.of("Speichern"), List.of());
                return new AgentLoop.Decision(new Finish("VERIFIED: gespeichert"), done);
            }
        };
        var loop = new AgentLoop(model, action -> {
            assertTrue(action instanceof Screenshot);
            return new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        }, System.out::println, 5, new FileTools(directory));
        assertEquals(AgentLoop.Status.VERIFIED, loop.run("Wetter in notizen.txt.").status());
        assertEquals("Alte Notiz\n" + forecast + "\n", Files.readString(file));
    }
}
