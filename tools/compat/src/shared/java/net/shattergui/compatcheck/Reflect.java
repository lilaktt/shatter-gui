package net.shattergui.compatcheck;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

final class Reflect {
    private static final Map<Class<?>, Class<?>> BOXES = new HashMap<>(Map.of(boolean.class, Boolean.class, int.class,
            Integer.class, float.class, Float.class, double.class, Double.class, long.class, Long.class));

    private Reflect() {
    }

    static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean exists(String name) {
        try {
            Class.forName(name, false, Reflect.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    static boolean has(Class<?> type, String method) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(method)) {
                    return true;
                }
            }
        }
        return false;
    }

    static Object field(Object owner, String name) {
        try {
            return find(owner, name).get(owner);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object owner, String name, Object value) {
        try {
            find(owner, name).set(owner, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field find(Object owner, String name) {
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                continue;
            }
        }
        throw new IllegalStateException("no field " + name + " on " + owner.getClass().getName());
    }

    static Object call(Object owner, String name, Object... args) {
        return invoke(owner.getClass(), owner, name, args);
    }

    static Object callStatic(String type, String name, Object... args) {
        return invoke(type(type), null, name, args);
    }

    static Object create(String type, Object... args) {
        for (Constructor<?> c : type(type).getDeclaredConstructors()) {
            if (fits(c.getParameterTypes(), args)) {
                try {
                    c.setAccessible(true);
                    return c.newInstance(args);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no constructor of " + type + " for " + args.length + " arguments");
    }

    private static Object invoke(Class<?> type, Object owner, String name, Object[] args) {
        Method found = find(type, name, args);
        if (found == null) {
            throw new IllegalStateException("no method " + name + "/" + args.length + " on " + type.getName());
        }
        try {
            found.setAccessible(true);
            return found.invoke(owner, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Method find(Class<?> type, String name, Object[] args) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && fits(m.getParameterTypes(), args)) {
                    return m;
                }
            }
            for (Class<?> i : c.getInterfaces()) {
                Method m = find(i, name, args);
                if (m != null) {
                    return m;
                }
            }
        }
        return null;
    }

    private static boolean fits(Class<?>[] types, Object[] args) {
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < types.length; i++) {
            Class<?> t = BOXES.getOrDefault(types[i], types[i]);
            if (args[i] != null && !t.isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }
}
