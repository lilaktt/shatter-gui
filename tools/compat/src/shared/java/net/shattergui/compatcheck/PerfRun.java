package net.shattergui.compatcheck;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

final class PerfRun {
    private static final int ROUNDS = Integer.getInteger("shatter.compat.rounds", 20);
    private static final int WATCHED_TICKS = 40;

    private PerfRun() {
    }

    static void run(ClientGameTestContext context) {
        context.runOnClient(Native::perfOptions);
        boolean shaders = Shaders.select(context, true);
        context.waitTicks(40);
        Driver.freeRun(context);
        Driver.pass(context, 200);
        for (boolean on : shaders ? new boolean[]{false, true} : new boolean[]{false}) {
            if (shaders) {
                Driver.onClient(context, () -> Shaders.enable(on));
                Driver.pass(context, 200);
            }
            measure(context, on ? "shaders_inventory" : "inventory", () -> new InventoryScreen(Minecraft.getInstance().player));
        }
    }

    private static void measure(ClientGameTestContext context, String name, Supplier<Screen> screen) {
        int idleFrom = FrameClock.count();
        Driver.pass(context, 100);
        double[] idle = FrameClock.intervals(idleFrom, FrameClock.count());
        List<Double> first = new ArrayList<>();
        List<Double> worst = new ArrayList<>();
        List<Double> openFirst = new ArrayList<>();
        List<Double> during = new ArrayList<>();
        List<Double> open = new ArrayList<>();
        for (int round = 0; round < ROUNDS; round++) {
            int[] mark = new int[1];
            Driver.onClient(context, () -> {
                mark[0] = FrameClock.count();
                Native.setScreen(screen.get());
            });
            Driver.pass(context, 30);
            double[] opening = FrameClock.intervals(mark[0] - 1, FrameClock.count());
            openFirst.add(largest(opening, 3));
            for (double v : opening) {
                open.add(v);
            }
            Driver.onClient(context, () -> {
                mark[0] = FrameClock.count();
                Native.setScreen(null);
            });
            Driver.pass(context, WATCHED_TICKS);
            double[] closing = FrameClock.intervals(mark[0] - 1, FrameClock.count());
            first.add(largest(closing, 3));
            worst.add(largest(closing, closing.length));
            for (double v : closing) {
                during.add(v);
            }
            Driver.pass(context, 60);
        }
        Map<String, Object> row = Results.row("perf", name);
        row.put("idleMean", FrameClock.mean(idle));
        row.put("firstCloseEver", first.get(0));
        row.put("closeFirstFramesMedian", FrameClock.part(array(first.subList(1, first.size())), 0.5));
        row.put("closeWorstMedian", FrameClock.part(array(worst.subList(1, worst.size())), 0.5));
        row.put("closeMean", FrameClock.mean(array(during)));
        row.put("closeP95", FrameClock.part(array(during), 0.95));
        row.put("firstOpenEver", openFirst.get(0));
        row.put("openFirstFramesMedian", FrameClock.part(array(openFirst.subList(1, openFirst.size())), 0.5));
        row.put("openMean", FrameClock.mean(array(open)));
        row.put("rounds", ROUNDS);
        Results.write(row);
    }

    private static double largest(double[] values, int count) {
        double best = 0;
        for (int i = 0; i < Math.min(count, values.length); i++) {
            best = Math.max(best, values[i]);
        }
        return best;
    }

    private static double[] array(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }
}
