package lab.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads configuration from environment variables first, falling back to a local {@code .env} file.
 */
public final class Env {
    private final Map<String, String> fileValues;

    private Env(Map<String, String> fileValues) {
        this.fileValues = fileValues;
    }

    public static Env load(Path dotEnvPath) {
        Map<String, String> values = new LinkedHashMap<>();
        if (dotEnvPath != null && Files.isRegularFile(dotEnvPath)) {
            try {
                for (String rawLine : Files.readAllLines(dotEnvPath, StandardCharsets.UTF_8)) {
                    String line = rawLine.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    if (line.startsWith("export ")) line = line.substring(7).trim();
                    int eq = line.indexOf('=');
                    if (eq <= 0) continue;
                    String key = line.substring(0, eq).trim();
                    String val = stripQuotes(line.substring(eq + 1).trim());
                    values.put(key, val);
                }
            } catch (IOException ignored) {
                // Ignore unreadable .env and fall back to process environment / defaults.
            }
        }
        return new Env(values);
    }

    public String get(String key) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) return env.trim();
        String fromFile = fileValues.get(key);
        return fromFile != null && !fromFile.isBlank() ? fromFile.trim() : "";
    }

    public String get(String key, String defaultValue) {
        String v = get(key);
        return v.isEmpty() ? defaultValue : v;
    }

    public String firstNonEmpty(String... keys) {
        for (String key : keys) {
            String v = get(key);
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2) {
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return s.substring(1, s.length() - 1);
            }
        }
        return s;
    }
}
