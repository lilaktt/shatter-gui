package net.shattergui.loader;

import java.nio.file.Path;
import java.util.List;

public final class ModOrigin {
    public enum Kind {
        PATH, NESTED, UNKNOWN
    }

    private final Path path;

    ModOrigin(Path path) {
        this.path = path;
    }

    public Kind getKind() {
        return path == null ? Kind.UNKNOWN : Kind.PATH;
    }

    public List<Path> getPaths() {
        return path == null ? List.of() : List.of(path);
    }

    @Override
    public String toString() {
        return path == null ? "unknown" : path.toString();
    }
}
