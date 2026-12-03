package net.shattergui.platform.impl;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public final class SoundAliases {
    private static final Map<String, String> ALIASES = Map.of(
            "minecraft:block.copper_bulb.turn_off", "minecraft:block.stone_button.click_off");

    private SoundAliases() {
    }

    public static String of(String id) {
        if (id == null) {
            return null;
        }
        String full = id.indexOf(':') < 0 ? "minecraft:" + id : id;
        return ALIASES.getOrDefault(full, id);
    }

    public static ResourceLocation of(ResourceLocation id) {
        String alias = ALIASES.get(id.toString());
        return alias == null ? id : new ResourceLocation(alias);
    }
}
