package net.shattergui;

import java.util.List;
import java.util.NoSuchElementException;

public final class Lists {
    private Lists() {
    }

    public static <T> T last(List<T> list) {
        if (list.isEmpty()) {
            throw new NoSuchElementException();
        }
        return list.get(list.size() - 1);
    }
}
