package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.shattergui.test.mixin.KeyboardHandlerInvoker;
import net.shattergui.test.mixin.MouseHandlerInvoker;
import org.lwjgl.glfw.GLFW;

import java.util.function.Function;

public final class TestInput {
    private static boolean synthetic;

    private final ClientGameTestContext context;

    public static boolean blocksReal() {
        return Lockstep.active() && !synthetic;
    }

    private static void synthetic(Runnable send) {
        synthetic = true;
        try {
            send.run();
        } finally {
            synthetic = false;
        }
    }

    TestInput(ClientGameTestContext context) {
        this.context = context;
    }

    private static void send(Minecraft mc, InputConstants.Key key, int action) {
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onPress(window, key.getValue(), action, 0));
        } else {
            int scancode = key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : 0;
            int code = key.getType() == InputConstants.Type.SCANCODE ? InputConstants.UNKNOWN.getValue() : key.getValue();
            synthetic(() -> mc.keyboardHandler.keyPress(window, code, scancode, action, 0));
        }
    }

    private static InputConstants.Key bound(KeyMapping mapping) {
        InputConstants.Key key = InputConstants.getKey(mapping.saveString());
        if (key == InputConstants.UNKNOWN) {
            throw new AssertionError("Key mapping " + mapping.getName() + " is not bound");
        }
        return key;
    }

    public void holdKey(InputConstants.Key key) {
        context.runOnClient(mc -> send(mc, key, GLFW.GLFW_PRESS));
    }

    public void releaseKey(InputConstants.Key key) {
        context.runOnClient(mc -> send(mc, key, GLFW.GLFW_RELEASE));
    }

    public void pressKey(InputConstants.Key key) {
        holdKey(key);
        releaseKey(key);
        context.waitTick();
    }

    public void pressKey(int key) {
        pressKey(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    public void pressKey(KeyMapping mapping) {
        pressKey(bound(mapping));
    }

    public void pressKey(Function<Options, KeyMapping> mapping) {
        InputConstants.Key key = context.computeOnClient(mc -> bound(mapping.apply(mc.options)));
        pressKey(key);
    }

    public void holdKey(int key) {
        holdKey(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    public void releaseKey(int key) {
        releaseKey(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    public void holdKeyFor(int key, int ticks) {
        holdKey(key);
        context.waitTicks(ticks);
        releaseKey(key);
    }

    public void pressMouse(int button) {
        pressKey(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public void holdMouse(int button) {
        holdKey(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public void releaseMouse(int button) {
        releaseKey(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    public void holdMouseFor(int button, int ticks) {
        holdMouse(button);
        context.waitTicks(ticks);
        releaseMouse(button);
    }

    public void typeChar(int codePoint) {
        context.runOnClient(mc -> synthetic(() -> ((KeyboardHandlerInvoker) mc.keyboardHandler)
                .shatterTest$charTyped(mc.getWindow().getWindow(), codePoint, 0)));
    }

    public void typeChars(String text) {
        context.runOnClient(mc -> synthetic(() -> text.codePoints().forEach(c -> ((KeyboardHandlerInvoker) mc.keyboardHandler)
                .shatterTest$charTyped(mc.getWindow().getWindow(), c, 0))));
    }

    public void scroll(double amount) {
        scroll(0, amount);
    }

    public void scroll(double horizontal, double vertical) {
        context.runOnClient(mc -> synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler)
                .shatterTest$onScroll(mc.getWindow().getWindow(), horizontal, vertical)));
    }

    public void setCursorPos(double x, double y) {
        context.runOnClient(mc -> synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler)
                .shatterTest$onMove(mc.getWindow().getWindow(), x, y)));
    }

    public void moveCursor(double dx, double dy) {
        context.runOnClient(mc -> synthetic(() -> ((MouseHandlerInvoker) mc.mouseHandler)
                .shatterTest$onMove(mc.getWindow().getWindow(), mc.mouseHandler.xpos() + dx, mc.mouseHandler.ypos() + dy)));
    }

    public void resizeWindow(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("window size must be positive");
        }
        context.runOnClient(mc -> WindowSize.resize(mc, width, height));
    }
}
