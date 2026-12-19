package org.example.ui;

import org.example.*;
import org.junit.Test;
import javax.swing.SwingUtilities;
import java.util.concurrent.CompletableFuture;
import static org.junit.Assert.*;

public class AgentPanelTest {
    private static class FakeAgent implements AgentRunner {
        CompletableFuture<AgentLoop.Result> response;
        String task;
        AgentMode mode;
        boolean stopped;

        public CompletableFuture<AgentLoop.Result> runAsync(String task, AgentMode mode) {
            this.task = task;
            this.mode = mode;
            response = new CompletableFuture<>();
            return response;
        }

        public void stop() { stopped = true; }
    }

    @Test public void showsProgressResultAndCancellation() throws Exception {
        FakeAgent agent = new FakeAgent();
        var panel = new java.util.concurrent.atomic.AtomicReference<AgentPanel>();
        SwingUtilities.invokeAndWait(() -> {
            AgentPanel ui = new AgentPanel();
            panel.set(ui);
            ui.connect(agent);
            assertFalse(ui.start.isEnabled());
            ui.prompt.setText("  Open example.org  ");
            ui.mode.setSelectedItem(AgentMode.BROWSER);
            ui.start.doClick();
            assertEquals("Open example.org", agent.task);
            assertEquals(AgentMode.BROWSER, agent.mode);
            assertFalse(ui.start.isEnabled());
            assertTrue(ui.stop.isEnabled());
        });
        panel.get().appendLog("01  open  Browser");
        agent.response.complete(new AgentLoop.Result(AgentLoop.Status.VERIFIED, "Example Domain"));
        SwingUtilities.invokeAndWait(() -> {
            AgentPanel ui = panel.get();
            assertTrue(ui.activity.getText().contains("Browser"));
            assertEquals("Example Domain", ui.result.getText());
            ui.start.doClick();
            assertTrue(ui.result.getText().isEmpty());
            ui.stop.doClick();
            assertTrue(agent.stopped);
            assertFalse(ui.start.isEnabled());
        });
        agent.response.complete(new AgentLoop.Result(AgentLoop.Status.STOPPED, "Agent stopped."));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Agent stopped.", panel.get().result.getText());
            assertTrue(panel.get().start.isEnabled());
            assertFalse(panel.get().stop.isEnabled());
        });
    }
}
