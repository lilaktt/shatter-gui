package net.shattergui.test.mixin;

import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DeltaTracker.Timer.class)
public interface DeltaTrackerTimerAccessor {
    @Accessor("deltaTickResidual")
    void shatterTest$setDeltaTickResidual(float value);

    @Accessor("pausedDeltaTickResidual")
    void shatterTest$setPausedDeltaTickResidual(float value);
}
