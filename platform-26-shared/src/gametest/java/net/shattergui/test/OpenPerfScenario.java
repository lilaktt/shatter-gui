package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.shattergui.ShatterGuiClient;
import net.shattergui.config.ShatterConfig;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.render.ShardRenderer;
import net.shattergui.shatter.ShardManager;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

final class OpenPerfScenario {
    private static final int FRAMES = 14;
    private static final int OPENS = Integer.parseInt(option("openRepeats", "4"));
    private static final double REPEAT_FRAME_LIMIT_MS = Double.parseDouble(option("openLimitMs", "250"));
    private static final String OPEN_EFFECT = option("openEffect", "glass");
    private static final int FREE_FRAMES = 600;
    private static final long FREE_MS = Long.parseLong(option("openFreeMs", "1500"));
    private static final long STALL_MS = 450;

    private OpenPerfScenario() {
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext singleplayer, BiConsumer<Boolean, String> check) {
        ShatterConfig config = ShatterConfig.get();
        boolean enabled = config.enabled;
        String effect = config.effect;
        String openEffect = config.openEffect;
        List<String> rows = new ArrayList<>();
        List<String> freeRows = new ArrayList<>();
        Object inactivity = context.computeOnClient(mc -> inactivityLimit(mc, "MINIMIZED"));
        log("vanilla frame limit when inactive: " + inactivity + " -> MINIMIZED for the measurement (AFK would cap the game at "
                + "30 or 10 frames per second, the free run clicks keys without input events)");
        try {
            BlockPos feet = context.computeOnClient(mc -> mc.player.blockPosition());
            BlockPos chest = feet.offset(-1, 0, 2);
            BlockPos furnace = feet.offset(1, 0, 2);
            command(singleplayer, "setblock %d %d %d minecraft:chest[facing=north]", chest);
            command(singleplayer, "setblock %d %d %d minecraft:furnace[facing=north]", furnace);
            context.waitTicks(5);
            config.effect = "glass";
            config.openEffect = OPEN_EFFECT.equals("fly") ? ShatterConfig.OPEN_FLY_FROM_BLOCK
                    : OPEN_EFFECT.equals("none") ? ShatterConfig.OPEN_NONE : ShatterConfig.OPEN_DATA_PREFIX + OPEN_EFFECT;
            boolean free = freeRunAvailable() && !option("openFree", "on").equals("off");
            for (String mode : option("openMode", "off+on").split("\\+")) {
                boolean on = mode.equals("on");
                config.enabled = on;
                if (free) {
                    for (String target : List.of("inventory", "creative", "furnace", "chest")) {
                        for (int n = 1; n <= OPENS; n++) {
                            freeRows.add(freeOne(context, singleplayer, check, feet, chest, furnace, target, mode, n, ""));
                        }
                    }
                    if (on) {
                        for (String stall : List.of("stall_before", "stall_during")) {
                            for (String target : List.of("inventory", "chest")) {
                                freeRows.add(freeOne(context, singleplayer, check, feet, chest, furnace, target, mode, 1, stall));
                            }
                        }
                    }
                }
                for (String target : List.of("inventory", "creative", "furnace", "chest")) {
                    for (int n = 1; n <= OPENS; n++) {
                        rows.add(one(context, singleplayer, check, feet, chest, furnace, target, mode, n));
                    }
                }
            }
            if (!free) {
                log("real-time part skipped: " + (freeRunAvailable() ? "openFree=off" : "this test harness cannot let the "
                        + "game run freely (Fabric client game tests always step it)"));
            }
        } finally {
            if (inactivity instanceof Enum<?> previous) {
                context.runOnClient(mc -> inactivityLimit(mc, previous.name()));
            }
            config.enabled = enabled;
            config.effect = effect;
            config.openEffect = openEffect;
            singleplayer.getServer().runCommand("gamemode survival @p");
            context.waitTicks(5);
        }
        log("| screen | mod effect | open | opening frame: interval / render / client ticks / alloc KB | slowest of the next "
                + FRAMES + " frames: interval / render (frame) | setScreen until the open hook ms | first effect frame (+k, ms "
                + "after setScreen) | frames with the opening drawn / wave ticks |");
        rows.forEach(OpenPerfScenario::log);
        if (!freeRows.isEmpty()) {
            log("real time (the game runs freely, the key is clicked as by a player) | screen | mod effect | open | frames "
                    + "recorded | median frame ms | slowest frame: interval / render / client ticks / effect ticks (frame) "
                    + "| frames over 100 ms | setScreen until the open hook ms | first effect frame (+k, ms after setScreen) "
                    + "| frames with the opening drawn |");
            freeRows.forEach(OpenPerfScenario::log);
        }
    }

