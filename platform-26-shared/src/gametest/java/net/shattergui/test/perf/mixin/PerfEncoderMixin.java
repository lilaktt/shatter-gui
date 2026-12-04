package net.shattergui.test.perf.mixin;

import net.shattergui.test.perf.UiPerf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {"com.mojang.blaze3d.opengl.GlCommandEncoder", "com.mojang.renderpearl.backend.opengl.GlCommandEncoder"},
        remap = false)
public abstract class PerfEncoderMixin {
    @Inject(method = "drawFromBuffers", at = @At("HEAD"), require = 0)
    private void shatterPerf$draw(CallbackInfo ci) {
        UiPerf.encoderDraw();
    }

    @Inject(method = "executeDraw", at = @At("HEAD"), require = 0)
    private void shatterPerf$execute(CallbackInfo ci) {
        UiPerf.encoderDraw();
    }

    @Inject(method = "executeDrawIndirect", at = @At("HEAD"), require = 0)
    private void shatterPerf$indirect(CallbackInfo ci) {
        UiPerf.encoderDraw();
    }

    @Inject(method = "executeDraws", at = @At("HEAD"), require = 0)
    private void shatterPerf$many(CallbackInfo ci) {
        UiPerf.encoderDraw();
    }
}
