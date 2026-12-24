package net.shattergui.promo.mixin;

import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.shattergui.promo.Promo;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultTooltipPositioner.class)
public abstract class TooltipPositionMixin {
    @Inject(method = "positionTooltip(IIIIII)Lorg/joml/Vector2ic;", at = @At("RETURN"))
    private void promo$remember(int screenWidth, int screenHeight, int mouseX, int mouseY, int width, int height,
                                CallbackInfoReturnable<Vector2ic> cir) {
        Vector2ic at = cir.getReturnValue();
        Promo.tooltipPlaced(at.x(), at.y(), width, height);
    }
}
