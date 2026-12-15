package net.shattergui.loader;

import net.neoforged.neoforgespi.language.IModInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public final class LoadedMod {
    private final IModInfo mod;

    LoadedMod(IModInfo mod) {
        this.mod = mod;
    }

    public ModMetadata getMetadata() {
        return new ModMetadata(mod);
    }

    public Optional<Path> findPath(String file) {
        try {
            Path path = mod.getOwningFile().getFile().findResource(file.startsWith("/") ? file.substring(1) : file);
            return Files.exists(path) ? Optional.of(path) : Optional.empty();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    public ModOrigin getOrigin() {
        return new ModOrigin(mod.getOwningFile().getFile().getFilePath());
    }
}
