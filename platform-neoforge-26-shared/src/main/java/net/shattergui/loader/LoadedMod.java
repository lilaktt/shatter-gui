package net.shattergui.loader;

import net.neoforged.neoforgespi.language.IModInfo;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class LoadedMod {
    private static final Map<Path, FileSystem> JARS = new ConcurrentHashMap<>();

    private final IModInfo mod;

    LoadedMod(IModInfo mod) {
        this.mod = mod;
    }

    public ModMetadata getMetadata() {
        return new ModMetadata(mod);
    }

    public Optional<Path> findPath(String file) {
        String relative = file.startsWith("/") ? file.substring(1) : file;
        try {
            for (Path root : mod.getOwningFile().getFile().getContents().getContentRoots()) {
                Path path = Files.isDirectory(root) ? root.resolve(relative) : jar(root).getPath(relative);
                if (Files.exists(path)) {
                    return Optional.of(path);
                }
            }
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    public ModOrigin getOrigin() {
        return new ModOrigin(mod.getOwningFile().getFile().getFilePath());
    }

    private static FileSystem jar(Path path) throws IOException {
        FileSystem open = JARS.get(path);
        if (open != null) {
            return open;
        }
        synchronized (JARS) {
            open = JARS.get(path);
            if (open == null) {
                open = FileSystems.newFileSystem(path);
                JARS.put(path, open);
            }
            return open;
        }
    }
}
