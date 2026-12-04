package net.shattergui.test.perf.mixin;

import net.shattergui.platform.UiTexture;
import net.shattergui.test.perf.UiPerf;
import net.shattergui.ui.Draw;
import net.shattergui.ui.Ui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Draw.class, remap = false)
public abstract class PerfTrianglesMixin {
    @Inject(method = "triangles(Lnet/shattergui/ui/Ui;Lnet/shattergui/platform/UiTexture;Z[F[II)V", at = @At("HEAD"))
    private static void shatterPerf$triangles(Ui ui, UiTexture texture, boolean premultiplied, float[] data, int[] colors,
                                              int vertexCount, CallbackInfo ci) {
        UiPerf.triangles(vertexCount);
    }
}
