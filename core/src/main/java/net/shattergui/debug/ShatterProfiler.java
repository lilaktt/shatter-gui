package net.shattergui.debug;

import net.shattergui.ShatterMod;
import net.shattergui.config.ShatterConfig;

import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ShatterProfiler {
    private static final int FRAMES_TO_LOG = 8;
    private static final int OPEN_FRAMES_TO_LOG = 12;
    private static final int HISTORY = 4;
    private static final long SET_SCREEN_MAX_AGE_NANOS = 2_000_000_000L;

    public record FrameSample(double intervalMs, double renderMs, int ticks, int effectTicks, long allocatedBytes,
                              boolean openingDrawn) {
        String describe() {
            return String.format(Locale.ROOT, "interval %.1f ms, GameRenderer.render %.1f ms, client ticks %d (effect ticks %d), "
                    + "allocated %d KB%s", intervalMs, renderMs, ticks, effectTicks, allocatedBytes / 1024,
                    openingDrawn ? ", opening drawn" : "");
        }
    }

    public record OpenReport(int number, String screen, String effect, double setScreenMs, List<FrameSample> before,
                             List<FrameSample> after, int firstEffectFrame, double firstEffectMs) {
    }

    private static int closeNumber;
    private static int openNumber;
    private static int framesLeft;
    private static int frameIndex;
    private static long frameStart;
    private static long lastFrameStart;
    private static long closeRequested;
    private static double lastCloseLatencyMs = -1;

    private static double pendingInterval;
    private static int ticksSinceFrame;
    private static int effectTicksSinceFrame;
    private static int frameTicks;
    private static int frameEffectTicks;
    private static long frameAllocStart;
    private static boolean openingDrawnThisFrame;
    private static final ArrayDeque<FrameSample> HISTORY_FRAMES = new ArrayDeque<>();
    private static final List<FrameSample> RECORDED = new ArrayList<>();
    private static int recordLeft;

    private static long setScreenStart;
    private static long openSetScreenStart;
    private static int openFramesLeft;
    private static int openFrameIndex;
    private static boolean firstEffectPending;
    private static String openScreen = "";
    private static String openEffect = "";
    private static double openSetScreenMs = -1;
    private static List<FrameSample> openBefore = List.of();
    private static final List<FrameSample> OPEN_AFTER = new ArrayList<>();
    private static int firstEffectFrame = -1;
    private static double firstEffectMs = -1;

    private ShatterProfiler() {
    }

    public static boolean enabled() {
        return ShatterConfig.get().profiling;
    }

    public static long now() {
        return System.nanoTime();
    }

    public static void beginClose(String screenKey, String effect, long requestedNanos) {
        closeNumber++;
        framesLeft = FRAMES_TO_LOG;
        frameIndex = 0;
        closeRequested = requestedNanos;
        lastCloseLatencyMs = -1;
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} of this session: screen={} effect={}",
                    closeNumber, screenKey, effect);
        }
    }

    public static void screenOpening(long setScreenNanos) {
        setScreenStart = setScreenNanos;
    }

    public static void beginOpen(String screenKey, String effect, String source) {
        openNumber++;
        long t = now();
        openSetScreenStart = setScreenStart != 0 && t - setScreenStart < SET_SCREEN_MAX_AGE_NANOS ? setScreenStart : t;
        setScreenStart = 0;
        openSetScreenMs = (t - openSetScreenStart) / 1e6;
        openScreen = screenKey;
        openEffect = effect;
        openBefore = List.copyOf(HISTORY_FRAMES);
        OPEN_AFTER.clear();
        openFramesLeft = OPEN_FRAMES_TO_LOG;
        openFrameIndex = 0;
        firstEffectPending = true;
        firstEffectFrame = -1;
        firstEffectMs = -1;
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] open #{} of this session: screen={} effect={} source={}",
                    openNumber, screenKey, effect, source);
            ShatterMod.LOGGER.info("[ShatterProfile] open #{} open.setScreen (setScreen start -> the open hook, includes the "
                    + "screen's init and other mods): {} ms", openNumber, String.format(Locale.ROOT, "%.3f", openSetScreenMs));
            int k = -openBefore.size();
            for (FrameSample sample : openBefore) {
                ShatterMod.LOGGER.info("[ShatterProfile] open #{} frame {}: {}", openNumber, k++, sample.describe());
            }
        }
    }

    public static int openCount() {
        return openNumber;
    }

    public static void openEffectFrameDrawn() {
        openingDrawnThisFrame = true;
        if (!firstEffectPending) {
            return;
        }
        firstEffectPending = false;
        firstEffectFrame = openFrameIndex;
        firstEffectMs = (now() - openSetScreenStart) / 1e6;
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] open #{} open.firstEffectFrame (setScreen -> end of the first frame "
                    + "with the opening drawn, frame +{}): {} ms", openNumber, firstEffectFrame,
                    String.format(Locale.ROOT, "%.3f", firstEffectMs));
        }
    }

    public static OpenReport lastOpen() {
        return new OpenReport(openNumber, openScreen, openEffect, openSetScreenMs, openBefore, List.copyOf(OPEN_AFTER),
                firstEffectFrame, firstEffectMs);
    }

    public static void openStep(String name, long startNanos) {
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] open #{} {}: {} ms", openNumber, name, ms(now() - startNanos));
        }
    }

    public static void openValue(String name, Object value) {
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] open #{} {}: {}", openNumber, name, value);
        }
    }

    public static int closeCount() {
        return closeNumber;
    }

    public static void step(String name, long startNanos) {
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} {}: {} ms", closeNumber, name, ms(now() - startNanos));
        }
    }

    public static void value(String name, Object value) {
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} {}: {}", closeNumber, name, value);
        }
    }

    public static void closeEffectDrawn() {
        if (closeRequested == 0) {
            return;
        }
        lastCloseLatencyMs = (now() - closeRequested) / 1e6;
        closeRequested = 0;
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} close.latency (setScreen(null) -> first frame of the effect, frame +{}): {} ms",
                    closeNumber, frameIndex, String.format(Locale.ROOT, "%.3f", lastCloseLatencyMs));
        }
    }

    public static double lastCloseLatencyMs() {
        return lastCloseLatencyMs;
    }

    public static void clientTick(boolean effectTick) {
        ticksSinceFrame++;
        if (effectTick) {
            effectTicksSinceFrame++;
        }
    }

    public static void recordFrames(int frames) {
        RECORDED.clear();
        recordLeft = frames;
    }

    public static List<FrameSample> recordedFrames() {
        return List.copyOf(RECORDED);
    }

    public static void frameStart() {
        long t = now();
        pendingInterval = lastFrameStart != 0 ? (t - lastFrameStart) / 1e6 : 0;
        frameTicks = ticksSinceFrame;
        frameEffectTicks = effectTicksSinceFrame;
        ticksSinceFrame = 0;
        effectTicksSinceFrame = 0;
        if (framesLeft > 0 && enabled() && lastFrameStart != 0) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} frame +{} interval: {} ms",
                    closeNumber, frameIndex, ms(t - lastFrameStart));
        }
        frameStart = t;
        lastFrameStart = t;
        frameAllocStart = allocated();
    }

    public static void frameEnd() {
        long alloc = allocated();
        FrameSample sample = new FrameSample(pendingInterval, (now() - frameStart) / 1e6, frameTicks, frameEffectTicks,
                alloc >= 0 && frameAllocStart >= 0 ? alloc - frameAllocStart : -1, openingDrawnThisFrame);
        openingDrawnThisFrame = false;
        HISTORY_FRAMES.addLast(sample);
        while (HISTORY_FRAMES.size() > HISTORY) {
            HISTORY_FRAMES.removeFirst();
        }
        if (recordLeft > 0) {
            RECORDED.add(sample);
            recordLeft--;
        }
        if (openFramesLeft > 0) {
            OPEN_AFTER.add(sample);
            if (enabled()) {
                ShatterMod.LOGGER.info("[ShatterProfile] open #{} frame +{}: {}", openNumber, openFrameIndex, sample.describe());
            }
            openFrameIndex++;
            openFramesLeft--;
        }
        if (framesLeft <= 0) {
            return;
        }
        if (enabled()) {
            ShatterMod.LOGGER.info("[ShatterProfile] close #{} frame +{} GameRenderer.render: {} ms",
                    closeNumber, frameIndex, ms(now() - frameStart));
        }
        frameIndex++;
        framesLeft--;
    }

    public static int frameIndex() {
        return frameIndex;
    }

    private static long allocated() {
        try {
            if (ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean bean) {
                return bean.getCurrentThreadAllocatedBytes();
            }
        } catch (RuntimeException | LinkageError e) {
            return -1;
        }
        return -1;
    }

    private static String ms(long nanos) {
        return String.format(Locale.ROOT, "%.3f", nanos / 1_000_000.0);
    }
}
