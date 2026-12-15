package net.shattergui.promo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

final class RealMouse {
    record Move(String id, String kind, double length, double[] t, double[] x, double[] y, double before, double hold,
                double after) {
        double durationMs() {
            return t[t.length - 1];
        }
    }

    private final Path source;
    private final List<Move> moves;
    private final Set<String> used = new HashSet<>();
    private Random random = new Random(1);

    private RealMouse(Path source, List<Move> moves) {
        this.source = source;
        this.moves = moves;
    }

    static RealMouse load(Path file) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Move> list = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("moves")) {
                JsonObject m = e.getAsJsonObject();
                list.add(new Move(m.get("id").getAsString(), m.get("kind").getAsString(), m.get("length").getAsDouble(),
                        doubles(m.getAsJsonArray("t")), doubles(m.getAsJsonArray("x")), doubles(m.getAsJsonArray("y")),
                        seconds(m, "beforeMs"), seconds(m, "holdMs"), seconds(m, "afterMs")));
            }
            return list.isEmpty() ? null : new RealMouse(file, list);
        } catch (Exception e) {
            throw new IllegalStateException("cannot read the mouse library " + file, e);
        }
    }

    private static double seconds(JsonObject m, String key) {
        return m.has(key) && !m.get(key).isJsonNull() ? m.get(key).getAsDouble() / 1000.0 : -1;
    }

    private static double[] doubles(JsonArray a) {
        double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    String describe() {
        long drags = moves.stream().filter(m -> "drag".equals(m.kind())).count();
        return String.format(Locale.ROOT, "%d recorded moves (%d drags) from %s", moves.size(), drags, source);
    }

    void startScene(Random sceneRandom) {
        random = sceneRandom;
        used.clear();
    }

    Move pick(String kind, double lengthSlots) {
        if (lengthSlots < 0.05) {
            return null;
        }
        List<Move> pool = new ArrayList<>();
        for (Move m : moves) {
            if (m.kind().equals(kind) && !used.contains(m.id())) {
                pool.add(m);
            }
        }
        if (pool.isEmpty()) {
            for (Move m : moves) {
                if (!used.contains(m.id())) {
                    pool.add(m);
                }
            }
        }
        if (pool.isEmpty()) {
            used.clear();
            pool.addAll(moves);
        }
        pool.sort((a, b) -> Double.compare(Math.abs(Math.log(a.length() / lengthSlots)),
                Math.abs(Math.log(b.length() / lengthSlots))));
        int best = 1;
        while (best < Math.min(3, pool.size())
                && Math.abs(Math.log(pool.get(best).length() / lengthSlots)) < Math.log(1.35)) {
            best++;
        }
        Move chosen = pool.get(random.nextInt(best));
        used.add(chosen.id());
        return chosen;
    }

    static List<double[]> place(Move m, double x0, double y0, double x1, double y1, double slotPx, int fps) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double distance = Math.hypot(dx, dy);
        double scale = distance / (m.length() * slotPx);
        double cos = distance > 0 ? dx / distance : 1;
        double sin = distance > 0 ? dy / distance : 0;
        double duration = m.durationMs();
        int frames = Math.max(1, (int) Math.ceil(duration * fps / 1000.0));
        List<double[]> points = new ArrayList<>();
        int j = 0;
        for (int k = 1; k <= frames; k++) {
            double time = Math.min(duration, k * 1000.0 / fps);
            while (j < m.t().length - 2 && m.t()[j + 1] < time) {
                j++;
            }
            double span = m.t()[j + 1] - m.t()[j];
            double f = span > 0 ? Math.max(0, Math.min(1, (time - m.t()[j]) / span)) : 1;
            double u = (m.x()[j] + (m.x()[j + 1] - m.x()[j]) * f) * slotPx * scale;
            double v = (m.y()[j] + (m.y()[j + 1] - m.y()[j]) * f) * slotPx * scale;
            points.add(new double[]{x0 + u * cos - v * sin, y0 + u * sin + v * cos});
        }
        double[] end = points.get(points.size() - 1);
        end[0] = x1;
        end[1] = y1;
        return points;
    }
}
