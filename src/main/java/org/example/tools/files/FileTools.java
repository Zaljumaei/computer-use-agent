package org.example.tools.files;

import org.example.tools.ComputerTools.Action;
import org.example.tools.ToolRegistry.Spec;
import java.io.IOException;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import static java.nio.file.StandardOpenOption.*;

/** Zugriff nur auf einfache TXT-Namen im Ausgabeordner. Vorhandene Dateien bleiben erhalten. */
public final class FileTools {
    public interface FileAction extends Action { String name(); }
    public record ReadFile(String name) implements FileAction {}
    public record WriteFile(String name, String text) implements FileAction {}
    public record AppendFile(String name, String text) implements FileAction {}

    public static final Spec[] SPECS = {
        new Spec("read_file", ReadFile.class, "Read a named .txt file from output."),
        new Spec("write_file", WriteFile.class, "Create a new named .txt file. Never overwrites."),
        new Spec("append_file", AppendFile.class, "Append a new line to a named .txt file or create it.")
    };

    private final Path directory;

    public FileTools(Path directory) { this.directory = directory; }

    public static Set<String> namesIn(String task) {
        var matcher = Pattern.compile("(?<![\\p{L}\\d._/\\\\-])[\\p{L}\\d_-]+[.]txt(?![\\p{L}\\d_/-])").matcher(task);
        Set<String> names = new HashSet<>();
        while (matcher.find()) names.add(matcher.group());
        return names;
    }

    public String execute(FileAction action, String task) throws IOException {
        if (!namesIn(task).contains(action.name())) throw new SecurityException("Datei nicht beauftragt");
        Files.createDirectories(directory);
        if (Files.isSymbolicLink(directory)) throw new SecurityException("Verlinkter Ausgabeordner");
        Path path = directory.resolve(action.name());
        boolean exists = Files.exists(path, LinkOption.NOFOLLOW_LINKS);
        if (exists && (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 16000))
            throw new SecurityException("Kein kleines Textdokument");
        if (action instanceof ReadFile) return "Read: " + Files.readString(path);

        String before = exists ? Files.readString(path) : "";
        String text = action instanceof WriteFile write ? write.text() : ((AppendFile) action).text();
        if (text == null || text.isBlank() || text.length() > 4000)
            throw new IllegalArgumentException("Ungültiger Dateiinhalt");
        if (action instanceof WriteFile && exists) return "Already exists. Read before appending.";
        if (!text.endsWith("\n")) text += "\n";
        // Bei einem erneuten Modellaufruf dieselbe letzte Zeile nicht doppelt schreiben.
        if (before.equals(text) || before.endsWith("\n" + text)) return "Verified on disk: " + text;
        if (!before.isEmpty() && !before.endsWith("\n")) text = "\n" + text;
        if (exists) Files.writeString(path, text, APPEND, LinkOption.NOFOLLOW_LINKS);
        else Files.writeString(path, text, CREATE_NEW);
        // Nur den tatsächlich zurückgelesenen Zusatz an das Modell weitergeben.
        String after = Files.readString(path);
        if (!after.equals(before + text)) throw new IOException("Prüfung fehlgeschlagen");
        return "Verified on disk: " + after.substring(before.length());
    }
}
