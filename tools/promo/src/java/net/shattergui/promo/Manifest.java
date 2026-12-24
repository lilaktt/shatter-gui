package net.shattergui.promo;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;

final class Manifest {
    static final String FILE = "manifest.json";

    private Manifest() {
    }

    static synchronized void done(Path out, String clip, String machine, String run, int frames, boolean clock,
                                  boolean tooltip, boolean cursor) throws IOException {
        Path file = out.resolve(FILE);
        JsonObject root = Files.isRegularFile(file)
                ? JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject() : new JsonObject();
        if (!root.has("clips")) {
            root.add("clips", new JsonObject());
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("done", true);
        entry.addProperty("machine", machine);
        entry.addProperty("run", run);
        entry.addProperty("frames", frames);
        entry.addProperty("finished", OffsetDateTime.now().toString());
        entry.addProperty("clock", clock ? "PASS" : "FAIL");
        entry.addProperty("tooltip", tooltip ? "PASS" : "FAIL");
        entry.addProperty("cursor", cursor ? "PASS" : "FAIL");
        root.getAsJsonObject("clips").add(clip, entry);
        Path tmp = out.resolve(FILE + ".tmp");
        Files.writeString(tmp, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
