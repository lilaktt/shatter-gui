package net.shattergui.test.mixin;

import net.minecraft.server.MinecraftServer;
import net.shattergui.test.gt.Lockstep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class ServerTickMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void shatterTest$waitForTheClient(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Lockstep.serverTickStart(((MinecraftServer) (Object) this)::managedBlock);
    }

    @Inject(method = "tickServer", at = @At("RETURN"))
    private void shatterTest$tickDone(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Lockstep.serverTickEnd();
    }

    @Inject(method = "stopServer", at = @At("HEAD"))
    private void shatterTest$stopped(CallbackInfo ci) {
        Lockstep.serverStopped();
    }
}
