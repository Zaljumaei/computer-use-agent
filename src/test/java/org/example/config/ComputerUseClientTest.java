package org.example.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.example.tools.ComputerTools;
import org.example.tools.browser.BrowserTools;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class ComputerUseClientTest {
    @Test public void sendsImageAndToolsAndValidatesProposal() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var body = new AtomicReference<byte[]>();
        var output = new AtomicReference<String>();
        String click = """
                {"type":"function_call","name":"click","call_id":"call_1","arguments":"{\\"x\\":3,\\"y\\":1}"}
                """;
        output.set(click);
        server.createContext("/responses", exchange -> {
            body.set(exchange.getRequestBody().readAllBytes());
            byte[] data = ("{\"object\":\"response\",\"status\":\"completed\",\"output\":[" + output.get() + "]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, data.length);
            try (var stream = exchange.getResponseBody()) { stream.write(data); }
        });
        server.start();
        try (var client = DeepSeekConfig.connect("http://127.0.0.1:" + server.getAddress().getPort(),
                "fake-key", "test-model")) {
            var image = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
            image.setRGB(3, 1, 0xff123456);
            var agent = client.computerUse();
            var proposal = agent.nextAction("Klicke rechts", image);
            assertEquals("call_1", proposal.callId());
            assertEquals(new ComputerTools.Click(3, 1), proposal.action());
            var request = new ObjectMapper().readTree(body.get());
            assertTrue(request.path("instructions").asText().contains("4 x 2"));
            assertEquals("required", request.path("tool_choice").asText());
            var names = new HashSet<String>();
            request.path("tools").forEach(tool -> names.add(tool.path("name").asText()));
            assertEquals(Set.of("read_file", "write_file", "append_file", "open_spotlight", "click", "type", "scroll", "press_key", "finish", "screenshot"), names);
            for (var tool : request.path("tools")) {
                assertTrue(tool.at("/parameters/properties/memory/properties/facts").isObject());
            }
            var parts = request.at("/input/0/content");
            assertEquals("Klicke rechts", parts.at("/0/text").asText());
            assertEquals("input_image", parts.at("/1/type").asText());
            var url = parts.at("/1/image_url").asText();
            assertTrue(url.startsWith("data:image/png;base64,"));
            var decoded = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(url.split(",")[1])));
            assertEquals(image.getRGB(3, 1), decoded.getRGB(3, 1));
            output.set("");
            var missing = assertThrows(IOException.class, () -> agent.nextAction("Test", image));
            assertTrue(missing.getMessage().contains("No tool call"));
            output.set(click.replace("call_1", "   "));
            var blankId = assertThrows(IOException.class, () -> agent.nextAction("Test", image));
            assertEquals("Missing tool call ID.", blankId.getMessage());
            output.set(click + "," + click);
            var multiple = assertThrows(IOException.class, () -> agent.nextAction("Test", image));
            assertTrue(multiple.getMessage().contains("2 tool calls"));
            output.set(click);
            assertThrows(IOException.class, () -> agent.nextAction("Test", image.getSubimage(0, 0, 3, 2)));

            var json = new ObjectMapper();
            var arguments = json.createObjectNode();
            arguments.put("name", "notizen.txt").put("text", "Test");
            var memory = arguments.putObject("memory");
            memory.put("previousResult", "Abgelesen").put("description", "Notiz speichern");
            memory.putArray("facts").add("8°C");
            memory.putArray("completed").add("Wetter");
            memory.putArray("remaining").add("Schreiben");
            output.set(json.createObjectNode().put("type", "function_call").put("call_id", "id3")
                    .put("name", "append_file").put("arguments", arguments.toString()).toString());
            var decision = agent.plan("Test", image);
            assertTrue(decision.memory().facts().contains("8°C"));
            assertTrue(decision.action() instanceof org.example.tools.files.FileTools.AppendFile);

            memory.remove("completed");
            memory.remove("remaining");
            output.set(json.createObjectNode().put("type", "function_call").put("call_id", "id4")
                    .put("name", "append_file").put("arguments", arguments.toString()).toString());
            var partial = agent.plan("Test", image);
            assertEquals(2, json.readTree(body.get()).at("/input/0/content").size());
            assertTrue(partial.memory().remaining().isEmpty());
            assertTrue(partial.memory().facts().contains("8°C"));

            // Zwei aufeinanderfolgende Klicks mit abweichenden Memory-Formaten.
            for (int offset : new int[]{0, 30}) {
                var list = json.createObjectNode().put("x", 1).put("y", 1);
                var report = list.putObject("memory");
                report.putObject("facts").put("downloads.count", offset + 30);
                report.put("remaining", "Read files");
                report.putArray("completed").addNull().add("List page");
                report.put("extra", "ignored");
                output.set(json.createObjectNode().put("type", "function_call").put("call_id", "list" + offset)
                        .put("name", "click").put("arguments", list.toString()).toString());
                var page = agent.plan("Test", image);
                assertEquals(new ComputerTools.Click(1, 1), page.action());
                assertTrue(page.memory().facts().contains("downloads.count=" + (offset + 30)));
                assertTrue(page.memory().remaining().contains("Read files"));
                assertTrue(page.memory().completed().contains("List page"));
                list.put("x", "bad");
                output.set(json.createObjectNode().put("type", "function_call").put("call_id", "bad")
                        .put("name", "click").put("arguments", list.toString()).toString());
                assertThrows(IOException.class, () -> agent.plan("Test", image));
            }

            // Derselbe Endpunkt bekommt im Browsermodus nur die Browserfunktionen.
            output.set("""
                    {"type":"function_call","name":"click_element","call_id":"c2","arguments":"{\\"ref\\":\\"e3\\"}"}
                    """);
            var browser = client.browserUse();
            assertEquals(new BrowserTools.ClickElement("e3"), browser.decide("Test", image));
            var browserRequest = new ObjectMapper().readTree(body.get());
            names.clear();
            browserRequest.path("tools").forEach(tool -> names.add(tool.path("name").asText()));
            assertTrue(names.contains("navigate"));
            assertTrue(names.contains("fill_input"));
            assertFalse(names.contains("click"));
            assertFalse(names.contains("type"));
        } finally {
            server.stop(0);
        }
    }
}
