package net.shattergui.test.gt;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.shattergui.test.mixin.KeyboardHandlerInvoker;
import net.shattergui.test.mixin.MouseHandlerInvoker;
import org.lwjgl.sdl.SDLKeyboard;

final class InputDriver {
    private InputDriver() {
    }

    static void key(Minecraft mc, InputConstants.Key key, boolean press) {
        long window = mc.getWindow().handle();
        int action = press ? InputConstants.PRESS : InputConstants.RELEASE;
        if (key.getType() == InputConstants.Type.MOUSE) {
            ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onButton(window, new MouseButtonInfo(key.getValue(), 0), action);
        } else {
            int keycode = SDLKeyboard.SDL_GetKeyFromScancode(key.getValue(), (short) 0, true);
            ((KeyboardHandlerInvoker) mc.keyboardHandler).shatterTest$keyPress(window, action, new KeyEvent(key.getValue(), keycode, 0));
        }
    }

    static void typeChar(Minecraft mc, int codePoint) {
        ((KeyboardHandlerInvoker) mc.keyboardHandler).shatterTest$charTyped(mc.getWindow().handle(), new CharacterEvent(codePoint));
    }

    static void scroll(Minecraft mc, double horizontal, double vertical) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onScroll(mc.getWindow().handle(), horizontal, vertical);
    }

    static void move(Minecraft mc, double x, double y) {
        ((MouseHandlerInvoker) mc.mouseHandler).shatterTest$onMove(mc.getWindow().handle(), x, y,
                x - mc.mouseHandler.xpos(), y - mc.mouseHandler.ypos());
    }
}
