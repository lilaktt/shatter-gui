package net.shattergui.loader;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Listeners<T> {
    private final List<T> listeners = new CopyOnWriteArrayList<>();

    public void register(T listener) {
        listeners.add(listener);
    }

    List<T> all() {
        return listeners;
    }
}
