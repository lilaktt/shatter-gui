package net.shattergui.test.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    @Invoker("onPress")
    void shatterTest$onPress(long window, int button, int action, int modifiers);

    @Invoker("onMove")
    void shatterTest$onMove(long window, double x, double y);

    @Invoker("onScroll")
    void shatterTest$onScroll(long window, double horizontal, double vertical);
}
