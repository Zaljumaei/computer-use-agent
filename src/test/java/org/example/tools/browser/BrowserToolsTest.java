package org.example.tools.browser;

import com.openai.models.responses.ResponseCreateParams;
import org.junit.Test;
import java.io.IOException;
import static org.example.tools.browser.BrowserTools.*;
import static org.junit.Assert.*;

public class BrowserToolsTest {
    @Test public void onlyRegistersBrowserActions() throws IOException {
        var builder = ResponseCreateParams.builder().model("test").input("test");
        TOOLS.register(builder);
        assertEquals(15, builder.build().tools().orElseThrow().size());
        assertEquals(new FillInput("e2", "Berlin"),
                TOOLS.parse("fill_input", "{\"ref\":\"e2\",\"text\":\"Berlin\"}"));
        assertThrows(IllegalArgumentException.class, () -> TOOLS.parse("click", "{}"));
        assertThrows(IOException.class, () -> TOOLS.parse("click_element", "{\"ref\":\"#button\"}"));
        assertThrows(IllegalArgumentException.class, () -> new Navigate("file:///etc/hosts"));
        assertThrows(IllegalArgumentException.class, () -> new Navigate("javascript:alert(1)"));
        assertFalse(new FillInput("e1", "secret").toString().contains("secret"));
    }
}
