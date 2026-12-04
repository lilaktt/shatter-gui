package net.shattergui.test.perf.mixin;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.shattergui.test.perf.UiPerf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DynamicTexture.class)
public abstract class PerfTextureMixin {
    @Inject(method = "upload", at = @At("HEAD"), require = 0)
    private void shatterPerf$upload(CallbackInfo ci) {
        UiPerf.upload();
    }
}
