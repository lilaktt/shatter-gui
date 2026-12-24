package net.shattergui.promo.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Window.class)
public interface WindowAccessor {
    @Accessor("width")
    void promo$setWidth(int width);

    @Accessor("height")
    void promo$setHeight(int height);

    @Accessor("framebufferWidth")
    void promo$setFramebufferWidth(int width);

    @Accessor("framebufferHeight")
    void promo$setFramebufferHeight(int height);
}
