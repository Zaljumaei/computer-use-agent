package org.example.config;

import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.example.DeepSeekClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

public final class DeepSeekConfig {
    private static final String BASE_URL = "https://api.deepseek.com";
    private DeepSeekConfig() {}

    public static DeepSeekClient load() throws IOException {
        var local = new Properties();
        var file = Path.of(".env");
        if (Files.exists(file)) {
            try (var reader = Files.newBufferedReader(file)) {
                local.load(reader);
            }
        }
        String key = System.getenv().getOrDefault("DEEPSEEK_API_KEY",
                local.getProperty("DEEPSEEK_API_KEY", local.getProperty("API_KEY", "")));
        String model = System.getenv().getOrDefault("DEEPSEEK_MODEL",
                local.getProperty("DEEPSEEK_MODEL", "deepseek-flash"));
        return connect(BASE_URL, clean(key), clean(model));
    }

    private static String clean(String value) {
        String s = value.strip();
        if (s.length() >= 2 && (s.startsWith("\"") && s.endsWith("\"")
                || s.startsWith("'") && s.endsWith("'"))) {
            return s.substring(1, s.length() - 1).strip();
        }
        return s;
    }

    static DeepSeekClient connect(String baseUrl, String key, String model) {
        if (key.isBlank()) throw new IllegalArgumentException("DEEPSEEK_API_KEY fehlt");
        if (model.isBlank()) throw new IllegalArgumentException("DEEPSEEK_MODEL fehlt");
        var client = OpenAIOkHttpClient.builder().baseUrl(baseUrl).apiKey(key)
                .timeout(Duration.ofSeconds(60)).maxRetries(0).build();
        return new DeepSeekClient(client, model);
    }
}
