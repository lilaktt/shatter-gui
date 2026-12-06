package net.shattergui.loader;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.loading.LoadingModList;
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
        return LoadingModList.get().getMods().stream().map(LoadedMod::new).toList();
    }

    public static String neoForgeVersion() {
        return FMLLoader.versionInfo().neoForgeVersion();
    }

    public static String fmlVersion() {
        return FMLLoader.versionInfo().fmlVersion();
    }

    private static ModInfo find(String modId) {
        String id = modId.replace('-', '_');
        for (ModInfo mod : LoadingModList.get().getMods()) {
            if (mod.getModId().equals(id)) {
                return mod;
            }
        }
        return null;
    }
}
