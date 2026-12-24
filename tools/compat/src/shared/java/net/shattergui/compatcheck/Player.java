package net.shattergui.compatcheck;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.shattergui.capture.ScreenCapture;
import net.shattergui.shatter.ImageRect;

import java.util.Locale;

final class Player {
    private static ClientGameTestContext context;
    private static TestSingleplayerContext world;
    private static BlockPos feet;

    private Player() {
    }

    static void setUp(ClientGameTestContext testContext, TestSingleplayerContext testWorld) {
        context = testContext;
        world = testWorld;
        context.waitTicks(60);
        feet = context.computeOnClient(mc -> mc.player.blockPosition());
        command("time set 6000");
        command("weather clear");
        command("gamemode survival @p");
        command("recipe give @p *");
        command("advancement grant @p everything");
        for (String item : new String[]{"crafting_table 3", "diamond_pickaxe", "oak_planks 32", "bread 16",
                "shulker_box[container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},{slot:4,item:{id:\"minecraft:apple\",count:9}}]]"}) {
            command("give @p minecraft:" + item);
        }
        for (int slot = 0; slot < 5; slot++) {
            command("item replace entity @p hotbar." + (8 - slot) + " from entity @p hotbar." + slot);
        }
        command("item replace entity @p weapon.mainhand with minecraft:air");
        context.waitTicks(100);
        context.runOnClient(Native::clearToasts);
        context.waitTicks(10);
    }

    static void command(String text) {
        world.getServer().runCommand(text);
    }

    static void look(double yaw, double pitch) {
        command(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 %.2f %.2f", feet.getX(), feet.getY(), feet.getZ(), yaw, pitch));
        context.waitTicks(4);
    }

    static void lookAt(double dx, double dy, double dz) {
        double eye = context.computeOnClient(mc -> (double) mc.player.getEyeHeight());
        look(Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy - eye, Math.hypot(dx, dz))));
    }

    static void hold(String item) {
        command("item replace entity @p weapon.mainhand with " + item);
        context.waitTicks(3);
    }

    static void block(int dx, int dy, int dz, String state) {
        command(String.format(Locale.ROOT, "setblock %d %d %d %s", feet.getX() + dx, feet.getY() + dy, feet.getZ() + dz, state));
    }

    static void clearFront() {
        command(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", feet.getX() - 2, feet.getY(), feet.getZ() + 1,
                feet.getX() + 2, feet.getY() + 2, feet.getZ() + 4));
        command("tp @e[type=!minecraft:player] ~ -300 ~");
        command("kill @e[type=!minecraft:player]");
        command("item replace entity @p weapon.mainhand with minecraft:air");
        context.waitTicks(3);
    }

    static void useBlock(String state) {
        block(0, 0, 2, state);
        context.waitTicks(4);
        lookAt(0, 0.4, 2);
        use();
    }

    static void use() {
        context.getInput().pressKey(options -> options.keyUse);
    }

    static void summon(String entity, String nbt) {
        command(String.format(Locale.ROOT, "summon %s %d.5 %d %d.5 %s", entity, feet.getX(), feet.getY(), feet.getZ() + 2, nbt));
        context.waitTicks(6);
        lookAt(0, 1.3, 2);
    }

    static boolean hasItem(String id) {
        return context.computeOnClient(mc -> BuiltInRegistries.ITEM.keySet().stream().anyMatch(k -> k.toString().equals(id)));
    }

    static void key(String mapping) {
        KeyMapping found = context.computeOnClient(mc -> {
            for (KeyMapping k : mc.options.keyMappings) {
                if (k.getName().equals(mapping)) {
                    return k;
                }
            }
            return null;
        });
        if (found == null || found.isUnbound()) {
            throw new IllegalStateException("key mapping " + mapping + (found == null ? " does not exist" : " is not bound"));
        }
        context.getInput().pressKey(found);
    }

    static void escape() {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    }

    static void hover(String item) {
        int[] at = context.computeOnClient(mc -> slotCentre(mc, item));
        if (at == null) {
            throw new IllegalStateException("no slot with " + item);
        }
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
    }

    private static int[] slotCentre(Minecraft mc, String item) {
        Screen screen = Native.screen();
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            return null;
        }
        ImageRect panel = ScreenCapture.guiBounds(screen);
        double left = panel.x0() * screen.width;
        double top = panel.y0() * screen.height;
        double scale = mc.getWindow().getGuiScale();
        for (Slot slot : container.getMenu().slots) {
            if (BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString().equals(item)) {
                return new int[]{(int) ((left + slot.x + 8) * scale), (int) ((top + slot.y + 8) * scale)};
            }
        }
        return null;
    }

    static double walk() {
        double before = context.computeOnClient(mc -> mc.player.getZ());
        context.getInput().holdKeyFor(InputConstants.KEY_S, 5);
        double after = context.computeOnClient(mc -> mc.player.getZ());
        return Math.abs(after - before);
    }
}
