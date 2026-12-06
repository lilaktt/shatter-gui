package net.shattergui.loader;

public final class ModVersion {
    private final String version;

    ModVersion(String version) {
        this.version = version;
    }

    public String getFriendlyString() {
        return version;
    }

    @Override
    public String toString() {
        return version;
    }
}
