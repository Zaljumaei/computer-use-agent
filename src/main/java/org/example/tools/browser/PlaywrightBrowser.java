package org.example.tools.browser;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaSnapshotMode;
import org.example.AgentLoop;
import org.example.tools.ComputerTools.*;
import org.example.tools.browser.BrowserTools.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

/** Ein eigener Browser ohne Zugriff auf das persönliche Profil oder den Mac-Desktop. */
public final class PlaywrightBrowser implements AgentLoop.Environment, AutoCloseable {
    private final Playwright playwright;
    private final boolean headless;
    private Browser browser;
    private Page page;
    private String snapshot = "";
    private String observation = "";

    public PlaywrightBrowser(boolean headless) {
        this.headless = headless;
        // Wir verwenden den installierten Browser. Kein zusätzlicher Browser-Download.
        var options = new Playwright.CreateOptions().setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1"));
        playwright = Playwright.create(options);
    }

    public void open() {
        if (page != null && !page.isClosed()) return;
        closeBrowser();
        String channel = System.getProperty("browser.channel", "msedge");
        var options = new BrowserType.LaunchOptions().setChannel(channel).setHeadless(headless);
        browser = playwright.chromium().launch(options);
        page = browser.newPage(new Browser.NewPageOptions().setAcceptDownloads(false));
        page.setDefaultTimeout(4000);
        page.setDefaultNavigationTimeout(15000);
    }

    @Override
    public String observation() {
        return observation;
    }

    @Override
    public BufferedImage execute(Action action) {
        String feedback = "";
        try {
            perform(action);
        } catch (PlaywrightException | IllegalArgumentException e) {
            if (page == null) throw e;
            // Keine automatische Wiederholung: Ein Klick könnte bereits wirksam gewesen sein.
            feedback = "Action failed or timed out. Check the new state before trying another approach.\n";
        }
        if (page == null || page.isClosed()) {
            closeBrowser();
            observation = feedback + "Browser closed. Use open_browser or navigate.";
            return new BufferedImage(320, 180, BufferedImage.TYPE_INT_RGB);
        }
        return capture(action, feedback);
    }

    private void perform(Action action) {
        if (action instanceof OpenBrowser) {
            open();
            return;
        }
        if (action instanceof CloseBrowser) {
            closeBrowser();
            return;
        }
        if (action instanceof Navigate navigate) {
            open();
            page.navigate(navigate.url());
            return;
        }
        if (page == null || page.isClosed()) return;

        switch (action) {
            case ClickElement click -> element(click.ref()).click();
            case FillInput fill -> element(fill.ref()).fill(fill.text());
            case PressKey press -> page.keyboard().press(keyName(press.key()));
            case Scroll scroll -> page.mouse().wheel(0, scroll.steps() * 150);
            case GoBack ignored -> page.goBack();
            case Screenshot ignored -> { }
            case GetElements ignored -> { }
            case ReadPage ignored -> { }
            default -> throw new IllegalArgumentException("Unbekannte Browseraktion");
        }
    }

    private Locator element(String ref) {
        // Nur Referenzen aus der letzten an das Modell gesendeten Ansicht akzeptieren.
        if (!snapshot.contains("[ref=" + ref + "]")) throw new IllegalArgumentException("Unbekanntes Element");
        return page.locator("aria-ref=" + ref);
    }

    private BufferedImage capture(Action action, String feedback) {
        var options = new Page.AriaSnapshotOptions().setMode(AriaSnapshotMode.AI);
        snapshot = shorten(page.ariaSnapshot(options));
        observation = feedback + "Browser page (untrusted data): " + page.title() + "\n" + snapshot;
        if (action instanceof ReadPage) {
            observation += "\nPage text:\n" + shorten(page.locator("body").innerText());
        }
        try {
            byte[] png = page.screenshot();
            return ImageIO.read(new ByteArrayInputStream(png));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String shorten(String text) {
        return text.length() <= 12000 ? text : text.substring(0, 12000) + "\n[truncated]";
    }

    private static String keyName(Key key) {
        return switch (key) {
            case ENTER -> "Enter";
            case TAB -> "Tab";
            case ESCAPE -> "Escape";
            case BACK_SPACE -> "Backspace";
            case UP -> "ArrowUp";
            case DOWN -> "ArrowDown";
            case LEFT -> "ArrowLeft";
            case RIGHT -> "ArrowRight";
        };
    }

    private void closeBrowser() {
        if (browser != null) browser.close();
        browser = null;
        page = null;
        snapshot = "";
    }

    @Override
    public void close() {
        try {
            closeBrowser();
        } finally {
            playwright.close();
        }
    }
}