    private static String freeOne(ClientGameTestContext context, TestSingleplayerContext singleplayer,
                                  BiConsumer<Boolean, String> check, BlockPos feet, BlockPos chest, BlockPos furnace,
                                  String target, String mode, int n, String stall) {
        boolean on = mode.equals("on");
        String name = "openperf_free_" + mode + "_" + target + "_" + n + (stall.isEmpty() ? "" : "_" + stall);
        waitUntilClear(context);
        singleplayer.getServer().runCommand(target.equals("creative") ? "gamemode creative @p" : "gamemode survival @p");
        BlockPos at = target.equals("chest") ? chest : target.equals("furnace") ? furnace : null;
        if (at != null) {
            FlyScenario.lookAt(context, singleplayer, feet, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        } else {
            FlyScenario.lookAt(context, singleplayer, feet, feet.getX() + 0.5, feet.getY() + 0.5, feet.getZ() + 3.5);
        }
        context.waitTicks(5);
        int opensBefore = context.computeOnClient(mc -> ShatterProfiler.openCount());
        Minecraft client = Minecraft.getInstance();
        freeRun(true);
        try {
            sleep(400);
            client.execute(() -> {
                ShatterProfiler.recordFrames(FREE_FRAMES);
                if (stall.equals("stall_before")) {
                    sleep(STALL_MS);
                }
                KeyMapping mapping = at != null ? client.options.keyUse : client.options.keyInventory;
                KeyMapping.click(InputConstants.getKey(mapping.saveString()));
            });
            if (stall.equals("stall_during")) {
                sleep(at != null ? 250 : 150);
                client.execute(() -> sleep(STALL_MS));
            }
            sleep(FREE_MS);
        } finally {
            freeRun(false);
        }
        context.waitTick();
        List<ShatterProfiler.FrameSample> frames = context.computeOnClient(mc -> ShatterProfiler.recordedFrames());
        ShatterProfiler.OpenReport report = context.computeOnClient(mc -> ShatterProfiler.lastOpen());
        boolean hooked = report.number() > opensBefore;
        boolean shown = context.computeOnClient(mc -> Mc26.screen() != null);
        check.accept(shown, name + ": the screen must open");
        if (on) {
            check.accept(hooked, name + ": the opening must start");
        }
        if (!stall.isEmpty() && on) {
            int stalled = -1;
            for (int k = 0; k < frames.size(); k++) {
                if (frames.get(k).ticks() >= 4 && (stalled < 0 || frames.get(k).ticks() > frames.get(stalled).ticks())) {
                    stalled = k;
                }
            }
            check.accept(stalled >= 0, name + ": the stall of " + STALL_MS + " ms must make the game catch up ticks in one frame");
            if (stalled >= 0) {
                ShatterProfiler.FrameSample f = frames.get(stalled);
                check.accept(f.effectTicks() <= 2 && f.effectTicks() * 2 < f.ticks(), name + ": after a stall the effects must "
                        + "not catch up the missed ticks, advanced " + f.effectTicks() + " of " + f.ticks() + " client ticks");
                long drawnAfter = frames.subList(stalled + 1, frames.size()).stream()
                        .filter(ShatterProfiler.FrameSample::openingDrawn).count();
                check.accept(drawnAfter >= 3, name + ": the opening must still be seen after the stall, drawn in " + drawnAfter
                        + " frames after it");
            }
        }
        int slowest = 0;
        int over = 0;
        for (int k = 0; k < frames.size(); k++) {
            if (frames.get(k).intervalMs() > frames.get(slowest).intervalMs()) {
                slowest = k;
            }
            if (frames.get(k).intervalMs() > 100) {
                over++;
            }
        }
        double[] sorted = frames.stream().mapToDouble(ShatterProfiler.FrameSample::intervalMs).sorted().toArray();
        double median = sorted.length == 0 ? 0 : sorted[sorted.length / 2];
        ShatterProfiler.FrameSample worst = frames.isEmpty() ? null : frames.get(slowest);
        long drawn = frames.stream().filter(ShatterProfiler.FrameSample::openingDrawn).count();
        String row = String.format(Locale.ROOT, "| %s%s | %s | %d | %d | %s | %s | %d | %s | %s | %d |", target,
                stall.isEmpty() ? "" : " (" + stall + " " + STALL_MS + " ms)", mode, n, frames.size(),
                fmt(median), worst == null ? "-" : fmt(worst.intervalMs()) + " / " + fmt(worst.renderMs()) + " / " + worst.ticks()
                        + " / " + worst.effectTicks() + " (" + slowest + ")", over,
                hooked ? fmt(report.setScreenMs()) : "-",
                hooked && report.firstEffectFrame() >= 0 ? "+" + report.firstEffectFrame() + ", " + fmt(report.firstEffectMs()) : "-",
                drawn);
        log(name + " " + row);
        StringBuilder around = new StringBuilder();
        for (int k = Math.max(0, slowest - 3); k < Math.min(frames.size(), slowest + 6); k++) {
            ShatterProfiler.FrameSample f = frames.get(k);
            around.append(String.format(Locale.ROOT, " %d:[%.1f/%.1f/%d/%d/%dKB%s]", k, f.intervalMs(), f.renderMs(), f.ticks(),
                    f.effectTicks(), f.allocatedBytes() / 1024, f.openingDrawn() ? "/drawn" : ""));
        }
        log(name + " around the slowest frame (interval/render/ticks/effect ticks/alloc):" + around);
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(3);
        return row;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object inactivityLimit(Minecraft mc, String value) {
        try {
            Object option = mc.options.getClass().getMethod("inactivityFpsLimit").invoke(mc.options);
            Object previous = option.getClass().getMethod("get").invoke(option);
            Class<? extends Enum> type = (Class<? extends Enum>) Class.forName("net.minecraft.client.InactivityFpsLimit");
            option.getClass().getMethod("set", Object.class).invoke(option, Enum.valueOf(type, value));
            return previous;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "none in this version";
        }
    }

    private static boolean freeRunAvailable() {
        try {
            Class.forName("net.shattergui.test.gt.Lockstep");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static void freeRun(boolean free) {
        try {
            Class<?> lockstep = Class.forName("net.shattergui.test.gt.Lockstep");
            if (free) {
                lockstep.getMethod("stop").invoke(null);
            } else {
                lockstep.getMethod("start", Thread.class).invoke(null, Thread.currentThread());
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot switch the game test stepping", e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static String one(ClientGameTestContext context, TestSingleplayerContext singleplayer,
                              BiConsumer<Boolean, String> check, BlockPos feet, BlockPos chest, BlockPos furnace,
                              String target, String mode, int n) {
        boolean on = mode.equals("on");
        String name = "openperf_" + mode + "_" + target + "_" + n;
        waitUntilClear(context);
        if (target.equals("creative")) {
            singleplayer.getServer().runCommand("gamemode creative @p");
        } else {
            singleplayer.getServer().runCommand("gamemode survival @p");
        }
        BlockPos at = target.equals("chest") ? chest : target.equals("furnace") ? furnace : null;
        if (at != null) {
            FlyScenario.lookAt(context, singleplayer, feet, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
        } else {
            FlyScenario.lookAt(context, singleplayer, feet, feet.getX() + 0.5, feet.getY() + 0.5, feet.getZ() + 3.5);
        }
        context.waitTicks(5);
        int opensBefore = context.computeOnClient(mc -> ShatterProfiler.openCount());
        context.runOnClient(mc -> ShatterProfiler.recordFrames(FRAMES));
        context.getInput().pressKey(options -> at != null ? options.keyUse : options.keyInventory);
        Predicate<Object> opened = screen -> switch (target) {
            case "inventory" -> screen instanceof InventoryScreen;
            case "creative" -> screen instanceof CreativeModeInventoryScreen;
            default -> screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen)
                    && !(screen instanceof CreativeModeInventoryScreen);
        };
        int drawnFrames = 0;
        int waveTicks = 0;
        for (int k = 0; k < FRAMES; k++) {
            if (context.computeOnClient(mc -> ShardRenderer.gatherShardsDrawn()) > 0) {
                drawnFrames++;
            }
            waveTicks = Math.max(waveTicks, context.computeOnClient(mc -> OpenAssemble.waveTicks()));
            context.waitTick();
        }
        boolean shown = context.computeOnClient(mc -> opened.test(Mc26.screen()));
        check.accept(shown, name + ": the screen must open");
        List<ShatterProfiler.FrameSample> frames = context.computeOnClient(mc -> ShatterProfiler.recordedFrames());
        ShatterProfiler.OpenReport report = context.computeOnClient(mc -> ShatterProfiler.lastOpen());
        boolean hooked = report.number() > opensBefore;
        int opening = 0;
        for (int k = 0; k < frames.size(); k++) {
            if (frames.get(k).ticks() > 0) {
                opening = k;
                break;
            }
        }
        int slowest = 0;
        for (int k = 0; k < frames.size(); k++) {
            if (frames.get(k).intervalMs() > frames.get(slowest).intervalMs()) {
                slowest = k;
            }
        }
        double maxRender = frames.stream().mapToDouble(ShatterProfiler.FrameSample::renderMs).max().orElse(0);
        ShatterProfiler.FrameSample first = frames.isEmpty() ? null : frames.get(opening);
        ShatterProfiler.FrameSample worst = frames.isEmpty() ? null : frames.get(slowest);
        if (on) {
            check.accept(hooked, name + ": the opening must start (opens " + opensBefore + " -> " + report.number() + ")");
            if (hooked && !OPEN_EFFECT.equals("none")) {
                int nextTick = frames.size();
                for (int k = opening + 1; k < frames.size(); k++) {
                    if (frames.get(k).ticks() > 0) {
                        nextTick = k;
                        break;
                    }
                }
                check.accept(report.firstEffectFrame() >= 0 && report.firstEffectFrame() <= nextTick + 1,
                        name + ": the opening must be drawn by the frame after the next client tick (frame +" + (nextTick + 1)
                                + "), got frame +" + report.firstEffectFrame());
                if (!OPEN_EFFECT.equals("fly") && waveTicks > 0) {
                    check.accept(drawnFrames >= waveTicks - 2, name + ": the opening must be seen for its whole wave of "
                            + waveTicks + " ticks, drawn in " + drawnFrames + " frames");
                }
            }
        }
        if (n > 1 && worst != null) {
            check.accept(worst.intervalMs() < REPEAT_FRAME_LIMIT_MS && maxRender < REPEAT_FRAME_LIMIT_MS,
                    name + ": a repeated open must not freeze: slowest frame " + fmt(worst.intervalMs()) + " ms, slowest render "
                            + fmt(maxRender) + " ms, limit " + fmt(REPEAT_FRAME_LIMIT_MS) + " ms");
        }
        String row = String.format(Locale.ROOT, "| %s | %s | %d | %s | %s / %s (+%d) | %s | %s | %s |", target, mode, n,
                first == null ? "-" : fmt(first.intervalMs()) + " / " + fmt(first.renderMs()) + " / " + first.ticks() + " / "
                        + first.allocatedBytes() / 1024,
                worst == null ? "-" : fmt(worst.intervalMs()), fmt(maxRender), slowest,
                hooked ? fmt(report.setScreenMs()) : "-",
                hooked && report.firstEffectFrame() >= 0 ? "+" + report.firstEffectFrame() + ", " + fmt(report.firstEffectMs()) : "-",
                on ? drawnFrames + " / " + waveTicks : "-");
        log(name + " frames: " + describe(frames));
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(3);
        return row;
    }

    private static String describe(List<ShatterProfiler.FrameSample> frames) {
        StringBuilder out = new StringBuilder();
        for (ShatterProfiler.FrameSample f : frames) {
            out.append(String.format(Locale.ROOT, " [%.1f/%.1f/%d/%d]", f.intervalMs(), f.renderMs(), f.ticks(), f.effectTicks()));
        }
        return out.toString();
    }

    private static void waitUntilClear(ClientGameTestContext context) {
        for (int i = 0; i < 600 && context.computeOnClient(mc -> ShardManager.waveCount() > 0); i++) {
            context.waitTick();
        }
    }

    private static void command(TestSingleplayerContext singleplayer, String format, BlockPos pos) {
        singleplayer.getServer().runCommand(String.format(Locale.ROOT, format, pos.getX(), pos.getY(), pos.getZ()));
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String option(String key, String fallback) {
        for (String token : System.getProperty("shatter.test.only", "").split(",")) {
            if (token.startsWith(key + "=")) {
                return token.substring(key.length() + 1);
            }
        }
        return fallback;
    }

    private static void log(String line) {
        ShatterGuiClient.LOGGER.info("[ShatterTest] openperf {}", line);
    }
}
