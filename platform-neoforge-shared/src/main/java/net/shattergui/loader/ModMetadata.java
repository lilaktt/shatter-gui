package net.shattergui.loader;

import net.neoforged.neoforgespi.language.IModInfo;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class ModMetadata {
    private final IModInfo mod;

    ModMetadata(IModInfo mod) {
        this.mod = mod;
    }

    public String getId() {
        return mod.getModId();
    }

    public String getName() {
        return mod.getDisplayName();
    }

    public String getDescription() {
        return mod.getDescription();
    }

    public ModVersion getVersion() {
        return new ModVersion(mod.getVersion().toString());
    }

    public Collection<Person> getAuthors() {
        return mod.getConfig().getConfigElement("authors").map(Object::toString)
                .map(s -> Arrays.stream(s.split(",")).map(String::trim).filter(a -> !a.isEmpty()).map(Person::new).toList())
                .orElse(List.of());
    }

    public Collection<String> getLicense() {
        String license = mod.getOwningFile().getLicense();
        return license == null || license.isBlank() ? List.of() : List.of(license);
    }

    public Contacts getContact() {
        return new Contacts(mod);
    }

    public Optional<String> getIconPath(int size) {
        return mod.getLogoFile();
    }
}
