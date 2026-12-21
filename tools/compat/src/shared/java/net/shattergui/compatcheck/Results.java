package net.shattergui.compatcheck;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;

final class Results {
    static final Logger LOGGER = LoggerFactory.getLogger("ShatterCompat");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeSpecialFloatingPointValues().create();

    private Results() {
    }

    static Path dir() {
        Path dir = Path.of("compat").toAbsolutePath();
        try {
            Files.createDirectories(dir.resolve("shots"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return dir;
    }

    static Path shot(String name) {
        return dir().resolve("shots").resolve(name + ".png");
    }

    static Map<String, Object> row(String kind, String id) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("kind", kind);
        row.put("id", id);
        return row;
    }

    static void write(Map<String, Object> row) {
        String line = GSON.toJson(row);
        LOGGER.info("[Compat] {}", line);
        try {
            Files.writeString(dir().resolve("results.jsonl"), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
