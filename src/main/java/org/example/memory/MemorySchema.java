package org.example.memory;

import com.openai.core.JsonValue;
import com.openai.models.responses.FunctionTool;
import java.util.*;

/** Ergänzt jedes Werkzeug um denselben Bericht, ohne einen zweiten Modellaufruf. */
public final class MemorySchema {
    private MemorySchema() {}

    public static FunctionTool.Parameters addTo(FunctionTool.Parameters parameters) {
        var schema = parameters._allProperties();
        var fields = schema.get("properties").convert(new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {});
        var text = Map.of("type", "string");
        var list = Map.of("type", "array", "items", text);
        var report = Map.of("previousResult", text, "description", text,
                "facts", list, "completed", list, "remaining", list);
        fields.put("memory", Map.of("type", "object", "properties", report,
                "required", report.keySet(), "additionalProperties", false));
        return parameters.toBuilder()
                .putAdditionalProperty("properties", JsonValue.from(fields))
                .putAdditionalProperty("required", JsonValue.from(fields.keySet())).build();
    }
}
