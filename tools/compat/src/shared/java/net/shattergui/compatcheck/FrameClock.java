package net.shattergui.compatcheck;

import java.util.Arrays;

public final class FrameClock {
    private static final long[] STARTS = new long[1 << 16];
    private static volatile int count;

    private FrameClock() {
    }

    public static void frame() {
        STARTS[count & (STARTS.length - 1)] = System.nanoTime();
        count++;
    }

    static int count() {
        return count;
    }

    static double[] intervals(int from, int to) {
        int n = Math.max(0, to - from - 1);
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            out[i] = (STARTS[(from + i + 1) & (STARTS.length - 1)] - STARTS[(from + i) & (STARTS.length - 1)]) / 1e6;
        }
        return out;
    }

    static double mean(double[] values) {
        return values.length == 0 ? -1 : Arrays.stream(values).average().orElse(-1);
    }

    static double part(double[] values, double q) {
        if (values.length == 0) {
            return -1;
        }
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[(int) Math.min(sorted.length - 1, Math.floor(q * sorted.length))];
    }
}
