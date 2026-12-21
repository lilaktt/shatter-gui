package net.shattergui.compatcheck;

public final class HiddenWindow {
    public static final boolean ON = Boolean.getBoolean("shatter.compat.hidden");
    private static boolean done;

    private HiddenWindow() {
    }

    public static void apply() {
        if (!ON || done) {
            return;
        }
        done = true;
        if (Reflect.exists("org.lwjgl.glfw.GLFW")) {
            Reflect.callStatic("org.lwjgl.glfw.GLFW", "glfwHideWindow", Native.windowHandle());
        } else {
            Reflect.callStatic("org.lwjgl.sdl.SDLVideo", "SDL_HideWindow", Native.windowHandle());
        }
    }
}
