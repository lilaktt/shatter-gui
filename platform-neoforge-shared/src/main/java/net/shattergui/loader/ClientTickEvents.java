package net.shattergui.loader;

import net.minecraft.client.Minecraft;

public final class ClientTickEvents {
    public static final Listeners<EndTick> END_CLIENT_TICK = new Listeners<>();

    private ClientTickEvents() {
    }

    public interface EndTick {
        void onEndTick(Minecraft client);
    }
}
