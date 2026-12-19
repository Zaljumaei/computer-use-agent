package org.example.tools.browser;

import org.example.tools.ComputerTools.*;
import org.example.tools.ToolRegistry;
import org.example.tools.ToolRegistry.Spec;
import java.net.URI;

/** Das Modell wählt eine sichtbare Elementreferenz, niemals JavaScript oder CSS. */
public final class BrowserTools {
    private BrowserTools() {}

    public record OpenBrowser() implements Action {}
    public record CloseBrowser() implements Action {}
    public record ReadPage() implements Action {}
    public record GetElements() implements Action {}
    public record GoBack() implements Action {}

    public record Navigate(String url) implements Action {
        public Navigate {
            URI uri = URI.create(url);
            boolean web = "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme());
            if (!web || uri.getHost() == null || uri.getUserInfo() != null)
                throw new IllegalArgumentException("Nur HTTP(S)-Adressen ohne Zugangsdaten erlaubt");
        }

        // URLs können vertrauliche Suchparameter enthalten.
        @Override public String toString() { return "Navigate[" + URI.create(url).getHost() + "]"; }
    }

    public record ClickElement(String ref) implements Action {
        public ClickElement { validateRef(ref); }
    }

    public record FillInput(String ref, String text) implements Action {
        public FillInput {
            validateRef(ref);
            if (text == null || text.length() > 2000) throw new IllegalArgumentException("Ungültige Eingabe");
        }
        @Override public String toString() { return "FillInput[" + ref + "]"; }
    }

    private static void validateRef(String ref) {
        if (ref == null || !ref.matches("e[0-9]+")) throw new IllegalArgumentException("Ungültige Referenz");
    }

    public static final ToolRegistry TOOLS = new ToolRegistry(
            new Spec("open_browser", OpenBrowser.class, "Open a fresh browser if closed."),
            new Spec("navigate", Navigate.class, "Go to an absolute HTTP or HTTPS URL."),
            new Spec("click_element", ClickElement.class, "Click a current page ref such as e5."),
            new Spec("fill_input", FillInput.class, "Replace text in an editable field by ref."),
            new Spec("read_page", ReadPage.class, "Read the visible page text."),
            new Spec("get_elements", GetElements.class, "Refresh the page structure and element refs."),
            new Spec("press_key", PressKey.class, "Press a key in the browser."),
            new Spec("scroll", Scroll.class, "Scroll up (negative) or down (positive), 1 to 10 steps."),
            new Spec("browser_screenshot", Screenshot.class, "Capture the current viewport."),
            new Spec("go_back", GoBack.class, "Go back one page."),
            new Spec("close_browser", CloseBrowser.class, "Close this isolated browser session."),
            new Spec("finish", Finish.class, "Report VERIFIED: with evidence or BLOCKED: with reason."));
}
