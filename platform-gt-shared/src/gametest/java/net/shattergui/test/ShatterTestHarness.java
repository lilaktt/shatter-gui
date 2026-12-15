package net.shattergui.test;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.shattergui.ShatterMod;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.test.gt.ClientGameTestContext;
import net.shattergui.test.gt.Lockstep;

public final class ShatterTestHarness implements ClientModInitializer {
    private static boolean started;
    private static volatile boolean failed;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("shatter.test")) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (started || McTest.overlay(client) != null) {
                return;
            }
            if (Mc26.screen() instanceof AccessibilityOnboardingScreen) {
                client.options.onboardAccessibility = false;
                Mc26.setScreen(new TitleScreen(false));
            } else if (Mc26.screen() instanceof TitleScreen) {
                started = true;
                quietOptions(client);
                start(client);
            }
        });
    }

    private static void quietOptions(Minecraft mc) {
        mc.options.pauseOnLostFocus = false;
        mc.options.onboardAccessibility = false;
        mc.options.tutorialStep = TutorialSteps.NONE;
        mc.options.narrator().set(NarratorStatus.OFF);
        mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
        mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(0.0);
        mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        mc.options.renderDistance().set(5);
    }

    private static void start(Minecraft client) {
        Thread thread = new Thread(() -> {
            try {
                new ShatterClientGameTest().runTest(new ClientGameTestContext());
            } catch (Throwable t) {
                failed = true;
                ShatterMod.LOGGER.error("[ShatterTest] the game test failed", t);
            } finally {
                Lockstep.stop();
                client.execute(client::stop);
            }
        }, "Shatter GUI game test");
        thread.setDaemon(true);
        Lockstep.start(thread);
        thread.start();
        Thread watchdog = new Thread(() -> {
            try {
                thread.join(Long.getLong("shatter.test.timeoutMinutes", 90) * 60_000);
            } catch (InterruptedException ignored) {
                return;
            }
            if (thread.isAlive()) {
                failed = true;
                ShatterMod.LOGGER.error("[ShatterTest] timed out, stopping the game");
                Lockstep.stop();
                client.execute(client::stop);
            }
        }, "Shatter GUI game test watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    public static boolean failed() {
        return failed;
    }
}
