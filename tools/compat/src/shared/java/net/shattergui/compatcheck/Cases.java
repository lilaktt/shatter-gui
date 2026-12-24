package net.shattergui.compatcheck;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class Cases {
    record Case(String id, String expected, Runnable open) {
    }

    private static final Map<Class<?>, String> NAMES = Map.ofEntries(
            Map.entry(InventoryScreen.class, "InventoryScreen"),
            Map.entry(CreativeModeInventoryScreen.class, "CreativeModeInventoryScreen"),
            Map.entry(ContainerScreen.class, "ContainerScreen"),
            Map.entry(FurnaceScreen.class, "FurnaceScreen"),
            Map.entry(CraftingScreen.class, "CraftingScreen"),
            Map.entry(EnchantmentScreen.class, "EnchantmentScreen"),
            Map.entry(AnvilScreen.class, "AnvilScreen"),
            Map.entry(MerchantScreen.class, "MerchantScreen"),
            Map.entry(PauseScreen.class, "PauseScreen"),
            Map.entry(AdvancementsScreen.class, "AdvancementsScreen"),
            Map.entry(KeyBindsScreen.class, "KeyBindsScreen"));

    private final ClientGameTestContext context;
    private final List<Case> cases = new ArrayList<>();

    private Cases(ClientGameTestContext context) {
        this.context = context;
    }

    static List<Case> vanilla(ClientGameTestContext context) {
        Cases c = new Cases(context);
        c.add("inventory", "InventoryScreen", c::inventory);
        c.add("creative", "CreativeModeInventoryScreen", () -> {
            Player.command("gamemode creative @p");
            context.waitTicks(15);
            c.inventory();
        });
        c.add("chest", "ContainerScreen", () -> Player.useBlock("minecraft:chest[facing=north]{Items:[{Slot:3b,id:\"minecraft:diamond\",count:7},"
                + "{Slot:13b,id:\"minecraft:bread\",count:12}]}"));
        c.add("furnace", "FurnaceScreen", () -> Player.useBlock("minecraft:furnace[facing=north]"));
        c.add("crafting", "CraftingScreen", () -> Player.useBlock("minecraft:crafting_table"));
        c.add("enchanting", "EnchantmentScreen", () -> Player.useBlock("minecraft:enchanting_table"));
        c.add("anvil", "AnvilScreen", () -> Player.useBlock("minecraft:anvil"));
        c.add("merchant", "MerchantScreen", () -> {
            Player.summon("minecraft:villager", "{NoAI:1b,VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"},"
                    + "Offers:{Recipes:[{buy:{id:\"minecraft:emerald\",count:1},sell:{id:\"minecraft:bread\",count:4},maxUses:99},"
                    + "{buy:{id:\"minecraft:wheat\",count:20},sell:{id:\"minecraft:emerald\",count:1},maxUses:99}]}}");
            Player.use();
        });
        c.add("pause", "PauseScreen", Player::escape);
        c.add("advancements", "Advancements", () -> context.getInput().pressKey(options -> options.keyAdvancements));
        c.add("keybinds", "KeyBinds", () -> c.show(() -> Native.keyBinds(Minecraft.getInstance())));
        return c.cases;
    }

    static List<Case> modded(ClientGameTestContext context) {
        Cases c = new Cases(context);
        if (Reflect.exists("mezz.jei.api.IModPlugin") || Reflect.exists("me.shedaniel.rei.api.client.REIRuntime")
                || Reflect.exists("dev.emi.emi.api.EmiPlugin")) {
            c.add("recipes", "", () -> {
                c.inventory();
                c.settle();
                Player.hover("minecraft:crafting_table");
                context.getInput().pressKey(InputConstants.KEY_R);
                context.waitTicks(5);
                if (context.computeOnClient(mc -> Native.screen() instanceof InventoryScreen)) {
                    throw new IllegalStateException("the recipe key did not open a recipe screen");
                }
            });
        }
        if (Reflect.exists("com.misterpemodder.shulkerboxtooltip.ShulkerBoxTooltip")) {
            c.add("shulker_tooltip", "InventoryScreen", () -> {
                c.inventory();
                c.settle();
                Player.hover("minecraft:shulker_box");
            });
        }
        if (Reflect.exists("xaero.map.gui.GuiMap")) {
            c.add("xaero_world_map", "GuiMap", () -> Player.key("gui.xaero_open_map"));
        }
        if (Reflect.exists("xaero.hud.minimap.BuiltInHudModules")) {
            c.add("xaero_minimap_settings", "", () -> Player.key("gui.xaero_minimap_settings"));
            c.add("xaero_waypoints", "", () -> Player.key("gui.xaero_waypoints_key"));
        }
        if (Reflect.exists("journeymap.client.ui.fullscreen.Fullscreen")) {
            c.add("journeymap_fullscreen", "Fullscreen", () -> {
                Player.key("key.journeymap.map_toggle_alt");
                context.waitTicks(5);
                if (context.computeOnClient(mc -> Native.screen() != null && Native.screen().getClass().getSimpleName().equals("AboutScreen"))) {
                    context.runOnClient(mc -> Native.setScreen(null));
                    context.waitTicks(5);
                    Player.key("key.journeymap.map_toggle_alt");
                }
            });
        }
        if (Reflect.exists("com.terraformersmc.modmenu.gui.ModsScreen")) {
            c.add("modmenu", "ModsScreen", () -> c.show(() -> (Screen) Reflect.create("com.terraformersmc.modmenu.gui.ModsScreen", (Object) null)));
        }
        if (Reflect.exists("dev.isxander.yacl3.api.YetAnotherConfigLib")) {
            c.add("yacl_config", "YACL", () -> c.show(Cases::yacl));
        }
        if (Reflect.exists("me.shedaniel.clothconfig2.api.ConfigBuilder")) {
            c.add("cloth_config", "Cloth", () -> c.show(Cases::cloth));
        }
        if (Player.hasItem("sophisticatedbackpacks:backpack")) {
            c.add("backpack", "Backpack", () -> c.useItem("sophisticatedbackpacks:backpack"));
        }
        if (Player.hasItem("farmersdelight:cooking_pot")) {
            c.add("cooking_pot", "CookingPot", () -> Player.useBlock("farmersdelight:cooking_pot"));
        }
        if (Player.hasItem("create:schematicannon")) {
            c.add("create_schematicannon", "Schematicannon", () -> Player.useBlock("create:schematicannon"));
            c.add("create_schematic_table", "SchematicTable", () -> Player.useBlock("create:schematic_table"));
            c.add("create_toolbox", "Toolbox", () -> Player.useBlock("create:brown_toolbox"));
            c.add("create_filter", "Filter", () -> c.useItem("create:filter"));
            c.add("create_ponder", "Ponder", () -> {
                Player.hold("create:cogwheel");
                context.waitTicks(5);
                c.show(() -> (Screen) Reflect.callStatic(Reflect.exists("net.createmod.ponder.foundation.ui.PonderUI")
                                ? "net.createmod.ponder.foundation.ui.PonderUI"
                                : "com.zurrtum.create.client.ponder.foundation.ui.PonderUI", "of",
                        Minecraft.getInstance().player.getMainHandItem()));
                context.waitTicks(20);
            });
        }
        if (Player.hasItem("ae2:inscriber")) {
            c.add("ae2_inscriber", "Inscriber", () -> Player.useBlock("ae2:inscriber"));
            c.add("ae2_crafting_terminal", "Term", () -> {
                Player.block(0, 0, 3, "ae2:creative_energy_cell");
                context.waitTicks(5);
                Player.hold("ae2:crafting_terminal");
                Player.lookAt(0, 0.5, 2.5);
                Player.use();
                context.waitTicks(40);
                Player.hold("minecraft:air");
                Player.use();
            });
        }
        return c.cases;
    }

    static Optional<String> vanillaName(Screen screen) {
        return NAMES.entrySet().stream().filter(e -> e.getKey() == screen.getClass()).map(Map.Entry::getValue).findFirst();
    }

    private void add(String id, String expected, Runnable open) {
        cases.add(new Case(id, expected, open));
    }

    private void inventory() {
        context.getInput().pressKey(options -> options.keyInventory);
    }

    private void useItem(String id) {
        Player.look(0, -50);
        Player.hold(id);
        Player.use();
    }

    private void settle() {
        context.waitTicks(30);
    }

    private void show(Supplier<Screen> screen) {
        context.setScreen(screen);
        context.waitTick();
    }

    private static Screen yacl() {
        Component text = Component.literal("Compat");
        boolean[] value = {true};
        Object option = Reflect.callStatic("dev.isxander.yacl3.api.Option", "createBuilder");
        Reflect.call(option, "name", text);
        Reflect.call(option, "binding", true, (Supplier<Boolean>) () -> value[0], (Consumer<Boolean>) v -> value[0] = v);
        Function<Object, Object> controller = o -> Reflect.callStatic("dev.isxander.yacl3.api.controller.TickBoxControllerBuilder", "create", o);
        Reflect.call(option, "controller", controller);
        Object category = Reflect.callStatic("dev.isxander.yacl3.api.ConfigCategory", "createBuilder");
        Reflect.call(category, "name", text);
        Reflect.call(category, "option", Reflect.call(option, "build"));
        Object builder = Reflect.callStatic("dev.isxander.yacl3.api.YetAnotherConfigLib", "createBuilder");
        Reflect.call(builder, "title", text);
        Reflect.call(builder, "category", Reflect.call(category, "build"));
        return (Screen) Reflect.call(Reflect.call(builder, "build"), "generateScreen", (Object) null);
    }

    private static Screen cloth() {
        Component text = Component.literal("Compat");
        Object builder = Reflect.callStatic("me.shedaniel.clothconfig2.api.ConfigBuilder", "create");
        Reflect.call(builder, "setTitle", text);
        Object category = Reflect.call(builder, "getOrCreateCategory", text);
        Object entries = Reflect.call(builder, "entryBuilder");
        for (String name : List.of("First option", "Second option", "Third option")) {
            Object field = Reflect.call(entries, "startStrField", Component.literal(name), "value");
            Reflect.call(category, "addEntry", Reflect.call(field, "build"));
        }
        return (Screen) Reflect.call(builder, "build");
    }
}
