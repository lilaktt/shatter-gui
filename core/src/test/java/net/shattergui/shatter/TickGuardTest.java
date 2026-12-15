package net.shattergui.shatter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TickGuardTest {
    private static final long MS = 1_000_000L;

    private static int run(TickGuard guard, long[] clock, double gapMs, int gameTicks) {
        clock[0] += (long) (gapMs * MS);
        int allowed = 0;
        for (int i = 0; i < gameTicks; i++) {
            if (guard.tick(clock[0] + i * 1000L)) {
                allowed++;
            }
        }
        clock[0] += MS;
        guard.frameStarted(clock[0]);
        return allowed;
    }

    private static int steady(TickGuard guard, long[] clock, double frameMs, int frames, int[] gameTotal) {
        double gameTime = 0;
        int game = 0;
        int effect = 0;
        for (int frame = 0; frame < frames; frame++) {
            gameTime += frameMs;
            int ticks = (int) (gameTime / 50) - game;
            game += ticks;
            effect += run(guard, clock, frameMs - 1, ticks);
        }
        gameTotal[0] = game;
        return effect;
    }

    @Test
    void everyTickRunsAtCommonFrameRates() {
        for (double frameMs : new double[]{1000.0 / 144, 1000.0 / 60, 1000.0 / 30, 1000.0 / 20, 1000.0 / 12, 1000.0 / 8}) {
            TickGuard guard = new TickGuard();
            int[] game = {0};
            int effect = steady(guard, new long[]{0}, frameMs, (int) (20_000 / frameMs), game);
            assertEquals(game[0], effect, "frame " + frameMs + " ms");
            assertEquals(0, guard.skipped(), "frame " + frameMs + " ms");
        }
    }

    @Test
    void aStallGivesTheEffectsOneTickInsteadOfTheBacklog() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        for (int frame = 0; frame < 30; frame++) {
            run(guard, clock, 49, 1);
        }
        assertEquals(1, run(guard, clock, 500, 10));
        assertEquals(1, run(guard, clock, 49, 1));
        assertEquals(1, run(guard, clock, 49, 1));
        assertEquals(9, guard.skipped());
    }

    @Test
    void aStallBeforeTheTicksOfAFrameDoesNotLetTheNextFrameCatchUp() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        int[] game = {0};
        steady(guard, clock, 100, 50, game);
        int during = run(guard, clock, 99 + 450, 2);
        int after = run(guard, clock, 99, 10);
        assertTrue(during + after <= 4, during + " + " + after);
        assertEquals(2, run(guard, clock, 99, 2));
    }

    @Test
    void aStallWithoutTicksBeforeTheOpeningFrame() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        run(guard, clock, 16, 1);
        run(guard, clock, 16, 0);
        run(guard, clock, 16, 0);
        assertEquals(1, run(guard, clock, 450, 8));
    }

    @Test
    void theDebtOfALongStallExpiresAfterTheCatchUp() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        int[] game = {0};
        steady(guard, clock, 66, 30, game);
        assertEquals(1, run(guard, clock, 2000, 10));
        long skipped = guard.skipped();
        int effect = steady(guard, clock, 66, 60, game);
        assertEquals(game[0], effect);
        assertEquals(skipped, guard.skipped());
    }

    @Test
    void ticksSpacedInRealTimeRunWithoutFrames() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        run(guard, clock, 50, 1);
        int allowed = 0;
        for (int i = 1; i <= 20; i++) {
            if (guard.tick(clock[0] + i * 50 * MS)) {
                allowed++;
            }
        }
        assertEquals(20, allowed);
    }

    @Test
    void theFirstTickOfEveryFrameRunsAsInSteppedGameTests() {
        TickGuard guard = new TickGuard();
        long[] clock = {0};
        for (double ms : new double[]{0.2, 1, 5, 50, 300, 2000, 1, 900}) {
            assertEquals(1, run(guard, clock, ms, 1));
        }
        assertEquals(0, guard.skipped());
    }
}
