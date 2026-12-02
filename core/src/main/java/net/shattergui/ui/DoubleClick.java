package net.shattergui.ui;

public final class DoubleClick {
    public static final long INTERVAL_MS = 250L;
    public static final double SLOP = 2.0;

    private long lastTime;
    private double lastX;
    private double lastY;
    private int lastButton = -1;

    public boolean press(long nowMs, double x, double y, int button) {
        boolean twice = button == lastButton && nowMs - lastTime < INTERVAL_MS && near(x, y);
        if (twice) {
            lastButton = -1;
        } else {
            lastTime = nowMs;
            lastX = x;
            lastY = y;
            lastButton = button;
        }
        return twice;
    }

    public void moved(double x, double y) {
        if (!near(x, y)) {
            reset();
        }
    }

    public void reset() {
        lastButton = -1;
    }

    private boolean near(double x, double y) {
        return Math.abs(x - lastX) <= SLOP && Math.abs(y - lastY) <= SLOP;
    }
}
