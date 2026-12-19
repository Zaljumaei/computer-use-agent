package org.example;

import java.util.concurrent.CompletableFuture;

/** Die Oberfläche braucht nur den asynchronen Start und den Abbruch. */
public interface AgentRunner {
    CompletableFuture<AgentLoop.Result> runAsync(String task, AgentMode mode);
    void stop();
}
