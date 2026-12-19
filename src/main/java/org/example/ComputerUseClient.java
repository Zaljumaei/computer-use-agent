package org.example;

import com.openai.client.OpenAIClient;
import com.openai.models.responses.ToolChoiceOptions;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.openai.models.responses.ResponseCreateParams;
import com.openai.models.responses.ResponseInputImage;
import com.openai.models.responses.ResponseInputItem;
import org.example.tools.ComputerTools;
import org.example.tools.ToolRegistry;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.List;
import org.example.memory.AgentMemory;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Shares the DeepSeekClient connection. Proposes one action without executing it. */
public final class ComputerUseClient implements AgentLoop.Planner {
    private final OpenAIClient client;
    private final String model;
    private final ToolRegistry tools;
    private final String instructions;

    ComputerUseClient(OpenAIClient client, String model, ToolRegistry tools, String instructions) {
        this.instructions = instructions;
        this.tools = tools;
        this.client = client;
        this.model = model;
    }

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    public record Proposal(String callId, ComputerTools.Action action, AgentMemory.Update memory) {}

    @Override
    public AgentLoop.Decision plan(String prompt, BufferedImage screenshot) throws IOException {
        Proposal proposal = nextAction(prompt, screenshot);
        return new AgentLoop.Decision(proposal.action(), proposal.memory());
    }

    @Override
    public ComputerTools.Action decide(String prompt, BufferedImage screenshot) throws IOException {
        Proposal proposal = nextAction(prompt, screenshot);
        return proposal.action();
    }

    /** Sends the entire supplied image to the model. Only pass approved test data. */
    public Proposal nextAction(String prompt, BufferedImage screenshot) throws IOException {
        if (prompt.isBlank()) throw new IllegalArgumentException("Leere Aufgabe");
        var message = ResponseInputItem.Message.builder()
                .role(ResponseInputItem.Message.Role.USER)
                .addInputTextContent(prompt);
        String context = instructions;
        if (screenshot != null) {
            var png = new ByteArrayOutputStream();
            if (!ImageIO.write(screenshot, "png", png)) throw new IOException("PNG encoder missing");
            var image = ResponseInputImage.builder().detail(ResponseInputImage.Detail.HIGH)
                    .imageUrl("data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray()))
                    .build();
            message.addContent(image);
            context += "\nScreenshot size in pixels: " + screenshot.getWidth() + " x " + screenshot.getHeight();
        } else {
            context += "\nFile result only. Request a screenshot before returning to screen controls.";
        }
        var request = ResponseCreateParams.builder()
                .model(model)
                .instructions(context)
                .inputOfResponse(List.of(ResponseInputItem.ofMessage(message.build())))
                .toolChoice(ToolChoiceOptions.REQUIRED);
        tools.register(request);

        var response = client.responses().create(request.build());
        var calls = response.output().orElse(List.of()).stream()
                .flatMap(item -> item.functionCall().stream()).toList();
        if (calls.isEmpty()) throw new InvalidResponse("No tool call returned. Return one function call.");
        if (calls.size() > 1) {
            throw new InvalidResponse("Received " + calls.size() + " tool calls. Return only the next action.");
        }
        var call = calls.getFirst();
        String name = call.name().orElseThrow(() -> new InvalidResponse("Missing tool name."));
        if (!tools.supports(name)) throw new InvalidResponse("Unknown tool. Choose a registered function.");
        String id = call.callId().orElse("");
        if (id.isBlank()) {
            throw new InvalidResponse("Missing tool call ID.");
        }
        String arguments = call.arguments().orElseThrow(() -> new InvalidResponse("Missing tool arguments."));
        ObjectNode fields = parseArguments(arguments);
        AgentMemory.Update update = parseMemory(fields);
        ComputerTools.Action action;
        try {
            action = tools.parse(name, fields.toString());
        } catch (IOException | IllegalArgumentException error) {
            throw new InvalidResponse("Invalid arguments for " + name + ". Check required fields and types.");
        }
        if (screenshot == null && !(action instanceof org.example.tools.files.FileTools.FileAction)
                && !(action instanceof ComputerTools.Finish) && !(action instanceof ComputerTools.Screenshot)) {
            throw new InvalidResponse("Request a screenshot before returning to screen controls.");
        }
        if (action instanceof ComputerTools.Click click
                && (click.x() >= screenshot.getWidth() || click.y() >= screenshot.getHeight())) {
            throw new InvalidResponse("Click outside screenshot. Use the supplied pixel dimensions.");
        }
        return new Proposal(id, action, update);
    }

    private ObjectNode parseArguments(String arguments) throws InvalidResponse {
        try {
            if (JSON.readTree(arguments) instanceof ObjectNode fields) return fields;
        } catch (JsonProcessingException e) {
            throw new InvalidResponse("Malformed JSON in tool arguments.");
        }
        throw new InvalidResponse("Tool arguments must be a JSON object.");
    }

    private AgentMemory.Update parseMemory(ObjectNode fields) throws InvalidResponse {
        var report = fields.remove("memory");
        if (report == null || report.isNull()) return AgentMemory.EMPTY;
        if (!(report instanceof ObjectNode memory)) throw new InvalidResponse("Memory must be a JSON object.");
        // Fehlende Berichtsfelder sind keine fehlerhaften Maus- oder Tastaturbefehle.
        for (String key : List.of("previousResult", "description")) {
            if (!memory.hasNonNull(key)) memory.put(key, "");
        }
        for (String key : List.of("facts", "completed", "remaining")) {
            if (!memory.hasNonNull(key)) memory.putArray(key);
        }
        try {
            return JSON.treeToValue(memory, AgentMemory.Update.class);
        } catch (JsonProcessingException e) {
            throw new InvalidResponse("Invalid memory. Use string arrays for facts, completed and remaining.");
        }
    }
}
