package net.shattergui.test.perf.mixin;

import net.shattergui.test.perf.UiPerf;
import net.shattergui.ui.preview.PreviewPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PreviewPlayer.class, remap = false)
public abstract class PerfPreviewMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void shatterPerf$preview(CallbackInfo ci) {
        UiPerf.preview();
    }
}
