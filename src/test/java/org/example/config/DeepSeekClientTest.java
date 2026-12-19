package org.example.config;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import static org.junit.Assert.*;

public class DeepSeekClientTest {
    @Test
    public void rejectsMissingKey() {
        assertThrows(IllegalArgumentException.class,
                () -> DeepSeekConfig.connect("http://localhost", " ", "test"));
    }

    @Test
    public void sendsResponsesRequestAndReadsText() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var auth = new AtomicReference<String>();
        var body = new AtomicReference<String>();
        server.createContext("/responses", exchange -> {
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = """
                    {"id":"resp_test","object":"response","status":"completed","model":"test-model",
                     "output":[{"type":"reasoning","id":"rs_test","summary":[]},
                       {"type":"message","role":"assistant","id":"msg_test","status":"completed",
                        "content":[{"type":"output_text","text":"Hal","annotations":[]},
                                   {"type":"output_text","text":"lo","annotations":[]}]}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var out = exchange.getResponseBody()) { out.write(response); }
        });
        server.start();
        try (var client = DeepSeekConfig.connect("http://127.0.0.1:" + server.getAddress().getPort(),
                "fake-key", "test-model")) {
            assertEquals("Hallo", client.ask("Guten Tag"));
            assertEquals("Bearer fake-key", auth.get());
            var request = new ObjectMapper().readTree(body.get());
            assertEquals("test-model", request.path("model").asText());
            assertEquals("Guten Tag", request.path("input").asText());
            assertFalse(request.has("messages"));
        } finally {
            server.stop(0);
        }
    }
}
