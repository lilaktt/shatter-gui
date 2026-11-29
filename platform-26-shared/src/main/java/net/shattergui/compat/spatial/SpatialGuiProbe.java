package net.shattergui.compat.spatial;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class SpatialGuiProbe {
    private static final String[] MOD_IDS = {"spatial_gui", "spatial-gui"};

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
            return SpatialGuiApi.probe(version, name -> read(container, name), UnaryOperator.identity());
        } catch (RuntimeException e) {
            return SpatialGuiApi.unreadable(version, e);
        }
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
