package net.shattergui.compat.overlay.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.shattergui.compat.overlay.OverlayOpening;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.shedaniel.rei.impl.client.gui.ScreenOverlayImpl", remap = false)
public abstract class ReiOverlayMixin {
    @Unique
    private boolean shatterGui$flying;

    @Inject(method = {"render", "method_25394", "lateRender"}, at = @At("HEAD"), remap = false)
    private void shatterGui$flyWithTheScreen(@Coerce GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta,
                                             CallbackInfo ci) {
        shatterGui$flying = OverlayOpening.push(graphics);
    }

    @Inject(method = {"render", "method_25394", "lateRender"}, at = @At("RETURN"), remap = false)
    private void shatterGui$flownWithTheScreen(@Coerce GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta,
                                               CallbackInfo ci) {
        if (shatterGui$flying) {
            shatterGui$flying = false;
            OverlayOpening.pop(graphics);
        }
    }
}
