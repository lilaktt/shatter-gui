package net.shattergui.loader;

import net.neoforged.fml.FMLVersion;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.moddiscovery.ModInfo;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;

public final class Loader {
    private static final Loader INSTANCE = new Loader();

    private Loader() {
    }

    public static Loader getInstance() {
        return INSTANCE;
    }

    public boolean isModLoaded(String modId) {
        return find(modId) != null;
    }

    public Path getConfigDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    public Path getGameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    public Optional<LoadedMod> getModContainer(String modId) {
        return Optional.ofNullable(find(modId)).map(LoadedMod::new);
    }

    public Collection<LoadedMod> getAllMods() {
        return FMLLoader.getCurrent().getLoadingModList().getMods().stream().map(LoadedMod::new).toList();
    }

    public static String neoForgeVersion() {
        return FMLLoader.getCurrent().getVersionInfo().neoForgeVersion();
    }

    public static String fmlVersion() {
        return FMLVersion.getVersion();
    }

    private static ModInfo find(String modId) {
        String id = modId.replace('-', '_');
        for (ModInfo mod : FMLLoader.getCurrent().getLoadingModList().getMods()) {
            if (mod.getModId().equals(id)) {
                return mod;
            }
        }
        return null;
    }
}
