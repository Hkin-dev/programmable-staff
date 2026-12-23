package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class TimeDropMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pauseDrop(boolean stack, CallbackInfoReturnable<Boolean> cir) {
        if (TimeStop.frozen((LocalPlayer)(Object)this)) cir.setReturnValue(false);
    }
}
