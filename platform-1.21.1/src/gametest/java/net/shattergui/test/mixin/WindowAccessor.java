package net.shattergui.test.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Window.class)
public interface WindowAccessor {
    @Accessor("width")
    void shatterTest$setWidth(int width);

    @Accessor("height")
    void shatterTest$setHeight(int height);

    @Accessor("framebufferWidth")
    void shatterTest$setFramebufferWidth(int width);

    @Accessor("framebufferHeight")
    void shatterTest$setFramebufferHeight(int height);
}
