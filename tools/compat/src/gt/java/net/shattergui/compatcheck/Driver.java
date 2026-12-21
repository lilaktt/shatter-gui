package net.shattergui.compatcheck;

import net.minecraft.client.Minecraft;
import net.shattergui.test.gt.ClientGameTestContext;
import net.shattergui.test.gt.Lockstep;

public final class Driver {
    private Driver() {
    }

    public static void everyFrame(Minecraft mc) {
        CompatHarness.frame(mc);
    }

    static void freeRun(ClientGameTestContext context) {
        Lockstep.stop();
    }

    static void pass(ClientGameTestContext context, int ticks) {
        try {
            Thread.sleep(ticks * 50L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    static void onClient(ClientGameTestContext context, Runnable action) {
        Minecraft.getInstance().submit(action).join();
    }
}
