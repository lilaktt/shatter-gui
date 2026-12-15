package net.shattergui.shatter;

public final class TickGuard {
    public static final long TICK_NANOS = 50_000_000L;
    public static final long STALL_NANOS = 150_000_000L;
    private static final long MAX_DEBT_NANOS = 9 * TICK_NANOS;
    private static final int DEBT_FRAMES = 3;

    private long frames;
    private long runFrame = -1;
    private long lastNanos;
    private boolean started;
    private long debt;
    private int debtFrames;
    private long skipped;

    public void frameStarted(long nanos) {
        frames++;
        accrue(nanos);
        if (debtFrames > 0 && --debtFrames == 0) {
            debt = 0;
        }
    }

    public boolean tick(long nanos) {
        accrue(nanos);
        boolean first = runFrame != frames;
        runFrame = frames;
        if (!first && debt >= TICK_NANOS / 2) {
            debt -= TICK_NANOS;
            skipped++;
            return false;
        }
        return true;
    }

    public long skipped() {
        return skipped;
    }

    private void accrue(long nanos) {
        if (started) {
            long delta = nanos - lastNanos;
            if (delta > STALL_NANOS) {
                debt = Math.min(MAX_DEBT_NANOS, debt + delta - TICK_NANOS);
                debtFrames = DEBT_FRAMES;
            }
        }
        started = true;
        lastNanos = nanos;
    }
}
