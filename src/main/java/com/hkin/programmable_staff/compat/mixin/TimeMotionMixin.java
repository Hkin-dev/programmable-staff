package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class TimeMotionMixin {
    // Outside entities and pistons must not accumulate a burst of motion on a suspended entity.
    @Inject(method = "push(DDD)V", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pausePush(double x, double y, double z, CallbackInfo ci) {
        if (TimeStop.frozen((Entity)(Object)this)) ci.cancel();
    }

    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pauseMotion(MoverType type, Vec3 delta, CallbackInfo ci) {
        if (TimeStop.frozen((Entity)(Object)this)) ci.cancel();
    }
}
