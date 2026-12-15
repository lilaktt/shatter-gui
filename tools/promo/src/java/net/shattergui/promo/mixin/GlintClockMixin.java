package net.shattergui.promo.mixin;

import net.minecraft.Util;
import net.minecraft.client.renderer.RenderStateShard;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderStateShard.class)
public abstract class GlintClockMixin {
    @Redirect(method = "setupGlintTexturing", at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;getMillis()J"))
    private static long promo$virtualGlint() {
        return Promo.stepping() ? Promo.millis() : Util.getMillis();
    }
}
