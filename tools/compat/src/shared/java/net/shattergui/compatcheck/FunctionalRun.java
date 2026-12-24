package net.shattergui.compatcheck;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.config.ShatterConfig;
import net.shattergui.debug.CloseWatchdog;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.fly.FlyOpen;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.shatter.ImageRect;
import net.shattergui.shatter.ShardManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class FunctionalRun {
    private static final int OPEN_WAIT = 60;
    private static final int UNLOCK_WAIT = 100;
    private static final int CLEAR_WAIT = 600;
    private static final Set<String> NOT_REPEATED = Set.of("creative", "merchant", "create_ponder", "shulker_tooltip",
            "ae2_crafting_terminal");

    private final ClientGameTestContext context;
    private final List<Cases.Case> all = new ArrayList<>();
    private final Set<String> vanilla = new HashSet<>();

    private FunctionalRun(ClientGameTestContext context) {
        this.context = context;
        String only = System.getProperty("shatter.compat.cases", "");
        List<Cases.Case> plain = Cases.vanilla(context);
        plain.forEach(c -> vanilla.add(c.id()));
        for (List<Cases.Case> part : List.of(plain, Cases.modded(context))) {
            part.stream().filter(c -> only.isEmpty() || List.of(only.split(",")).contains(c.id())).forEach(all::add);
        }
    }

    static void run(ClientGameTestContext context) {
        FunctionalRun run = new FunctionalRun(context);
        run.discover();
        ShatterConfig config = ShatterConfig.get();
        config.profiling = true;
        config.enabled = true;
        config.applyTo = ShatterConfig.APPLY_ALL;
        config.effect = "glass";
        List<String> phases = List.of(System.getProperty("shatter.compat.phases", "screens,gather,stress,containers,shaders").split(","));
        boolean shaders = Shaders.select(context, true);
        context.waitTicks(40);
        run.phases(phases, "plain");
        if (shaders && phases.contains("shaders")) {
            context.runOnClient(mc -> Shaders.enable(true));
            context.waitTicks(100);
            Map<String, Object> row = Results.row("shaders", "pack");
            row.put("inUse", context.computeOnClient(mc -> Shaders.inUse()));
            Results.write(row);
            run.phases(phases, "shaders");
        }
    }

    private void phases(List<String> phases, String tag) {
        ShatterConfig config = ShatterConfig.get();
        if (phases.contains("screens")) {
            config.openEffect = ShatterConfig.OPEN_FLY_FROM_BLOCK;
            for (Cases.Case c : all) {
                cycle(c, tag);
            }
        }
        if (phases.contains("gather")) {
            config.openEffect = ShatterConfig.OPEN_DATA_PREFIX + "glass";
            for (Cases.Case c : all) {
                gather(c, tag);
            }
            config.openEffect = ShatterConfig.OPEN_FLY_FROM_BLOCK;
        }
        if (phases.contains("stress")) {
            stress(tag);
        }
        if (phases.contains("containers") && tag.equals("plain")) {
            config.applyTo = ShatterConfig.APPLY_CONTAINERS;
            for (Cases.Case c : all) {
                containersOnly(c);
            }
            config.applyTo = ShatterConfig.APPLY_ALL;
        }
    }

    private void discover() {
        Map<String, Object> row = Results.row("discover", "keys");
        row.put("keys", context.computeOnClient(mc -> {
            List<String> names = new ArrayList<>();
            for (KeyMapping k : mc.options.keyMappings) {
                if (!k.getName().startsWith("key.") || k.getName().chars().filter(ch -> ch == '.').count() > 1) {
                    names.add(k.getName() + "=" + k.saveString());
                }
            }
            return names;
        }));
        row.put("menus", context.computeOnClient(mc -> BuiltInRegistries.MENU.keySet().stream().map(Object::toString)
                .filter(s -> !s.startsWith("minecraft:")).sorted().toList()));
        row.put("cases", all.stream().map(Cases.Case::id).toList());
        Results.write(row);
    }

    private static boolean hidden() {
        Screen s = Native.screen();
        return s != null && (OpenAssemble.hides(s) || FlyOpen.isAnimating(s));
    }

    private static String name(Screen s) {
        return s == null ? "none" : Cases.vanillaName(s).orElse(s.getClass().getName());
    }

    private String screenName() {
        return context.computeOnClient(mc -> name(Native.screen()));
    }

    private int opens() {
        return context.computeOnClient(mc -> ShatterProfiler.openCount());
    }

    private int closes() {
        return context.computeOnClient(mc -> ShatterProfiler.closeCount());
    }

    private boolean isContainer() {
        return context.computeOnClient(mc -> Native.screen() instanceof AbstractContainerScreen<?>);
    }

    private void close() {
        context.runOnClient(mc -> Native.setScreen(null));
        context.waitTick();
    }

    private String closeLikePlayer(Cases.Case c) {
        if (!c.id().equals("recipes")) {
            Player.escape();
            String left = screenName();
            if (left.equals("none")) {
                return "escape";
            }
            close();
            return "escape, then from " + left;
        }
        close();
        return "directly";
    }

    private void reset() {
        ShatterConfig.get().enabled = true;
        context.runOnClient(mc -> {
            if (Native.screen() != null) {
                Native.setScreen(null);
            }
        });
        context.waitTicks(2);
        context.runOnClient(mc -> {
            ShardManager.clear();
            Native.clearToasts(mc);
        });
        Player.command("gamemode survival @p");
        Player.clearFront();
        Player.look(0, 20);
        context.getInput().setCursorPos(3, 3);
    }

    private interface Body {
        void run(Map<String, Object> row);
    }

    private void scenario(String kind, String id, Body body) {
        Results.LOGGER.info("[Compat] BEGIN {} {}", kind, id);
        Map<String, Object> row = Results.row(kind, id);
        int slow = context.computeOnClient(mc -> CloseWatchdog.warnings());
        try {
            reset();
            body.run(row);
        } catch (RuntimeException | AssertionError e) {
            row.put("error", String.valueOf(e));
            Results.LOGGER.warn("[Compat] scenario {} {} did not run to its end", kind, id, e);
        }
        row.put("slowCloses", context.computeOnClient(mc -> CloseWatchdog.warnings()) - slow);
        Results.write(row);
        Results.LOGGER.info("[Compat] END {} {}", kind, id);
    }

    private boolean open(Cases.Case c, Map<String, Object> row) {
        c.open().run();
        int waited = 0;
        while (waited < OPEN_WAIT && context.computeOnClient(mc -> Native.screen() == null)) {
            context.waitTick();
            waited++;
        }
        String opened = screenName();
        row.put("screen", opened);
        boolean ok = !opened.equals("none") && (opened.contains(c.expected()) || opened.startsWith("class_") || opened.contains(".class_"));
        row.put("opened", ok);
        return ok;
    }

    private int unlock() {
        int ticks = 0;
        while (ticks < UNLOCK_WAIT && context.computeOnClient(mc -> hidden())) {
            context.waitTick();
            ticks++;
        }
        return ticks;
    }

    private void shot(String name) {
        context.runOnClient(mc -> Native.saveScreen(Results.shot(name)));
    }

    private int drain() {
        int ticks = 0;
        while (ticks < CLEAR_WAIT && context.computeOnClient(mc -> ShardManager.waveCount() > 0)) {
            context.waitTick();
            ticks++;
        }
        return ticks;
    }

    private void cycle(Cases.Case c, String tag) {
        String name = tag + "_" + c.id();
        scenario("cycle", name, row -> {
            int opens = opens();
            if (!open(c, row)) {
                return;
            }
            int flown = flight(name);
            row.put("flightShots", flown);
            row.put("unlockTicks", unlock() + flown);
            context.waitTicks(12);
            row.put("openEffects", opens() - opens);
            row.put("container", isContainer());
            row.put("panel", context.computeOnClient(mc -> panel()));
            if (c.id().equals("shulker_tooltip")) {
                shot(name + "_hover");
            }
            context.getInput().setCursorPos(3, 3);
            context.waitTicks(3);
            shot(name + "_screen");
            Object previous = context.computeOnClient(mc -> ShardManager.lastSpawned());
            int closes = closes();
            row.put("closedBy", closeLikePlayer(c));
            row.put("closeEffects", closes() - closes);
            context.runOnClient(mc -> capture(row, previous, name));
            shot(name + "_t1");
            context.waitTicks(6);
            shot(name + "_t7");
            row.put("latencyMs", context.computeOnClient(mc -> ShatterProfiler.lastCloseLatencyMs()));
            row.put("clearTicks", drain());
            ShatterConfig.get().enabled = false;
            for (Background background : Background.values()) {
                context.setScreen(() -> Native.blank(background));
                context.waitTicks(4);
                shot(name + "_blank_" + background.name().toLowerCase(Locale.ROOT));
                context.runOnClient(mc -> Native.setScreen(null));
                context.waitTicks(2);
            }
            after(row);
            ShatterConfig.get().enabled = true;
        });
    }

    private int flight(String name) {
        int ticks = 0;
        while (ticks < 3 && context.computeOnClient(mc -> hidden())) {
            ticks++;
            shot(name + "_fly" + ticks);
            context.waitTick();
        }
        return ticks;
    }

    private static void capture(Map<String, Object> row, Object previous, String name) {
        ShardManager.Batch batch = ShardManager.lastSpawned();
        boolean spawned = batch != null && batch != previous && ShardManager.batches().contains(batch);
        row.put("spawned", spawned);
        if (spawned) {
            row.put("effect", batch.effect().id());
            row.put("shards", batch.shards().size());
            Native.saveCapture(Reflect.field(batch, "slot"), Results.shot(name + "_capture"));
        }
    }

    private void after(Map<String, Object> row) {
        row.put("wavesLeft", context.computeOnClient(mc -> ShardManager.waveCount()));
        row.put("shardsLeft", context.computeOnClient(mc -> ShardManager.liveShardCount()));
        row.put("screenAfter", screenName());
        row.put("mouseGrabbed", context.computeOnClient(mc -> Native.mouseGrabbed(mc)));
        row.put("walked", Player.walk());
        Player.look(0, 20);
    }

    private static List<Double> panel() {
        Screen s = Native.screen();
        if (!(s instanceof AbstractContainerScreen<?>)) {
            return List.of();
        }
        ImageRect panel = ScreenCapture.guiBounds(s);
        return List.of(panel.x0(), panel.y0(), panel.x1(), panel.y1());
    }

    private void gather(Cases.Case c, String tag) {
        String name = tag + "_" + c.id();
        scenario("gather", name, row -> {
            int opens = opens();
            if (!open(c, row)) {
                return;
            }
            row.put("hiddenAtFirst", context.computeOnClient(mc -> hidden()));
            shot(name + "_gather1");
            context.waitTicks(4);
            shot(name + "_gather5");
            row.put("unlockTicks", unlock() + 4);
            shot(name + "_landed");
            context.waitTicks(8);
            shot(name + "_gathered");
            row.put("openEffects", opens() - opens);
            int closes = closes();
            row.put("escapes", escapes());
            context.waitTicks(2);
            row.put("closeEffects", closes() - closes);
            row.put("clearTicks", drain());
            after(row);
        });
    }

    private List<String> escapes() {
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 4 && context.computeOnClient(mc -> Native.screen() != null); i++) {
            Player.escape();
            context.waitTick();
            unlock();
            seen.add(screenName());
        }
        return seen;
    }

    private void containersOnly(Cases.Case c) {
        scenario("containers", c.id(), row -> {
            int opens = opens();
            if (!open(c, row)) {
                return;
            }
            unlock();
            context.waitTicks(3);
            row.put("container", isContainer());
            row.put("openEffects", opens() - opens);
            int closes = closes();
            close();
            context.waitTick();
            row.put("closeEffects", closes() - closes);
            row.put("waves", context.computeOnClient(mc -> ShardManager.waveCount()));
            drain();
            after(row);
        });
    }

    private void stress(String tag) {
        for (Cases.Case c : all) {
            if (!NOT_REPEATED.contains(c.id()) && repeated(c, tag)) {
                repeat(c, tag);
            }
        }
        for (int delay : new int[]{0, 1, 2}) {
            quick(tag, delay);
        }
        scenario("inventory_key", tag, row -> {
            context.getInput().pressKey(options -> options.keyInventory);
            row.put("screen", screenName());
            unlock();
            context.waitTicks(3);
            int closes = closes();
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(2);
            row.put("closeEffects", closes() - closes);
            row.put("clearTicks", drain());
            after(row);
        });
        scenario("switch", tag, row -> {
            int switches = 0;
            for (int i = 0; i < 10; i++) {
                context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
                context.waitTicks(2);
                context.runOnClient(mc -> Native.setScreen(Native.keyBinds(mc)));
                context.waitTicks(i % 3);
                context.setScreen(() -> Native.blank(Background.MENU));
                context.waitTick();
                switches += 3;
            }
            row.put("switches", switches);
            row.put("escapes", escapes());
            row.put("clearTicks", drain());
            after(row);
        });
    }

    private boolean repeated(Cases.Case c, String tag) {
        if (Boolean.getBoolean("shatter.compat.repeatAll")) {
            return true;
        }
        return Set.of("inventory", "chest").contains(c.id()) || tag.equals("plain") && (c.id().equals("pause") || !vanilla.contains(c.id()));
    }

    private void repeat(Cases.Case c, String tag) {
        scenario("repeat20", tag + "_" + c.id(), row -> {
            int closes = closes();
            int opened = 0;
            int peak = 0;
            for (int i = 0; i < 20; i++) {
                c.open().run();
                for (int w = 0; w < 20 && context.computeOnClient(mc -> Native.screen() == null); w++) {
                    context.waitTick();
                }
                if (context.computeOnClient(mc -> Native.screen() != null)) {
                    opened++;
                }
                context.waitTicks(i % 4);
                if (i % 2 == 0) {
                    escapes();
                } else {
                    close();
                }
                peak = Math.max(peak, context.computeOnClient(mc -> ShardManager.liveShardCount()));
            }
            row.put("openings", opened);
            row.put("closeEffects", closes() - closes);
            row.put("peakShards", peak);
            row.put("clearTicks", drain());
            after(row);
        });
    }

    private void quick(String tag, int delay) {
        scenario("quick", tag + "_" + delay, row -> {
            int closes = closes();
            for (int i = 0; i < 5; i++) {
                if (delay == 0) {
                    context.runOnClient(mc -> {
                        Native.setScreen(new InventoryScreen(mc.player));
                        Native.setScreen(null);
                    });
                    context.waitTick();
                } else {
                    context.getInput().pressKey(options -> options.keyInventory);
                    context.waitTicks(delay - 1);
                    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                }
                context.waitTicks(3);
            }
            row.put("closeEffects", closes() - closes);
            row.put("clearTicks", drain());
            after(row);
        });
    }
}
