package org.example.memory;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

/** Ein fehlerhaftes Berichtsfeld darf die übrigen Beobachtungen nicht verwerfen. */
public final class MemoryParser {
    private MemoryParser() {}

    public static AgentMemory.Update parse(JsonNode report) {
        if (report == null || !report.isObject()) return AgentMemory.EMPTY;
        return new AgentMemory.Update(
                text(report.path("previousResult")),
                text(report.path("description")),
                facts(report.path("facts")),
                tasks(report.path("completed")),
                tasks(report.path("remaining")));
    }

    private static String text(JsonNode node) {
        return node.isTextual() ? node.textValue().strip() : "";
    }

    private static List<String> tasks(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) addTask(result, item);
        } else {
            addTask(result, node);
        }
        return result;
    }

    private static void addTask(List<String> result, JsonNode item) {
        String name = item.isObject() ? text(item.path("description")) : text(item);
        if (!name.isBlank()) result.add(name);
    }

    private static List<String> facts(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) addFact(result, item);
        } else {
            addFact(result, node);
        }
        return result;
    }

    private static void addFact(List<String> result, JsonNode item) {
        if (item.isTextual()) {
            if (!text(item).isBlank()) result.add(text(item));
            return;
        }
        if (!item.isObject()) return;

        // Das Modell kann Fakten im selben Schlüsselformat wie die Eingabe zurückgeben.
        if (item.has("key") && item.has("value")) {
            addPair(result, text(item.path("key")), item.path("value"));
            return;
        }
        for (var field : item.properties()) {
            addPair(result, field.getKey(), field.getValue());
        }
    }

    private static void addPair(List<String> result, String key, JsonNode value) {
        if (key.isBlank() || key.contains("=")) return;
        if (value.isTextual() || value.isNumber() || value.isBoolean()) {
            result.add(key + "=" + value.asText());
        }
    }
}
