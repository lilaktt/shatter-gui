package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.shattergui.ScreenTransition;
import net.shattergui.ShatterGuiClient;
import net.shattergui.capture.CapturePool;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.config.ShatterConfig;
import net.shattergui.debug.ShatterProfiler;
import net.shattergui.fly.FlyOpen;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.shatter.ShardManager;

import java.util.function.BiConsumer;

final class CloseCaptureScenario {
    private static final int MAX_CLEAR_TICKS = 600;

    private final ClientGameTestContext context;
    private final BiConsumer<Boolean, String> check;
    private final String name;

    private CloseCaptureScenario(ClientGameTestContext context, BiConsumer<Boolean, String> check, String name) {
        this.context = context;
        this.check = check;
        this.name = name;
    }

    static final class Probe extends Screen {
        int captures;
        int capturesNotCurrent;
        int capturesAfterRemoved;
        int removals;
        int flyFrames;
        int flyFramesMovedPose;
        boolean closeWhenDrawn;
        boolean closeWhenCaptured;
        boolean failWhenNotCurrent;

        Probe() {
            super(Component.literal("Close capture probe"));
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean current = Mc26.screen() == this;
            graphics.fill(width / 4, height / 4, width * 3 / 4, height * 3 / 4, 0xFF2060C0);
            if (ScreenCapture.isExtracting()) {
                captures++;
                capturesNotCurrent += current ? 0 : 1;
                capturesAfterRemoved += removals > 0 ? 1 : 0;
                if (closeWhenCaptured) {
                    Mc26.setScreen(null);
                }
                if (failWhenNotCurrent && !current) {
                    throw new IllegalStateException("drawn after it was closed");
                }
            } else if (FlyOpen.isAnimating(this)) {
                flyFrames++;
                flyFramesMovedPose += PoseProbe.moved(graphics) ? 1 : 0;
            }
            if (closeWhenDrawn && current && !ScreenCapture.isExtracting()) {
                closeWhenDrawn = false;
                Mc26.setScreen(null);
            }
        }

