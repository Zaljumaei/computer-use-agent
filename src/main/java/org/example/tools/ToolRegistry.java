package org.example.tools;

import org.example.tools.ComputerTools.Action;
import com.openai.core.JsonValue;
import com.openai.models.responses.FunctionTool;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.openai.models.responses.ResponseCreateParams;
import java.io.IOException;
import java.util.List;
import java.util.ArrayList;
import org.example.memory.MemorySchema;
import org.example.tools.files.FileTools;

/** Gemeinsame Definition für die an DeepSeek gesendeten und lokal erlaubten Tools. */
public final class ToolRegistry {
    public record Spec(String name, Class<? extends Action> type, String description) {}
    private final List<Spec> tools;

    public ToolRegistry(Spec... tools) {
        this.tools = new ArrayList<>(List.of(tools));
        this.tools.addAll(List.of(FileTools.SPECS));
    }

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS).build();

    public void register(ResponseCreateParams.Builder request) {
        for (var tool : tools) {
            if (tool.type().getRecordComponents().length == 0) {
                var empty = FunctionTool.Parameters.builder()
                        .putAdditionalProperty("type", JsonValue.from("object"))
                        .putAdditionalProperty("properties", JsonValue.from(java.util.Map.of()))
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false)).build();
                request.addTool(FunctionTool.builder().name(tool.name()).description(tool.description())
                        .parameters(MemorySchema.addTo(empty)).strict(false).build());
            } else {
                request.addTool(tool.type(), builder -> {
                    var schema = builder.build()._parameters().asObject().orElseThrow();
                    var parameters = FunctionTool.Parameters.builder().putAllAdditionalProperties(schema).build();
                    builder.name(tool.name()).description(tool.description())
                            .parameters(MemorySchema.addTo(parameters));
                });
            }
        }
    }

    public boolean supports(String name) {
        return tools.stream().anyMatch(tool -> tool.name().equals(name));
    }

    public Action parse(String name, String arguments) throws IOException {
        var spec = tools.stream().filter(tool -> tool.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unbekanntes Tool"));
        if (!arguments.stripLeading().startsWith("{")) throw new IllegalArgumentException("JSON-Objekt erwartet");
        // Ältere Clients übergeben bei read_file nur den Dateinamen.
        if (spec.type() == FileTools.ReadFile.class) {
            var fields = (com.fasterxml.jackson.databind.node.ObjectNode) JSON.readTree(arguments);
            if (!fields.has("page")) fields.put("page", 1);
            if (!fields.has("offset")) fields.put("offset", 0);
            if (!fields.has("maxCharacters")) fields.put("maxCharacters", 3000);
            return JSON.treeToValue(fields, FileTools.ReadFile.class);
        }
        return JSON.readValue(arguments, spec.type());
    }
}
