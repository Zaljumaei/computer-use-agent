package org.example;

import com.openai.client.OpenAIClient;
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
        var png = new ByteArrayOutputStream();
        if (!ImageIO.write(screenshot, "png", png)) throw new IOException("PNG-Encoder fehlt");
        var image = ResponseInputImage.builder()
                .detail(ResponseInputImage.Detail.HIGH)
                .imageUrl("data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray()))
                .build();
        var message = ResponseInputItem.Message.builder()
                .role(ResponseInputItem.Message.Role.USER)
                .addInputTextContent(prompt)
                .addContent(image)
                .build();
        var request = ResponseCreateParams.builder()
                .model(model)
                .instructions(instructions + "\nScreenshot size in pixels: "
                        + screenshot.getWidth() + " x " + screenshot.getHeight())
                .inputOfResponse(List.of(ResponseInputItem.ofMessage(message)))
                .parallelToolCalls(false);
        tools.register(request);

        var response = client.responses().create(request.build());
        var calls = response.output().orElse(List.of()).stream()
                .flatMap(item -> item.functionCall().stream()).toList();
        if (calls.size() != 1) throw new IOException("Genau ein Tool-Aufruf erwartet");
        var call = calls.getFirst();
        String arguments = call.arguments().orElseThrow(() -> new IOException("Tool-Argumente fehlen"));
        if (!(JSON.readTree(arguments) instanceof ObjectNode fields)) throw new IOException("JSON-Objekt erwartet");
        var report = fields.remove("memory");
        AgentMemory.Update update = report == null ? AgentMemory.EMPTY : JSON.treeToValue(report, AgentMemory.Update.class);
        if (update == null) throw new IOException("Ungültiges Gedächtnis");
        String name = call.name().orElseThrow(() -> new IOException("Tool-Name fehlt"));
        var action = tools.parse(name, fields.toString());
        if (action instanceof ComputerTools.Click click
                && (click.x() >= screenshot.getWidth() || click.y() >= screenshot.getHeight())) {
            throw new IOException("Klick außerhalb des Screenshots");
        }
        return new Proposal(call.callId().filter(id -> !id.isBlank())
                .orElseThrow(() -> new IOException("Tool-Aufruf ohne ID")), action, update);
    }
}
