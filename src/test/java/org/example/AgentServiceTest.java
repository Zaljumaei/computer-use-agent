package org.example;

import org.junit.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

public class AgentServiceTest {
    @Test public void explicitModeOverridesTaskKeywords() {
        assertEquals(AgentMode.DESKTOP, AgentMode.DESKTOP.resolve("Open browser"));
        assertEquals(AgentMode.BROWSER, AgentMode.BROWSER.resolve("Read a page"));
        assertEquals(AgentMode.BROWSER, AgentMode.AUTO.resolve("Visit example.org"));
    }

    @Test public void emptyTaskDoesNotStartTheDemo() {
        AgentService agent = new AgentService();
        assertEquals(AgentLoop.Status.ERROR, agent.run("  ").status());
        assertEquals(AgentLoop.Status.ERROR, agent.run("").status());
    }

    @Test public void uiCanStopBeforeAnyExternalAccess() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        AgentService agent = new AgentService(message -> {
            started.countDown();
            try {
                resume.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        var result = agent.runAsync("Open browser", AgentMode.AUTO);
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS));
            assertThrows(IllegalStateException.class, () -> agent.run("Second task"));
        } finally {
            agent.stop();
            resume.countDown();
        }
        assertEquals(AgentLoop.Status.STOPPED, result.get(3, TimeUnit.SECONDS).status());
        assertEquals(AgentLoop.Status.ERROR, agent.run("").status());
    }
}
