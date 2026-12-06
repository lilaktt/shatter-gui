package net.shattergui.test;

import com.google.gson.JsonObject;
import net.shattergui.loader.ModMetadata;

final class NeoLinks {
    private NeoLinks() {
    }

    static JsonObject declared(ModMetadata meta) {
        JsonObject links = new JsonObject();
        meta.getContact().get("modrinth").ifPresent(url -> links.addProperty("modmenu.modrinth", url));
        meta.getContact().get("curseforge").ifPresent(url -> links.addProperty("modmenu.curseforge", url));
        return links;
    }
}
