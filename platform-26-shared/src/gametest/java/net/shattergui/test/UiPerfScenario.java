package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.shattergui.ShatterGuiClient;
import net.shattergui.config.ShatterConfig;
import net.shattergui.config.screen.ShatterConfigScreen;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.test.perf.UiPerf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

final class UiPerfScenario {
    private static final int WARMUP = Integer.parseInt(option("perfWarmup", "60"));
    private static final String ONLY = option("perfOnly", "");

    private UiPerfScenario() {
    }

    static void run(ClientGameTestContext context) {
        int frames = Integer.parseInt(option("perfFrames", "400"));
        int scale = Integer.parseInt(option("perfScale", "2"));
        ShatterConfig config = ShatterConfig.get();
        boolean enabled = config.enabled;
        int scaleBefore = context.computeOnClient(mc -> mc.options.guiScale().get());
        config.enabled = false;
        List<String> rows = new ArrayList<>();
        try {
            EditorScenario.setScale(context, scale);
            String window = context.computeOnClient(mc -> mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight()
                    + " framebuffer " + Mc26.mainTarget().width + "x" + Mc26.mainTarget().height
                    + " gui scale " + mc.getWindow().getGuiScale());
            log("window " + window + ", " + frames + " frames per screen after " + WARMUP + " warm-up frames");
            if (ONLY.isEmpty()) {
                rows.add(measure(context, "world, no screen", null, null, frames));
                rows.add(measure(context, "vanilla pause screen", () -> new PauseScreen(true), null, frames));
            }
            for (ShatterConfigScreen.Tab tab : ShatterConfigScreen.Tab.values()) {
                if (!ONLY.isEmpty() && !ONLY.equalsIgnoreCase(tab.name())) {
                    continue;
                }
                rows.add(measure(context, "settings " + tab.name().toLowerCase(Locale.ROOT), () -> new ShatterConfigScreen(null),
                        tab, frames));
            }
        } finally {
            context.runOnClient(mc -> Mc26.setScreen(null));
            context.waitTicks(2);
            EditorScenario.setScale(context, scaleBefore);
            config.enabled = enabled;
        }
        log("| screen | frames | frame ms median/p95/max | UI ms median/p95/max | layout ms median | encoder draws | GL draws "
                + "| triangles | vertices | alloc KB/frame median/mean | previews | mod triangle batches/vertices | uploads | GC "
                + "count/total ms/max pause ms |");
        rows.forEach(UiPerfScenario::log);
    }

    private static String measure(ClientGameTestContext context, String name, Supplier<Screen> screen,
                                  ShatterConfigScreen.Tab tab, int frames) {
        if (screen == null) {
            context.runOnClient(mc -> Mc26.setScreen(null));
        } else {
            context.setScreen(screen);
        }
        if (tab != null) {
            context.runOnClient(mc -> ((ShatterConfigScreen) Mc26.screen()).selectTab(tab));
        }
        context.waitTicks(WARMUP);
        String shown = context.computeOnClient(mc -> Mc26.screen() == null ? "none" : Mc26.screen().getClass().getSimpleName());
        long gcCount = UiPerf.gcCount();
        long gcMillis = UiPerf.gcMillis();
        context.runOnClient(mc -> UiPerf.start());
        context.waitTicks(frames);
        List<UiPerf.Frame> list = context.computeOnClient(mc -> UiPerf.stop());
        long gcCountAfter = UiPerf.gcCount() - gcCount;
        long gcMillisAfter = UiPerf.gcMillis() - gcMillis;
        List<Long> pauses = UiPerf.pauses();
        long maxPause = pauses.stream().mapToLong(Long::longValue).max().orElse(0);
        String row = String.format(Locale.ROOT, "| %s (%s) | %d | %s | %s | %.3f | %.0f | %.0f | %.0f | %.0f | %.1f / %.1f | %.0f | %.0f / %.0f | %.0f | %d / %d / %d |",
                name, shown, list.size(), triple(list, f -> f.frameNs() / 1e6), triple(list, f -> f.uiNs() / 1e6),
                median(list, f -> f.layoutNs() / 1e6), median(list, UiPerf.Frame::encoderDraws), median(list, UiPerf.Frame::glDraws),
                median(list, UiPerf.Frame::primitives), median(list, UiPerf.Frame::vertices),
                median(list, f -> f.allocated() / 1024.0), list.stream().mapToDouble(f -> f.allocated() / 1024.0).average().orElse(0),
                median(list, UiPerf.Frame::previews), median(list, UiPerf.Frame::triangleBatches),
                median(list, UiPerf.Frame::triangleVertices), (double) list.stream().mapToInt(UiPerf.Frame::uploads).sum(),
                gcCountAfter, gcMillisAfter, maxPause);
        log(row);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            order.add(i);
        }
        order.sort((x, y) -> Long.compare(list.get(y).frameNs(), list.get(x).frameNs()));
        StringBuilder worst = new StringBuilder();
        for (int i : order.subList(0, Math.min(5, order.size()))) {
            UiPerf.Frame f = list.get(i);
            worst.append(String.format(Locale.ROOT, " #%d %.1f ms (UI %.1f, draws %d/%d, alloc %d KB, batches %d, uploads %d);", i,
                    f.frameNs() / 1e6, f.uiNs() / 1e6, f.encoderDraws(), f.glDraws(), f.allocated() / 1024, f.triangleBatches(),
                    f.uploads()));
        }
        log(name + " slowest:" + worst);
        return row;
    }

    private static String triple(List<UiPerf.Frame> list, ToDoubleFunction<UiPerf.Frame> value) {
        double[] sorted = list.stream().mapToDouble(value).sorted().toArray();
        if (sorted.length == 0) {
            return "-";
        }
        return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", pick(sorted, 0.5), pick(sorted, 0.95), sorted[sorted.length - 1]);
    }

    private static double median(List<UiPerf.Frame> list, ToDoubleFunction<UiPerf.Frame> value) {
        double[] sorted = list.stream().mapToDouble(value).sorted().toArray();
        return sorted.length == 0 ? 0 : pick(sorted, 0.5);
    }

    private static double pick(double[] sorted, double q) {
        return sorted[Math.min(sorted.length - 1, (int) Math.floor(q * (sorted.length - 1) + 0.5))];
    }

    private static String option(String key, String fallback) {
        for (String token : System.getProperty("shatter.test.only", "").split(",")) {
            if (token.startsWith(key + "=")) {
                return token.substring(key.length() + 1);
            }
        }
        return fallback;
    }

    private static void log(String line) {
        ShatterGuiClient.LOGGER.info("[ShatterTest] uiperf {}", line);
    }
}
