package net.shattergui.loader;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class NeoEvents {
    private NeoEvents() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, KeyBindingHelper::registerAll);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            Minecraft client = Minecraft.getInstance();
            for (ClientTickEvents.EndTick listener : ClientTickEvents.END_CLIENT_TICK.all()) {
                listener.onEndTick(client);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, event -> {
            for (UseBlockCallback listener : UseBlockCallback.EVENT.all()) {
                listener.interact(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, event -> {
            for (UseEntityCallback listener : UseEntityCallback.EVENT.all()) {
                listener.interact(event.getEntity(), event.getLevel(), event.getHand(), event.getTarget(), null);
            }
        });
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Init.Post.class, event -> {
            Minecraft client = Minecraft.getInstance();
            for (ScreenEvents.AfterInit listener : ScreenEvents.AFTER_INIT.all()) {
                listener.afterInit(client, event.getScreen(), event.getScreen().width, event.getScreen().height);
            }
        });
    }
}
