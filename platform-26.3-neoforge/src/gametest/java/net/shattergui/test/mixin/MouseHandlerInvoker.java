package net.shattergui.test.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    @Invoker("onButton")
    void shatterTest$onButton(long window, MouseButtonInfo button, int action);

    @Invoker("onMove")
    void shatterTest$onMove(long window, double x, double y, double dx, double dy);

    @Invoker("onScroll")
    void shatterTest$onScroll(long window, double horizontal, double vertical);
}
