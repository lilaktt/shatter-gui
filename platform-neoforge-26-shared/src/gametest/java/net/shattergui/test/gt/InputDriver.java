package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.shattergui.test.mixin.KeyboardHandlerInvoker;
import net.shattergui.test.mixin.MouseHandlerInvoker;
import org.lwjgl.glfw.GLFW;

final class InputDriver {
    private InputDriver() {
    }

    static void key(Minecraft mc, InputConstants.Key key, boolean press) {
        long window = mc.getWindow().handle();
        int action = press ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE;
        if (key.getType() == InputConstants.Type.MOUSE) {
            ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onButton(window, new MouseButtonInfo(key.getValue(), 0), action);
        } else {
            int scancode = key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : 0;
            int code = key.getType() == InputConstants.Type.SCANCODE ? InputConstants.UNKNOWN.getValue() : key.getValue();
            ((KeyboardHandlerInvoker) mc.keyboardHandler).shatterTest$keyPress(window, action, new KeyEvent(code, scancode, 0));
        }
    }

    static void typeChar(Minecraft mc, int codePoint) {
        ((KeyboardHandlerInvoker) mc.keyboardHandler).shatterTest$charTyped(mc.getWindow().handle(), new CharacterEvent(codePoint));
    }

    static void scroll(Minecraft mc, double horizontal, double vertical) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onScroll(mc.getWindow().handle(), horizontal, vertical);
    }

    static void move(Minecraft mc, double x, double y) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onMove(mc.getWindow().handle(), x, y);
    }
}
