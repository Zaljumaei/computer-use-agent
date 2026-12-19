package org.example;

import com.openai.client.OpenAIClient;
import com.openai.models.responses.ResponseCreateParams;

import org.example.tools.ComputerTools;
import org.example.tools.browser.BrowserTools;
import java.util.List;
import java.util.stream.Collectors;

public final class DeepSeekClient implements AutoCloseable {
    private final OpenAIClient client;
    private final String model;

    public DeepSeekClient(OpenAIClient client, String model) {
        this.client = client;
        this.model = model;
    }

    public ComputerUseClient computerUse() {
        return new ComputerUseClient(client, model, ComputerTools.TOOLS, SystemPrompt.desktop());
    }

    public ComputerUseClient browserUse() {
        return new ComputerUseClient(client, model, BrowserTools.TOOLS, SystemPrompt.browser());
    }

    public String ask(String prompt) {
        if (prompt.isBlank()) throw new IllegalArgumentException("Leere Anfrage");
        var request = ResponseCreateParams.builder().model(model).input(prompt).build();

        var response = client.responses().create(request);
        String text = response.output().orElse(List.of()).stream()
                .flatMap(item -> item.message().stream())
                .flatMap(message -> message.content().orElse(List.of()).stream())
                .flatMap(part -> part.outputText().stream())
                .flatMap(output -> output.text().stream())
                .collect(Collectors.joining());
        if (text.isBlank()) throw new IllegalStateException("Keine Textantwort von DeepSeek");
        return text;
    }

    @Override
    public void close() {
        client.close();
    }
}
