package net.shattergui.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.shattergui.ShatterGuiClient;
import net.shattergui.config.ShatterConfig;
import net.shattergui.effect.modifier.EdgeTransition;
import net.shattergui.fly.FlyOpen;
import net.shattergui.fly.FlyTarget;
import net.shattergui.platform.impl.Mc26;
import net.shattergui.shatter.ShardManager;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class FlyFramesScenario {
    private static final int FROZEN = 1_000_000_000;
    private static final float[] MOMENTS = {0.1f, 0.3f, 0.6f, 0.9f};
    private static final List<Item> SHOWN = List.of(Items.CHEST, Items.STONE, Items.DIAMOND_SWORD, Items.SHIELD,
            Items.FURNACE, Items.OAK_FENCE, Items.POTION, Items.APPLE, Items.ANVIL);

    private FlyFramesScenario() {
    }

    static void run(ClientGameTestContext context, BiConsumer<Boolean, String> check, String name) {
        ShatterConfig config = ShatterConfig.get();
        String open = config.openEffect;
        String effect = config.effect;
        config.openEffect = ShatterConfig.OPEN_NONE;
        config.effect = "glass";
        int shots = 0;
        try {
            context.runOnClient(mc -> {
                for (int i = 0; i < SHOWN.size(); i++) {
                    mc.player.getInventory().setItem(i, new ItemStack(SHOWN.get(i), i % 2 == 0 ? 1 : 12));
                    mc.player.getInventory().setItem(i + 9, new ItemStack(SHOWN.get(SHOWN.size() - 1 - i)));
                }
            });
            Map<String, Consumer<Minecraft>> screens = new TreeMap<>(Map.of(
                    "chest", mc -> MenuScreens.create(MenuType.GENERIC_9x3, mc, 77, Component.literal("Chest")),
                    "furnace", mc -> MenuScreens.create(MenuType.FURNACE, mc, 78, Component.literal("Furnace")),
                    "inventory", mc -> Mc26.setScreen(new InventoryScreen(mc.player)),
                    "pause", mc -> Mc26.setScreen(new PauseScreen(true))));
            for (Map.Entry<String, Consumer<Minecraft>> entry : screens.entrySet()) {
                context.runOnClient(mc -> entry.getValue().accept(mc));
                context.getInput().setCursorPos(3, 3);
                context.waitTicks(15);
                for (String from : List.of("block", "left", "top")) {
                    for (float moment : MOMENTS) {
                        context.runOnClient(mc -> freeze(Mc26.screen(), target(from), moment));
                        context.waitTick();
                        context.takeScreenshot(String.format(Locale.ROOT, "%s_%s_%s_%02d", name, entry.getKey(), from,
                                Math.round(moment * 100)));
                        shots++;
                    }
                }
                boolean flying = context.computeOnClient(mc -> FlyOpen.isAnimating(Mc26.screen()));
                check.accept(flying, name + ": " + entry.getKey() + " is held in the middle of the fly-in");
                context.runOnClient(mc -> {
                    FlyOpen.stop();
                    Mc26.setScreen(null);
                });
                context.waitTicks(3);
                context.runOnClient(mc -> ShardManager.clear());
                context.waitTicks(3);
            }
        } finally {
            config.openEffect = open;
            config.effect = effect;
        }
        ShatterGuiClient.LOGGER.info("[ShatterTest] {}: {} fly-in frames saved", name, shots);
    }

    private static FlyTarget target(String from) {
        if (!from.equals("block")) {
            return FlyTarget.edge(EdgeTransition.pick(from, Minecraft.getInstance().player.getRandom(), true));
        }
        Camera camera = Mc26.camera();
        return FlyTarget.point(camera.position().add(camera.forwardVector().x() * 3 + camera.leftVector().x(),
                camera.forwardVector().y() * 3 - 0.6, camera.forwardVector().z() * 3 + camera.leftVector().z()));
    }

    private static void freeze(Screen screen, FlyTarget target, float moment) {
        FlyOpen.start(screen, target, false, FROZEN);
        try {
            field("startTime").setDouble(null, field("ticks").getLong(null) - (double) moment * FROZEN);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = FlyOpen.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
