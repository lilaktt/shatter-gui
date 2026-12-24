package net.shattergui.promo;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.shattergui.ShatterMod;

public final class PromoMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (!Promo.enabled()) {
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                new Director().run();
                ShatterMod.LOGGER.info("[ShatterPromo] done");
            } catch (Throwable t) {
                ShatterMod.LOGGER.error("[ShatterPromo] failed", t);
            } finally {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(mc::stop);
            }
        }, "Shatter GUI promo director");
        thread.setDaemon(true);
        thread.start();
    }
}
