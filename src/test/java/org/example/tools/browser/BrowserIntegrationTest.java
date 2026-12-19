package org.example.tools.browser;

import com.sun.net.httpserver.HttpServer;
import org.example.tools.ComputerTools.*;
import org.example.AgentLoop;
import org.junit.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import static org.example.tools.browser.BrowserTools.*;
import static org.junit.Assert.*;

/** Lokale Testseite ohne DeepSeek, externe Webseiten oder echtes Benutzerprofil. */
public class BrowserIntegrationTest {
    private static final String HTML = """
            <html lang="de"><body>
            <label>Stadt <input id="city"></label>
            <button onclick="document.querySelector('output').textContent = 'Ort: ' + city.value">Prüfen</button>
            <output></output>
            </body></html>
            """;

    @Test public void fillsAndVerifiesLocalForm() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] data = HTML.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, data.length);
            try (var stream = exchange.getResponseBody()) { stream.write(data); }
        });
        server.start();
        try (var browser = new PlaywrightBrowser(!Boolean.getBoolean("browser.visible"))) {
            browser.execute(new OpenBrowser());
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            assertTrue(browser.execute(new Navigate(url)).getWidth() > 320);
            browser.execute(new GetElements());
            String field = ref(browser, "textbox");
            browser.execute(new FillInput(field, "Berlin"));
            assertTrue(browser.observation(), browser.observation().contains("Berlin"));
            browser.execute(new PressKey(Key.TAB));
            browser.execute(new ClickElement(ref(browser, "button")));
            browser.execute(new ReadPage());
            assertTrue(browser.observation(), browser.observation().contains("Ort: Berlin"));
            browser.execute(new ClickElement("e99999"));
            assertTrue(browser.observation().contains("Action failed"));
            // Die Schleife muss dem Modell die aktuelle Seitenstruktur mitliefern.
            AgentLoop loop = new AgentLoop((prompt, image) -> {
                assertTrue(prompt.contains("Ort: Berlin"));
                assertTrue(prompt.contains("[ref="));
                return new Finish("VERIFIED: Ort: Berlin");
            }, browser);
            assertEquals(AgentLoop.Status.VERIFIED, loop.run("Prüfe den Ort").status());

            browser.execute(new Navigate(url + "/second"));
            browser.execute(new GoBack());
            assertTrue(browser.observation().contains("Stadt"));
            browser.execute(new Scroll(1));
            assertFalse(browser.observation().contains("Action failed"));
            browser.execute(new CloseBrowser());
            assertTrue(browser.observation().contains("Browser closed"));
        } finally {
            server.stop(0);
        }
    }

    private String ref(PlaywrightBrowser browser, String role) {
        var match = Pattern.compile(role + ".*?\\[ref=(e[0-9]+)]").matcher(browser.observation());
        assertTrue(browser.observation(), match.find());
        return match.group(1);
    }
}
