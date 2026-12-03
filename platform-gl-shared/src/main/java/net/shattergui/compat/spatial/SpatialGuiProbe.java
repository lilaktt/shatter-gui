package net.shattergui.compat.spatial;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Map;

public final class SpatialGuiProbe {
    private static final String[] MOD_IDS = {"spatial_gui", "spatial-gui"};
    private static final Map<String, String> INTERMEDIARY = Map.of(
            SpatialGuiApi.POSE_STACK, "net.minecraft.class_4587",
            SpatialGuiApi.SCREEN, "net.minecraft.class_437",
            SpatialGuiApi.TEXTURE_TARGET, "net.minecraft.class_6367");

    private static SpatialGuiApi.Api api;

    private SpatialGuiProbe() {
    }

    public static synchronized SpatialGuiApi.Api api() {
        if (api == null) {
            api = detect();
        }
        return api;
    }

    private static SpatialGuiApi.Api detect() {
        Optional<ModContainer> mod = Optional.empty();
        for (String id : MOD_IDS) {
            mod = FabricLoader.getInstance().getModContainer(id);
            if (mod.isPresent()) {
                break;
            }
        }
        if (mod.isEmpty()) {
            return SpatialGuiApi.absent();
        }
        ModContainer container = mod.get();
        String version = container.getMetadata().getVersion().getFriendlyString();
        try {
            return SpatialGuiApi.probe(version, name -> read(container, name), SpatialGuiProbe::runtimeName);
        } catch (RuntimeException e) {
            return SpatialGuiApi.unreadable(version, e);
        }
    }

    private static String runtimeName(String mojangName) {
        String intermediary = INTERMEDIARY.get(mojangName);
        if (intermediary == null) {
            return mojangName;
        }
        return FabricLoader.getInstance().getMappingResolver().mapClassName("intermediary", intermediary).replace('.', '/');
    }

    private static ClassNode read(ModContainer container, String name) {
        Optional<Path> path = container.findPath(name + ".class");
        if (path.isEmpty() || !Files.isRegularFile(path.get())) {
            return null;
        }
        try {
            ClassNode node = new ClassNode();
            new ClassReader(Files.readAllBytes(path.get())).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
            return node;
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + name, e);
        }
    }
}
