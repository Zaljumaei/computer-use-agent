package org.example.tools;

import com.openai.models.responses.ResponseCreateParams;
import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.example.tools.ComputerTools.*;

public class ComputerToolsTest {
    @Test public void registersDesktopAndFileTools() {
        var builder = ResponseCreateParams.builder().model("test").input("test");
        register(builder);
        assertEquals(13, builder.build().tools().orElseThrow().size());
    }

    @Test public void parsesActionsWithoutTouchingDesktop() throws IOException {
        assertEquals(new OpenSpotlight(), parse("open_spotlight", "{}"));
        assertEquals(new Screenshot(), parse("screenshot", "{}"));
        assertEquals(new Click(2, 1), parse("click", "{\"x\":2,\"y\":1}"));
        assertEquals(new Type("Köln"), parse("type", "{\"text\":\"Köln\"}"));
        assertEquals(new PressKey(Key.TAB), parse("press_key", "{\"key\":\"TAB\"}"));
        assertEquals(new Scroll(-3), parse("scroll", "{\"steps\":-3}"));
        assertEquals(new Finish("OK"), parse("finish", "{\"result\":\"OK\"}"));
    }

    @Test public void rejectsInvalidCalls() {
        assertThrows(IllegalArgumentException.class, () -> parse("unknown", "{}"));
        assertThrows(IOException.class, () -> parse("click", "{\"x\":0}"));
        assertThrows(IOException.class, () -> parse("scroll", "{\"steps\":11}"));
        assertThrows(IOException.class, () -> parse("press_key", "{\"key\":\"INVALID\"}"));
        assertThrows(IOException.class, () -> parse("screenshot", "{\"extra\":true}"));
    }
}
