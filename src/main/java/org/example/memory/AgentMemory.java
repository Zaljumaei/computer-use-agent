package org.example.memory;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

/** Pro Auftrag ein Gedächtnis. Nur der Verlauf wird gekürzt, Fakten bleiben erhalten. */
public final class AgentMemory {
    public static final Update EMPTY = new Update("", "", List.of(), List.of(), List.of());
    public record Update(String previousResult, String description, List<String> facts,
                         List<String> completed, List<String> remaining) {
        public Update {
            Objects.requireNonNull(previousResult);
            Objects.requireNonNull(description);
            facts = List.copyOf(facts);
            completed = List.copyOf(completed);
            remaining = List.copyOf(remaining);
        }
    }
    public record Step(int number, String command, String description, String result) {}
    private final String task;
    private final List<Step> steps = new ArrayList<>();
    private final Map<String, String> facts = new LinkedHashMap<>();
    private final Set<String> completed = new LinkedHashSet<>();
    private final Set<String> remaining = new LinkedHashSet<>();
    private final Map<String, String> files = new LinkedHashMap<>();
    private static final ObjectMapper JSON = new ObjectMapper();

    public AgentMemory(String task) { this.task = task; }

    // Erst das neue Bild zeigt, ob die letzte Aktion erfolgreich war.
    public List<String> update(Update update) {
        if (!steps.isEmpty() && !update.previousResult().isBlank()) {
            Step last = steps.getLast();
            steps.set(steps.size() - 1, new Step(last.number(), last.command(),
                    last.description(), update.previousResult()));
        }
        List<String> changes = new ArrayList<>();
        for (String fact : update.facts()) {
            if (fact.isBlank()) continue;
            int separator = fact.indexOf('=');
            String key = separator > 0 ? fact.substring(0, separator) : fact;
            String value = separator > 0 ? fact.substring(separator + 1).strip() : fact;
            key = key.strip().toLowerCase(Locale.ROOT).replaceFirst("[.!]+$", "");
            if (key.isBlank() || value.isBlank()) continue;
            String previous = facts.put(key, value);
            if (!value.equals(previous)) changes.add(fact);
        }
        completed.addAll(update.completed());
        remaining.addAll(update.remaining());
        remaining.removeAll(completed);
        return changes;
    }

    public void record(int number, String command, String description, String result) {
        steps.add(new Step(number, command, description, result));
        if (steps.size() > 10) steps.removeFirst();
    }

    private final Set<String> failedWrites = new HashSet<>();

    public void rememberFile(String name, String result, boolean writing) {
        // Nur das jüngste Dokumentfragment senden, keine Sammlung ganzer Dokumente.
        files.clear();
        files.put(name, result);
        if (writing) {
            if (result.startsWith("Verified on disk:")) failedWrites.remove(name);
            else failedWrites.add(name);
        }
    }

    public boolean hasFailedWrites() { return !failedWrites.isEmpty(); }
    public boolean hasOpenTasks() { return !remaining.isEmpty(); }

    public String asJson() {
        return JSON.valueToTree(Map.of("task", task, "facts", facts, "completed", completed,
                "remaining", remaining, "steps", steps, "fileResults", files)).toString();
    }
}
