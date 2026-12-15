package net.shattergui.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.shattergui.ui.preview.RealPreview;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Screen.class, AbstractContainerScreen.class})
public abstract class ScreenEventsMixin {
    @WrapOperation(method = {"extractRenderStateWithTooltipAndSubtitles", "extractRenderState", "extractContents"},
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;"),
            require = 0)
    private Event shatterGui$quietPreview(IEventBus bus, Event event, Operation<Event> original) {
        return RealPreview.isExtracting() ? event : original.call(bus, event);
    }
}
