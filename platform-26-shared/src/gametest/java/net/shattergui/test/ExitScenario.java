package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.DeathScreen;
import net.shattergui.ShatterGuiClient;
import net.shattergui.capture.CapturePool;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.config.ShatterConfig;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.shatter.Reassembly;
import net.shattergui.shatter.ShardManager;

import java.util.function.BiConsumer;

final class ExitScenario {
    private static final int MAX_WAIT_TICKS = 200;
    private static final int RESPAWN_CLOSES = 0;

    private static CloseCaptureScenario.Probe left;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext singleplayer;
    private final BiConsumer<Boolean, String> check;
    private final String name;

    private ExitScenario(ClientGameTestContext context, TestSingleplayerContext singleplayer,
                         BiConsumer<Boolean, String> check, String name) {
        this.context = context;
        this.singleplayer = singleplayer;
        this.check = check;
        this.name = name;
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext singleplayer, BiConsumer<Boolean, String> check,
                    String name, boolean gathering) {
        ShatterConfig config = ShatterConfig.get();
        config.effect = "glass";
        config.openEffect = ShatterConfig.OPEN_NONE;
        config.applyTo = ShatterConfig.APPLY_ALL;
        ExitScenario scenario = new ExitScenario(context, singleplayer, check, name);
        if (gathering) {
            scenario.leaveWhileGathering();
        } else {
            scenario.dieAndRespawn();
            scenario.leaveWithScreen();
        }
    }

    static void afterWorld(ClientGameTestContext context, BiConsumer<Boolean, String> check) {
        if (left == null) {
            return;
        }
        check.accept(left.removals == 1, "leaving the world: the open screen is closed once, got " + left.removals);
        check.accept(left.captures == 0, "leaving the world: the open screen is not captured, got " + left.captures);
        check.accept(!context.computeOnClient(mc -> ScreenCapture.busy()), "leaving the world: no capture is left waiting");
        int kept = context.computeOnClient(mc -> CapturePool.texturesWithMemory());
        check.accept(kept <= 2, "leaving the world: captures give their textures back, kept " + kept);
        ShatterGuiClient.LOGGER.info("[ShatterTest] exits: left the world, textures kept {}", kept);
        left = null;
    }

    private void expect(boolean ok, String what) {
        check.accept(ok, name + ": " + what);
    }

    private int closes() {
        return context.computeOnClient(mc -> ShatterProfiler.closeCount());
    }

    private int waves() {
        return context.computeOnClient(mc -> ShardManager.waveCount());
    }

    private boolean deathScreen() {
        return context.computeOnClient(mc -> Mc26.screen() instanceof DeathScreen);
    }

    private boolean dead() {
        return context.computeOnClient(mc -> mc.player.isDeadOrDying());
    }

    private CloseCaptureScenario.Probe open() {
        CloseCaptureScenario.Probe probe = context.computeOnClient(mc -> new CloseCaptureScenario.Probe());
        context.setScreen(() -> probe);
        context.waitTicks(4);
        return probe;
    }

    private void dieAndRespawn() {
        CloseCaptureScenario.Probe probe = open();
        int closes = closes();
        singleplayer.getServer().runCommand("kill @p");
        for (int i = 0; i < MAX_WAIT_TICKS && !(deathScreen() && dead()); i++) {
            context.waitTick();
        }
        expect(deathScreen() && dead(), "the death screen replaces the open screen");
        expect(probe.removals == 1 && probe.captures == 0, "the replaced screen is closed once and not captured, removals "
                + probe.removals + ", captures " + probe.captures);
        expect(closes() == closes && waves() == 0, "dying breaks nothing");
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(2);
        expect(deathScreen(), "a dead player keeps the death screen");
        expect(closes() == closes && waves() == 0, "closing a screen while dead breaks nothing");
        context.takeScreenshot(name + "_dead");
        context.runOnClient(mc -> mc.player.respawn());
        for (int i = 0; i < MAX_WAIT_TICKS && deathScreen(); i++) {
            context.waitTick();
        }
        context.waitTicks(2);
        context.takeScreenshot(name + "_respawned");
        expect(context.computeOnClient(mc -> Mc26.screen() == null && !mc.player.isDeadOrDying()), "respawning returns to the game");
        ShatterGuiClient.LOGGER.info("[ShatterTest] exits: respawn closes {} waves {}", closes() - closes, waves());
        expect(closes() - closes == RESPAWN_CLOSES && waves() == RESPAWN_CLOSES, "respawning breaks the death screen " + RESPAWN_CLOSES + " times, closes "
                + (closes() - closes) + ", effects " + waves());
        expect(!context.computeOnClient(mc -> ScreenCapture.busy()), "no capture is left waiting after respawning");
        context.runOnClient(mc -> ShardManager.clear());
        context.waitTicks(20);
        CloseCaptureScenario.Probe again = open();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(2);
        expect(again.captures == 1 && waves() == 1, "screens break as usual after respawning, captures " + again.captures
                + ", effects " + waves());
    }

    private void leaveWithScreen() {
        context.runOnClient(mc -> ShardManager.clear());
        context.waitTicks(5);
        left = open();
        expect(waves() == 0, "no pieces are around when the world is left");
    }

    private void leaveWhileGathering() {
        open();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(4);
        expect(waves() == 1, "pieces are in flight before the next screen opens");
        left = open();
        expect(context.computeOnClient(mc -> Reassembly.running()), "pieces gather into the screen when the world is left");
    }
}
