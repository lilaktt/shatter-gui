package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.shattergui.test.mixin.KeyboardHandlerInvoker;
import net.shattergui.test.mixin.MouseHandlerInvoker;
import org.lwjgl.glfw.GLFW;

final class InputDriver {
    private InputDriver() {
    }

    static void key(Minecraft mc, InputConstants.Key key, boolean press) {
        long window = mc.getWindow().getWindow();
        int action = press ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE;
        if (key.getType() == InputConstants.Type.MOUSE) {
            ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onPress(window, key.getValue(), action, 0);
        } else {
            int scancode = key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : 0;
            int code = key.getType() == InputConstants.Type.SCANCODE ? InputConstants.UNKNOWN.getValue() : key.getValue();
            mc.keyboardHandler.keyPress(window, code, scancode, action, 0);
        }
    }

    static void typeChar(Minecraft mc, int codePoint) {
        ((KeyboardHandlerInvoker) mc.keyboardHandler).shatterTest$charTyped(mc.getWindow().getWindow(), codePoint, 0);
    }

    static void scroll(Minecraft mc, double horizontal, double vertical) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onScroll(mc.getWindow().getWindow(), horizontal, vertical);
    }

    static void move(Minecraft mc, double x, double y) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onMove(mc.getWindow().getWindow(), x, y);
    }
}
