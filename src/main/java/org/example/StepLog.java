package org.example;

import org.example.tools.ComputerTools.*;
import org.example.tools.browser.BrowserTools.*;
import org.example.tools.files.FileTools.*;
import java.util.function.Consumer;

/** One readable line per event. Never print raw tool arguments or file contents. */
final class StepLog {
    private final Consumer<String> output;
    private int number;

    StepLog(Consumer<String> output) {
        this.output = output;
    }

    void line(String verb, String detail) {
        String text = detail.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        if (text.length() > 120) text = text.substring(0, 117) + "...";
        output.accept("%02d  %-10s  %s".formatted(++number, verb, text));
    }

    void action(Action action, String description, String result) {
        if (action instanceof FileAction file) {
            boolean writing = file instanceof WriteFile || file instanceof AppendFile;
            String path = writing ? "output/" + file.name() : file.name();
            if (result.startsWith("Verified on disk:")) {
                line("write", path);
                line("verify", path + " matches the requested text");
            } else if (!writing && result.startsWith("{")) {
                String operation = switch (file) {
                    case ListFiles list -> "list";
                    case FileInfo info -> "info";
                    case SearchInFile search -> "search";
                    default -> "read";
                };
                line(operation, path);
            } else {
                line("error", path + " — " + result);
            }
            return;
        }

        String verb = switch (action) {
            case Click c -> "click";
            case ClickElement c -> "click";
            case Type t -> "type";
            case FillInput f -> "type";
            case OpenBrowser b -> "open";
            case Navigate n -> "open";
            case OpenSpotlight s -> "open";
            case CloseBrowser b -> "close";
            case PressKey k -> "press";
            case GoBack b -> "back";
            case Scroll s -> "scroll";
            case Screenshot s -> "screenshot";
            default -> "read";
        };
        if (description.isBlank()) {
            description = action instanceof Type ? "Focused field" : action.toString();
        }
        line(verb, description);
    }
}
