package net.shattergui.promo;

import net.minecraft.client.Minecraft;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class Promo {
    public static final int FPS = 60;
    public static final int FRAMES_PER_TICK = 3;
    public static final long UNITS_PER_TICK = 720;
    private static final boolean ENABLED = Boolean.getBoolean("shatter.promo");
    private static final int GUI_SCALE = Integer.getInteger("shatter.promo.guiScale", 5);
    private static final AtomicInteger PERMITS = new AtomicInteger();
    private static volatile boolean stepping;
    private static volatile boolean gateServer;
    private static volatile boolean synthetic;
    private static volatile boolean shift;
    private static volatile Cursor cursor = Cursor.HIDDEN;
    private static volatile int[] tooltip;
    private static volatile boolean forcedSize;
    private static volatile double nextRate = 1;
    private static volatile float fovScale = 1f;
    private static long frame = -1;
    private static long clientTicks;
    private static long units;
    private static long stepUnits = UNITS_PER_TICK / FRAMES_PER_TICK;
    private static int ticksThisFrame;
    private static double rate = 1;
    private static final long BASE_MILLIS = 100_000_000L;
    private static FrameStep step;
    private static FrameSink sink;

    private Promo() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    public static int guiScale() {
        return GUI_SCALE;
    }

    public static boolean stepping() {
        return stepping && frame >= 0;
    }

    public static long frame() {
        return frame;
    }

    public static long clientTicks() {
        return clientTicks;
    }

    public static int ticksThisFrame() {
        return ticksThisFrame;
    }

    public static float partial() {
        return (units % UNITS_PER_TICK) / (float) UNITS_PER_TICK;
    }

    public static float deltaTicks() {
        return stepUnits / (float) UNITS_PER_TICK;
    }

    public static double rate() {
        return rate;
    }

    public static double gameTicks() {
        return units / (double) UNITS_PER_TICK;
    }

    public static double gameSeconds() {
        return gameTicks() / 20.0;
    }

    public static long millis() {
        return stepping() ? BASE_MILLIS + Math.round(units * 50.0 / UNITS_PER_TICK) : System.currentTimeMillis();
    }

    public static float fovScale() {
        return stepping() ? fovScale : 1f;
    }

    static void fov(float scale) {
        fovScale = scale;
    }

    static void rate(double value) {
        nextRate = value;
    }

    public static boolean forcedSize() {
        return forcedSize;
    }

    static void forceSize() {
        forcedSize = true;
    }

    static void startStepping(FrameStep frames, FrameSink frameSink) {
        step = frames;
        sink = frameSink;
        frame = -1;
        clientTicks = 0;
        units = 0;
        rate = 1;
        nextRate = 1;
        fovScale = 1f;
        PERMITS.set(0);
        gateServer = true;
        stepping = true;
    }

    static void stopStepping() {
        stepping = false;
        gateServer = false;
        sink = null;
        cursor = Cursor.HIDDEN;
        shift = false;
        fovScale = 1f;
        nextRate = 1;
    }

    public static void frameStart() {
        if (!stepping) {
            return;
        }
        frame++;
        rate = nextRate;
        stepUnits = Math.max(1, Math.round(rate * UNITS_PER_TICK / FRAMES_PER_TICK));
        if (frame == 0) {
            units = 0;
            ticksThisFrame = 1;
        } else {
            long before = units;
            units += stepUnits;
            ticksThisFrame = (int) (units / UNITS_PER_TICK - before / UNITS_PER_TICK);
        }
        tooltip = null;
        step.frameStart();
    }

    public static void frameEnd() {
        FrameSink current = sink;
        if (stepping && frame >= 0 && current != null) {
            Minecraft mc = Minecraft.getInstance();
            Cursor state = cursor;
            Cursor shown = mc.screen == null ? Cursor.HIDDEN
                    : new Cursor(true, state.x(), state.y(), state.moving(), state.pressed());
            try {
                current.frame(frame, shown, tooltip);
            } catch (RuntimeException e) {
                net.shattergui.ShatterMod.LOGGER.error("[ShatterPromo] frame capture failed, stopping the recording", e);
                FrameStep frames = step;
                stopStepping();
                frames.end();
            }
        }
    }

    public static void tooltipPlaced(int x, int y, int width, int height) {
        if (stepping) {
            tooltip = new int[]{x, y, width, height};
        }
    }

    public static void clientTicked() {
        clientTicks++;
        PERMITS.incrementAndGet();
    }

    public static void serverTickStart(Consumer<BooleanSupplier> block) {
        if (!gateServer) {
            return;
        }
        block.accept(() -> !gateServer || PERMITS.get() > 0);
        if (gateServer) {
            PERMITS.decrementAndGet();
        }
    }

    public static boolean blocksReal() {
        return ENABLED && !synthetic;
    }

    static void synthetic(Runnable send) {
        synthetic = true;
        try {
            send.run();
        } finally {
            synthetic = false;
        }
    }

    public static boolean shiftDown() {
        return shift;
    }

    static void shift(boolean down) {
        shift = down;
    }

    static void cursor(Cursor state) {
        cursor = state;
    }

    public record Cursor(boolean visible, int x, int y, boolean moving, boolean pressed) {
        static final Cursor HIDDEN = new Cursor(false, 0, 0, false, false);
    }

    interface FrameSink {
        void frame(long index, Cursor cursor, int[] tooltip);
    }
}
