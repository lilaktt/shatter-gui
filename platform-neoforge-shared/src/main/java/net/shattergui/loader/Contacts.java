package net.shattergui.loader;

import net.neoforged.neoforgespi.language.IModInfo;

import java.util.Optional;

public final class Contacts {
    private final IModInfo mod;

    Contacts(IModInfo mod) {
        this.mod = mod;
    }

    public Optional<String> get(String kind) {
        Object declared = mod.getModProperties().get(kind);
        if (declared != null && !declared.toString().isBlank()) {
            return Optional.of(declared.toString());
        }
        return switch (kind) {
            case "homepage" -> mod.getModURL().map(Object::toString);
            case "issues" -> mod.getOwningFile().getConfig().getConfigElement("issueTrackerURL").map(Object::toString);
            default -> Optional.empty();
        };
    }
}
