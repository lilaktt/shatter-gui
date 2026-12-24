package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.shattergui.ShatterGuiClient;
import net.shattergui.capture.CapturePool;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.config.ShatterConfig;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.shatter.Reassembly;
import net.shattergui.shatter.ShardManager;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.function.BiConsumer;

final class ExitScenario {
    private static final int MAX_WAIT_TICKS = 200;
    private static final int RESPAWN_CLOSES = 0;
    private static final int STOP_TIMEOUT_TICKS = 20 * 120;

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
                    String name) {
        configure();
        ExitScenario scenario = new ExitScenario(context, singleplayer, check, name);
        scenario.dieAndRespawn();
        scenario.leaveWithScreen();
    }

    static void otherWorlds(ClientGameTestContext context, BiConsumer<Boolean, String> check) {
        Set<String> chosen = Set.of(System.getProperty("shatter.test.only", "").trim().split(","));
        if (chosen.contains("exitgather")) {
            configure();
            try (TestSingleplayerContext world = context.worldBuilder().create()) {
                context.waitTicks(20);
                new ExitScenario(context, world, check, "exit_gather").gather();
            }
            context.waitTicks(5);
            afterWorld(context, check);
        }
        if (chosen.contains("exitkick")) {
            configure();
            new ExitScenario(context, context.worldBuilder().create(), check, "exit_kick_gather").kick(true);
            new ExitScenario(context, context.worldBuilder().create(), check, "exit_kick_pieces").kick(false);
        }
    }

    private static void configure() {
        ShatterConfig config = ShatterConfig.get();
        config.effect = "glass";
        config.openEffect = ShatterConfig.OPEN_NONE;
        config.applyTo = ShatterConfig.APPLY_ALL;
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

    private void breakScreen() {
        open();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(4);
        expect(waves() == 1, "pieces are in flight before the world is left");
    }

    private void gather() {
        breakScreen();
        left = open();
        expect(gathering(), "pieces gather into the screen when the world is left");
    }

    private boolean gathering() {
        return context.computeOnClient(mc -> Reassembly.running());
    }

    private boolean disconnected() {
        return context.computeOnClient(mc -> Mc26.screen() instanceof DisconnectedScreen);
    }

    private void kick(boolean gathering) {
        context.waitTicks(20);
        if (gathering) {
            gather();
        } else {
            breakScreen();
        }
        IntegratedServer server = context.computeOnClient(mc -> mc.getSingleplayerServer());
        context.runOnClient(ExitScenario::playAsOnRemoteServer);
        singleplayer.getServer().runOnServer(s -> s.getPlayerList().getPlayers().get(0).connection
                .disconnect(Component.literal("Kicked by the game test")));
        boolean before = false;
        for (int i = 0; i < MAX_WAIT_TICKS && !disconnected(); i++) {
            before = gathering ? gathering() : waves() == 1;
            context.waitTick();
        }
        expect(before, gathering ? "the kick arrives while the pieces gather" : "the kick arrives while the pieces fly");
        expect(disconnected(), "the kicked player sees the reason");
        expect(context.computeOnClient(mc -> mc.level == null && mc.player == null), "the world is left completely");
        context.takeScreenshot(name);
        context.waitTicks(5);
        expect(waves() == 0 && !gathering(), "the pieces are gone, effects " + waves());
        if (gathering) {
            afterWorld(context, check);
        }
        context.waitFor(mc -> server.isShutdown(), STOP_TIMEOUT_TICKS);
        context.setScreen(TitleScreen::new);
        context.waitTicks(5);
        ShatterGuiClient.LOGGER.info("[ShatterTest] {}: kicked, pieces around before it {}", name, before);
    }

    private static void playAsOnRemoteServer(Minecraft mc) {
        try {
            set(mc, "singleplayerServer", null);
            set(mc, "isLocalServer", false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Minecraft mc, String name, Object value) throws ReflectiveOperationException {
        Field field = Minecraft.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(mc, value);
    }
}
