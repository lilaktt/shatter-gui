package net.shattergui.promo.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerInvoker {
    @Invoker("onPress")
    void promo$onPress(long window, int button, int action, int modifiers);

    @Invoker("onMove")
    void promo$onMove(long window, double x, double y);
}
