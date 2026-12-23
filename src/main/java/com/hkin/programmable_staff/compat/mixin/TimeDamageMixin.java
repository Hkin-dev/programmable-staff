package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class, Player.class})
abstract class TimeDamageMixin {
    // Player scales raw damage before handing it to LivingEntity. Catch it at the outermost entry.
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$delayStrike(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (TimeStop.defer((LivingEntity)(Object)this, source, amount)) cir.setReturnValue(false);
    }
}
