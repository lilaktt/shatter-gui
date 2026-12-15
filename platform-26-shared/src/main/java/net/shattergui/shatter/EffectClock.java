package net.shattergui.shatter;

import net.shattergui.Clamp;
import net.minecraft.client.Minecraft;

public final class EffectClock {
    private static final float NANOS_PER_TICK = 50_000_000f;
    private static long lastTickNanos = System.nanoTime();
    private static long ticks;
    private static final TickGuard GUARD = new TickGuard();

    private EffectClock() {
    }

    public static void frameStarted() {
        GUARD.frameStarted(System.nanoTime());
    }

    public static boolean tickAllowed() {
        boolean allowed = GUARD.tick(System.nanoTime());
        net.shattergui.debug.ShatterProfiler.clientTick(allowed);
        return allowed;
    }

    public static long ticksSkipped() {
        return GUARD.skipped();
    }

    public static void tick() {
        lastTickNanos = System.nanoTime();
        ticks++;
    }

    public static double now() {
        return ticks + partialTick();
    }

    public static float partialTick() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isPaused()) {
            return mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        }
        return Clamp.of((System.nanoTime() - lastTickNanos) / NANOS_PER_TICK, 0f, 1f);
    }
}
