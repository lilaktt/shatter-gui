package net.shattergui.promo.mixin;

import net.minecraft.server.MinecraftServer;
import net.shattergui.promo.Promo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class ServerGateMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void promo$waitForTheClient(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Promo.serverTickStart(((MinecraftServer) (Object) this)::managedBlock);
    }
}
