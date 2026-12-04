package net.shattergui.test.perf.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.shattergui.test.perf.UiPerf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, priority = 2000)
public abstract class PerfGameRendererMixin {
    @Inject(method = {"update", "extract", "render"}, at = @At("HEAD"), require = 0)
    private void shatterPerf$start(CallbackInfo ci) {
        UiPerf.frameStart();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void shatterPerf$end(CallbackInfo ci) {
        UiPerf.frameEnd();
    }
}
