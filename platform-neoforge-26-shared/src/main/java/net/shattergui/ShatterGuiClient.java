package net.shattergui;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.shattergui.config.ScreenCatalog;
import net.shattergui.config.ShatterConfig;
import net.shattergui.config.screen.PreviewRunner;
import net.shattergui.config.screen.ShatterConfigScreen;
import net.shattergui.custom.CustomEffects;
import net.shattergui.fly.FlyController;
import net.shattergui.fly.FlyOpen;
import net.shattergui.fly.OpenAssemble;
import net.shattergui.loader.ClientTickEvents;
import net.shattergui.loader.LevelRenderContext;
import net.shattergui.loader.Loader;
import net.shattergui.loader.NeoEvents;
import net.shattergui.render.ShardRenderTypes;
import net.shattergui.render.ShardRenderer;
import net.shattergui.shatter.EffectClock;
import net.shattergui.shatter.ShardManager;
import org.slf4j.Logger;

@Mod(value = ShatterMod.MOD_ID, dist = Dist.CLIENT)
public final class ShatterGuiClient {
    public static final String MOD_ID = ShatterMod.MOD_ID;
    public static final Logger LOGGER = ShatterMod.LOGGER;

    public ShatterGuiClient(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        net.shattergui.debug.WarningLog.install();
        LOGGER.info("Shatter GUI for Minecraft {} on NeoForge {} (FancyModLoader {}), build {}",
                net.shattergui.BuildInfo.minecraft(), Loader.neoForgeVersion(), Loader.fmlVersion(),
                net.shattergui.BuildInfo.describe());
        ShatterConfig.load();
        net.shattergui.compat.spatial.SpatialGuiCompat.logStatus();
        ScreenCatalog.load();
        CustomEffects.init();
        modBus.addListener(AddClientReloadListenersEvent.class, event -> event.addListener(
                Identifier.fromNamespaceAndPath(MOD_ID, "custom_effects"),
                (ResourceManagerReloadListener) CustomEffects::reload));
        ShardRenderTypes.init();
        NeoEvents.register(modBus);
        ModKeys.register();
        FlyController.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ShatterKeys.tick(client);
            boolean effects = EffectClock.tickAllowed();
            if (effects) {
                EffectClock.tick();
                FlyOpen.tick();
            }
            PreviewRunner.tick();
            if (effects) {
                ShardManager.tick();
                OpenAssemble.tick();
            }
        });
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, event -> ShardRenderer.submit(
                new LevelRenderContext(event.getLevelRenderState(), event.getSubmitNodeCollector(), event.getPoseStack())));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ShatterConfigScreen(parent));
    }
}
