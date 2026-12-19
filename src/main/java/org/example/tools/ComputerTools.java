package org.example.tools;

import com.openai.models.responses.ResponseCreateParams;
import java.io.IOException;
import org.example.tools.ToolRegistry.Spec;

public final class ComputerTools {
    private ComputerTools() {}

    public interface Action {}
    public record OpenSpotlight() implements Action {}
    public record Screenshot() implements Action {}
    public record Click(int x, int y) implements Action {
        public Click {
            if (x < 0 || y < 0) throw new IllegalArgumentException("Negative Koordinate");
        }
    }
    public record Type(String text) implements Action {
        public Type {
            if (text.isEmpty() || text.length() > 2000 || text.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("Ungültige Texteingabe");
        }
    }
    public record Scroll(int steps) implements Action {
        public Scroll {
            if (steps == 0 || steps < -10 || steps > 10) throw new IllegalArgumentException("Ungültige Scrollweite");
        }
    }
    public enum Key { ENTER, TAB, ESCAPE, BACK_SPACE, UP, DOWN, LEFT, RIGHT }
    public record PressKey(Key key) implements Action {
        public PressKey { java.util.Objects.requireNonNull(key); }
    }
    public record Finish(String result) implements Action {
        public Finish {
            if (result.isBlank()) throw new IllegalArgumentException("Ergebnis fehlt");
        }
    }

    public static final ToolRegistry TOOLS = new ToolRegistry(
            new Spec("open_spotlight", OpenSpotlight.class, "Toggle macOS Spotlight with Command+Space."),
            new Spec("screenshot", Screenshot.class, "Capture the primary screen."),
            new Spec("click", Click.class, "Left click at screenshot coordinates from the top left."),
            new Spec("type", Type.class, "Paste 1 to 2000 printable characters into the focused field."),
            new Spec("scroll", Scroll.class, "Scroll 1 to 10 steps at the pointer. Negative moves up."),
            new Spec("press_key", PressKey.class, "Press one navigation or editing key."),
            new Spec("finish", Finish.class, "Report the observed result for verification."));

    public static void register(ResponseCreateParams.Builder request) {
        TOOLS.register(request);
    }

    public static Action parse(String name, String arguments) throws IOException {
        return TOOLS.parse(name, arguments);
    }
}
