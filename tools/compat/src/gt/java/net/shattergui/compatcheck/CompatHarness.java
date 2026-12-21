package net.shattergui.compatcheck;

import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.sounds.SoundSource;
import net.shattergui.test.gt.ClientGameTestContext;
import net.shattergui.test.gt.Lockstep;

public final class CompatHarness {
    private static boolean started;
    private static int titleFrames;

    private CompatHarness() {
    }

    static void frame(Minecraft client) {
        if (started || Native.overlay(client) != null) {
            return;
        }
        if (Native.screen() instanceof AccessibilityOnboardingScreen) {
            client.options.onboardAccessibility = false;
            Native.setScreen(new TitleScreen(false));
            return;
        }
        if (Native.screen() != null && ++titleFrames > 100) {
            if (!(Native.screen() instanceof TitleScreen)) {
                Results.LOGGER.warn("[Compat] another screen instead of the title screen: {}", Native.screen().getClass().getName());
                Native.setScreen(new TitleScreen(false));
                titleFrames = 0;
                return;
            }
            started = true;
            client.options.pauseOnLostFocus = false;
            client.options.onboardAccessibility = false;
            client.options.tutorialStep = TutorialSteps.NONE;
            client.options.narrator().set(NarratorStatus.OFF);
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            client.options.renderDistance().set(5);
            start(client);
        }
    }

    private static void start(Minecraft client) {
        Thread thread = new Thread(() -> {
            try {
                new CompatRun().runTest(new ClientGameTestContext());
            } catch (Throwable t) {
                Results.LOGGER.error("[Compat] the run stopped", t);
            } finally {
                Lockstep.stop();
                client.execute(client::stop);
            }
        }, "Shatter GUI compat run");
        thread.setDaemon(true);
        Lockstep.start(thread);
        thread.start();
    }
}
