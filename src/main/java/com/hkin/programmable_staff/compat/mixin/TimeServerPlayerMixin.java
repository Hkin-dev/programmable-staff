package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class TimeServerPlayerMixin {
    // The connection ticks the player separately from ServerLevel.tickNonPassenger.
    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pausePlayer(CallbackInfo ci) {
        if (TimeStop.frozen((ServerPlayer)(Object)this)) ci.cancel();
    }
}
