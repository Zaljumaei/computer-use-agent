package org.example.tools.files;

import org.example.tools.ComputerTools.Action;
import org.example.tools.ToolRegistry.Spec;
import java.io.IOException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import static java.nio.file.StandardOpenOption.*;

/** Schreibzugriff nur auf einfache TXT-Namen im Ausgabeordner. Vorhandene Dateien bleiben erhalten. */
public final class FileTools {
    public interface FileAction extends Action { String name(); }
    public record ListFiles(String name, int offset) implements FileAction {}
    public record FileInfo(String name) implements FileAction {}
    public record ReadFile(String name, int page, int offset, int maxCharacters) implements FileAction {
        public ReadFile(String name) { this(name, 1, 0, 3000); }
    }
    public record SearchInFile(String name, String query, int page, int offset) implements FileAction {}
    public record WriteFile(String name, String text) implements FileAction {}
    public record AppendFile(String name, String text) implements FileAction {}

    public static final Spec[] SPECS = {
        new Spec("list_files", ListFiles.class, "List a named folder, e.g. testrechnungen or Downloads. Start offset 0."),
        new Spec("file_info", FileInfo.class, "Get type, bytes and page count for a PDF, TXT or CSV."),
        new Spec("read_file", ReadFile.class, "Read up to 3000 characters. Start page 1, offset 0."),
        new Spec("search_in_file", SearchInFile.class, "Find literal text locally. Start page 1, offset 0. Up to five snippets."),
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

    private String list(Path folder, int offset) throws IOException {
        if (offset < 0 || !Files.isDirectory(folder)) throw new IllegalArgumentException();
        try (var stream = Files.list(folder)) {
            var entries = stream.filter(path -> !Files.isSymbolicLink(path))
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .filter(path -> Files.isDirectory(path) || FileAccessPolicy.supported(path))
                    .map(path -> path.getFileName() + (Files.isDirectory(path) ? "/" : ""))
                    .sorted().skip(offset).limit(31).toList();
            int count = Math.min(30, entries.size());
            return new ObjectMapper().writeValueAsString(Map.of("entries", entries.subList(0, count),
                    "hasMore", entries.size() > count, "nextOffset", offset + count));
        }
    }

    public String execute(FileAction action, String task) throws IOException {
        if (action instanceof WriteFile || action instanceof AppendFile) return write(action, task);
        Path path = new FileAccessPolicy(directory).resolve(action.name(), task);
        if (action instanceof ListFiles list) return list(path, list.offset());
        try (DocumentReader document = new DocumentReader(path)) {
            if (action instanceof FileInfo) return document.info();
            if (action instanceof SearchInFile search)
                return document.search(search.query(), search.page(), search.offset());
            if (action instanceof ReadFile read)
                return document.read(read.page(), read.offset(), read.maxCharacters());
            throw new IllegalArgumentException("Unknown file operation");
        }
    }

    private String write(FileAction action, String task) throws IOException {
        if (!namesIn(task).contains(action.name())) throw new SecurityException("Datei nicht beauftragt");
        Files.createDirectories(directory);
        if (Files.isSymbolicLink(directory)) throw new SecurityException("Verlinkter Ausgabeordner");
        Path path = directory.resolve(action.name());
        boolean exists = Files.exists(path, LinkOption.NOFOLLOW_LINKS);
        if (exists && (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 16000))
            throw new SecurityException("Kein kleines Textdokument");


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
