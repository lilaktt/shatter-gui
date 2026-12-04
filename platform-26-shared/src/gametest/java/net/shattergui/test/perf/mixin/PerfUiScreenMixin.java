package net.shattergui.test.perf.mixin;

import net.shattergui.test.perf.UiPerf;
import net.shattergui.ui.UiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = UiScreen.class, remap = false)
public abstract class PerfUiScreenMixin {
    @Inject(method = "renderUi", at = @At("HEAD"))
    private void shatterPerf$uiStart(CallbackInfo ci) {
        UiPerf.uiStart();
    }

    @Inject(method = "renderUi", at = @At("RETURN"))
    private void shatterPerf$uiEnd(CallbackInfo ci) {
        UiPerf.uiEnd();
    }

    @Inject(method = "renderUi", at = @At(value = "INVOKE", target = "Lnet/shattergui/ui/UiScreen;layoutRoot(II)V"))
    private void shatterPerf$layoutStart(CallbackInfo ci) {
        UiPerf.layoutStart();
    }

    @Inject(method = "renderUi", at = @At(value = "INVOKE", target = "Lnet/shattergui/ui/UiScreen;layoutRoot(II)V",
            shift = At.Shift.AFTER))
    private void shatterPerf$layoutEnd(CallbackInfo ci) {
        UiPerf.layoutEnd();
    }
}