        @Override
        public void removed() {
            removals++;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    static void run(ClientGameTestContext context, BiConsumer<Boolean, String> check, String name) {
        ShatterConfig config = ShatterConfig.get();
        String effect = config.effect;
        String open = config.openEffect;
        String applyTo = config.applyTo;
        CloseCaptureScenario scenario = new CloseCaptureScenario(context, check, name);
        try {
            config.effect = "glass";
            config.openEffect = ShatterConfig.OPEN_NONE;
            config.applyTo = ShatterConfig.APPLY_ALL;
            scenario.beforeClosing();
            scenario.onlyOnce();
            scenario.replaced();
            scenario.sameTick();
            scenario.whileDrawing();
            scenario.whileCaptured();
            scenario.containersOnly();
            scenario.manyTimes();
            config.openEffect = ShatterConfig.OPEN_FLY_FROM_BLOCK;
            config.effect = "fly";
            scenario.flyIn();
        } finally {
            config.effect = effect;
            config.openEffect = open;
            config.applyTo = applyTo;
            scenario.clear();
        }
        ShatterGuiClient.LOGGER.info("[ShatterTest] {}: close capture cases done", name);
    }

    private int closes() {
        return context.computeOnClient(mc -> ShatterProfiler.closeCount());
    }

    private int waves() {
        return context.computeOnClient(mc -> ShardManager.waveCount());
    }

    private void clear() {
        context.runOnClient(mc -> {
            if (Mc26.screen() != null) {
                Mc26.setScreen(null);
            }
        });
        context.waitTicks(2);
        context.runOnClient(mc -> ShardManager.clear());
        for (int i = 0; i < MAX_CLEAR_TICKS && waves() > 0; i++) {
            context.waitTick();
        }
    }

    private Probe probe() {
        return context.computeOnClient(mc -> new Probe());
    }

    private Probe open(Probe probe) {
        clear();
        context.setScreen(() -> probe);
        context.waitTicks(4);
        return probe;
    }

    private void expect(boolean ok, String what) {
        check.accept(ok, name + ": " + what);
    }

    private void beforeClosing() {
        Probe probe = probe();
        probe.failWhenNotCurrent = true;
        open(probe);
        int closes = closes();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(2);
        expect(probe.captures == 1, "a closing screen is drawn once for its pieces, got " + probe.captures);
        expect(probe.capturesNotCurrent == 0, "the screen is still the game's current screen while it is captured");
        expect(probe.capturesAfterRemoved == 0, "the screen is captured before Screen.removed()");
        expect(closes() == closes + 1 && waves() == 1, "a screen that cannot be drawn after closing still breaks");
    }

    private void onlyOnce() {
        Probe probe = open(probe());
        context.runOnClient(mc -> {
            ScreenTransition.beforeClose(probe);
            Mc26.setScreen(null);
        });
        context.waitTicks(2);
        expect(probe.captures == 1 && waves() == 1, "an early capture is used by the close, captures " + probe.captures
                + ", effects " + waves());
    }

    private void replaced() {
        Probe first = open(probe());
        Probe second = probe();
        int closes = closes();
        context.runOnClient(mc -> {
            ScreenTransition.beforeClose(first);
            Mc26.setScreen(second);
        });
        context.waitTicks(3);
        expect(closes() == closes && waves() == 0, "going to another screen breaks nothing");
        expect(context.computeOnClient(mc -> Mc26.screen() == second), "the other screen stays open");
        Probe third = probe();
        context.runOnClient(mc -> Mc26.setScreen(third));
        context.waitTicks(2);
        expect(second.captures == 0, "a screen replaced by another one is not captured");
    }

    private void sameTick() {
        clear();
        Probe probe = probe();
        context.runOnClient(mc -> {
            Mc26.setScreen(probe);
            Mc26.setScreen(null);
        });
        context.waitTicks(2);
        expect(probe.removals == 1 && context.computeOnClient(mc -> Mc26.screen() == null),
                "a screen closed in the tick it opened is closed once");
        expect(waves() <= 1 && !context.computeOnClient(mc -> ScreenCapture.busy()), "nothing is left waiting after it");
    }

    private void whileDrawing() {
        Probe probe = open(probe());
        int closes = closes();
        context.runOnClient(mc -> probe.closeWhenDrawn = true);
        context.waitTicks(4);
        expect(probe.removals == 1 && context.computeOnClient(mc -> Mc26.screen() == null),
                "a screen that closes itself while it is drawn is closed once, got " + probe.removals);
        expect(closes() == closes + 1 && waves() == 1, "a screen that closes itself while it is drawn breaks once");
    }

    private void whileCaptured() {
        Probe probe = probe();
        probe.closeWhenCaptured = true;
        open(probe);
        int closes = closes();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(2);
        expect(probe.removals == 1, "a screen that closes itself while it is captured is closed once, got " + probe.removals);
        expect(closes() == closes + 1 && waves() == 1, "and it breaks once");
    }

    private void containersOnly() {
        ShatterConfig.get().applyTo = ShatterConfig.APPLY_CONTAINERS;
        Probe probe = open(probe());
        int closes = closes();
        context.runOnClient(mc -> Mc26.setScreen(null));
        context.waitTicks(2);
        expect(probe.captures == 0 && closes() == closes, "applyTo = containers does not capture other screens");
        ShatterConfig.get().applyTo = ShatterConfig.APPLY_ALL;
    }

    private void manyTimes() {
        clear();
        for (int i = 0; i < 20; i++) {
            Probe probe = probe();
            context.runOnClient(mc -> {
                Mc26.setScreen(probe);
                ScreenTransition.beforeClose(probe);
                Mc26.setScreen(new Probe());
                Mc26.setScreen(null);
            });
            context.waitTick();
        }
        clear();
        int kept = context.computeOnClient(mc -> CapturePool.texturesWithMemory());
        expect(kept <= 2, "captures that were not used give their textures back, kept " + kept);
    }

    private void flyIn() {
        Probe probe = open(probe());
        context.waitTicks(20);
        expect(probe.flyFrames > 0, "the probe flies in");
        expect(probe.flyFramesMovedPose == 0, "the fly-in leaves GuiGraphics.pose() alone, moved in "
                + probe.flyFramesMovedPose + " of " + probe.flyFrames + " frames");
    }
}
