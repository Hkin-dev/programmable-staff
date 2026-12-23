package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class TimeRiderMixin {
    @Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pausePassenger(Entity mount, Entity passenger, CallbackInfo ci) {
        if (TimeStop.frozen(passenger)) ci.cancel();
    }
}
