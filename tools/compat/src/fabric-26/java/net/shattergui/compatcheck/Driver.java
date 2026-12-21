package net.shattergui.compatcheck;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

public final class Driver {
    private Driver() {
    }

    public static void everyFrame(Minecraft mc) {
    }

    static void freeRun(ClientGameTestContext context) {
    }

    static void pass(ClientGameTestContext context, int ticks) {
        context.waitTicks(ticks);
    }

    static void onClient(ClientGameTestContext context, Runnable action) {
        context.runOnClient(mc -> action.run());
    }
}
