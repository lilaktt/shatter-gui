package net.shattergui.promo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class HumanMouse {
    static final String DIRECT = "direct";
    static final String OVERSHOOT = "overshoot";
    static final String UNDERSHOOT = "undershoot";
    static final String SEARCH = "search";

    private final Random random;
    private String lastStyle = "";
    private double lastSeconds = -1;
    private double lastBend;

    record Plan(List<double[]> points, String style, int corrections, double seconds) {
    }

    HumanMouse(Random random) {
        this.random = random;
    }

    double range(double from, double to) {
        return from + random.nextDouble() * (to - from);
    }

    double rangeApart(double from, double to, double previous, double minGap) {
        double value = range(from, to);
        for (int i = 0; i < 12 && previous >= 0 && Math.abs(value - previous) < minGap; i++) {
            value = range(from, to);
        }
        return value;
    }

    int frames(double fromSeconds, double toSeconds) {
        return (int) Math.round(range(fromSeconds, toSeconds) * Promo.FPS);
    }

    private String pickStyle(double distance, String wanted) {
        if (wanted != null && !wanted.isEmpty() && !"auto".equals(wanted)) {
            return wanted;
        }
        List<String> options = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        options.add(DIRECT);
        weights.add(distance < 140 ? 0.45 : 0.2);
        options.add(UNDERSHOOT);
        weights.add(distance < 60 ? 0.1 : 0.3);
        if (distance >= 150) {
            options.add(OVERSHOOT);
            weights.add(0.4);
        }
        if (distance >= 220) {
            options.add(SEARCH);
            weights.add(0.2);
        }
        double sum = 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).equals(lastStyle) && options.size() > 1) {
                weights.set(i, weights.get(i) * 0.25);
            }
            sum += weights.get(i);
        }
        double r = random.nextDouble() * sum;
        for (int i = 0; i < options.size(); i++) {
            r -= weights.get(i);
            if (r <= 0) {
                return options.get(i);
            }
        }
        return options.get(options.size() - 1);
    }

    Plan path(double x0, double y0, double x1, double y1, double target, String wantedStyle, int wantedCorrections) {
        List<double[]> points = new ArrayList<>();
        double dx = x1 - x0;
        double dy = y1 - y0;
        double distance = Math.hypot(dx, dy);
        if (distance < 1.5) {
            points.add(new double[]{x1, y1});
            return new Plan(points, DIRECT, 0, 1.0 / Promo.FPS);
        }
        String style = pickStyle(distance, wantedStyle);
        lastStyle = style;
        double ux = dx / distance;
        double uy = dy / distance;
        double nx = -uy;
        double ny = ux;
        double ax = x1;
        double ay = y1;
        double side = range(-1, 1) * Math.min(10, 2 + distance * 0.02);
        switch (style) {
            case OVERSHOOT -> {
                double past = Math.max(10, Math.min(48, distance * range(0.05, 0.1)));
                ax += ux * past + nx * side;
                ay += uy * past + ny * side;
            }
            case SEARCH -> {
                double past = target * range(0.62, 0.95);
                ax += ux * past + nx * side * 1.5;
                ay += uy * past + ny * side * 1.5;
            }
            case UNDERSHOOT -> {
                double shortBy = Math.max(9, Math.min(46, distance * range(0.07, 0.14)));
                ax -= ux * shortBy - nx * side;
                ay -= uy * shortBy - ny * side;
            }
            default -> {
                ax += range(-1.5, 1.5);
                ay += range(-1.5, 1.5);
            }
        }
        double fitts = (range(0.085, 0.125) + range(0.11, 0.15) * log2(distance / target + 1));
        double seconds = fitts * range(0.88, 1.18);
        if (lastSeconds > 0 && Math.abs(seconds - lastSeconds) < 0.025) {
            seconds += (random.nextBoolean() ? 1 : -1) * range(0.03, 0.06);
        }
        lastSeconds = seconds;
        double bend = range(0.07, 0.17) * (random.nextBoolean() ? 1 : -1);
        if (Math.signum(bend) == Math.signum(lastBend) && random.nextDouble() < 0.5) {
            bend = -bend;
        }
        lastBend = bend;
        segment(points, x0, y0, ax, ay, seconds, bend, 5.5);
        double total = seconds;
        if (!DIRECT.equals(style)) {
            hold(points, (int) Math.round(range(OVERSHOOT.equals(style) ? 0 : 1, UNDERSHOOT.equals(style) ? 6 : 3.4)));
            double back = SEARCH.equals(style) ? range(0.17, 0.26) : range(0.11, 0.2);
            double[] from = points.get(points.size() - 1);
            segment(points, from[0], from[1], x1, y1, back, range(0.08, 0.2) * (random.nextBoolean() ? 1 : -1), 3.0);
            total += back;
        } else if (Math.hypot(ax - x1, ay - y1) > 0.01) {
            double[] from = points.get(points.size() - 1);
            segment(points, from[0], from[1], x1, y1, range(0.05, 0.08), range(-0.2, 0.2), 1.0);
        }
        int corrections = wantedCorrections >= 0 ? wantedCorrections
                : (random.nextDouble() < 0.4 ? 1 + (random.nextDouble() < 0.45 ? 1 : 0) : 0);
        for (int c = 0; c < corrections; c++) {
            hold(points, 3 + random.nextInt(6));
            double[] from = points.get(points.size() - 1);
            boolean last = c == corrections - 1;
            double angle = range(0, Math.PI * 2);
            double reach = range(2.5, 7.5);
            double tx = last ? x1 : x1 + Math.cos(angle) * reach;
            double ty = last ? y1 : y1 + Math.sin(angle) * reach;
            if (last && Math.hypot(tx - from[0], ty - from[1]) < 2.5) {
                double[] away = {x1 + Math.cos(angle) * reach, y1 + Math.sin(angle) * reach};
                segment(points, from[0], from[1], away[0], away[1], range(0.06, 0.09), range(-0.3, 0.3), 1.0);
                hold(points, 2 + random.nextInt(4));
                from = points.get(points.size() - 1);
            }
            double time = range(0.06, 0.1);
            segment(points, from[0], from[1], tx, ty, time, range(-0.3, 0.3), 1.0);
            total += time;
        }
        double[] end = points.get(points.size() - 1);
        end[0] = x1;
        end[1] = y1;
        return new Plan(points, style, corrections, total);
    }

    private static void hold(List<double[]> points, int frames) {
        double[] last = points.get(points.size() - 1);
        for (int i = 0; i < frames; i++) {
            points.add(last.clone());
        }
    }

    private void segment(List<double[]> points, double x0, double y0, double x1, double y1, double seconds, double bend,
                         double minSide) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double distance = Math.hypot(dx, dy);
        if (distance < 0.01) {
            return;
        }
        double nx = -dy / distance;
        double ny = dx / distance;
        double a1 = range(0.18, 0.36);
        double a2 = range(0.6, 0.85);
        double lateral = bend * distance;
        if (Math.abs(lateral) < minSide) {
            lateral = Math.copySign(Math.min(minSide, distance * 0.45), bend == 0 ? 1 : bend);
        }
        double b1 = lateral;
        double b2 = lateral * range(0.3, 0.85);
        double c1x = x0 + dx * a1 + nx * b1;
        double c1y = y0 + dy * a1 + ny * b1;
        double c2x = x0 + dx * a2 + nx * b2;
        double c2y = y0 + dy * a2 + ny * b2;
        double skew = range(0.74, 0.94);
        double wobble = Math.min(1.6, distance * 0.006) * range(0.4, 1.0);
        double wobbleF = range(1.2, 2.4);
        double wobbleP = range(0, Math.PI * 2);
        int frames = Math.max(3, (int) Math.round(seconds * Promo.FPS));
        for (int f = 1; f <= frames; f++) {
            double tau = Math.pow(f / (double) frames, skew);
            double s = tau * tau * tau * (10 - 15 * tau + 6 * tau * tau);
            double m = 1 - s;
            double x = m * m * m * x0 + 3 * m * m * s * c1x + 3 * m * s * s * c2x + s * s * s * x1;
            double y = m * m * m * y0 + 3 * m * m * s * c1y + 3 * m * s * s * c2y + s * s * s * y1;
            double w = wobble * Math.sin(Math.PI * s) * Math.sin(2 * Math.PI * wobbleF * s + wobbleP);
            points.add(new double[]{x + nx * w, y + ny * w});
        }
    }

    static String describe(double x0, double y0, double x1, double y1, List<double[]> points) {
        double straight = Math.hypot(x1 - x0, y1 - y0);
        double length = 0;
        double px = x0;
        double py = y0;
        double ux = straight > 0 ? (x1 - x0) / straight : 0;
        double uy = straight > 0 ? (y1 - y0) / straight : 0;
        int overshoots = 0;
        boolean beyond = false;
        double[] speed = new double[points.size()];
        for (int i = 0; i < points.size(); i++) {
            double[] p = points.get(i);
            double step = Math.hypot(p[0] - px, p[1] - py);
            length += step;
            speed[i] = step * Promo.FPS;
            px = p[0];
            py = p[1];
            double along = (p[0] - x0) * ux + (p[1] - y0) * uy;
            if (!beyond && along > straight + 3) {
                beyond = true;
                overshoots++;
            } else if (beyond && along < straight + 1) {
                beyond = false;
            }
        }
        double peak = 0;
        int peakAt = 0;
        for (int i = 0; i < speed.length; i++) {
            if (speed[i] > peak) {
                peak = speed[i];
                peakAt = i;
            }
        }
        List<String> peaks = new ArrayList<>();
        List<String> minima = new ArrayList<>();
        for (int i = 1; i < speed.length - 1; i++) {
            if (speed[i] >= speed[i - 1] && speed[i] > speed[i + 1] && speed[i] > 0.12 * peak) {
                peaks.add(String.format(Locale.ROOT, "%.0f@%d", speed[i], i));
            }
            if (speed[i] <= speed[i - 1] && speed[i] < speed[i + 1] && i > 0) {
                minima.add(String.format(Locale.ROOT, "%.0f@%d", speed[i], i));
            }
        }
        return String.format(Locale.ROOT, "%.1f,%.1f,%.3f,%d,%d,%.0f,%.2f,%s,%s", straight, length,
                straight > 0 ? length / straight : 0, overshoots, points.size(), peak,
                points.isEmpty() ? 0 : (peakAt + 1) / (double) points.size(), String.join(" ", peaks),
                String.join(" ", minima));
    }

    private static double log2(double v) {
        return Math.log(v) / Math.log(2);
    }
}
