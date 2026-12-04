package net.shattergui.test.perf.mixin;

import net.shattergui.test.perf.UiPerf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"com.mojang.blaze3d.platform.GlStateManager", "com.mojang.blaze3d.opengl.GlStateManager",
        "com.mojang.renderpearl.backend.opengl.GlStateManager"}, remap = false)
public abstract class PerfGlStateMixin {
    @Inject(method = "_drawElements", at = @At("HEAD"), require = 0)
    private static void shatterPerf$elements(CallbackInfo ci) {
        UiPerf.glDraw();
    }

    @Inject(method = "_drawArrays", at = @At("HEAD"), require = 0)
    private static void shatterPerf$arrays(CallbackInfo ci) {
        UiPerf.glDraw();
    }
}
