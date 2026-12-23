package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class TimeScheduleMixin {
    @Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$delayBlock(BlockPos pos, Block block, CallbackInfo ci) {
        ServerLevel level = (ServerLevel)(Object)this;
        int delay = TimeStop.delay(level, pos);
        if (delay > 0) {
            if (level.getBlockState(pos).is(block)) level.scheduleTick(pos, block, delay);
            ci.cancel();
        }
    }

    @Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$delayFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        ServerLevel level = (ServerLevel)(Object)this;
        int delay = TimeStop.delay(level, pos);
        if (delay > 0) {
            if (level.getFluidState(pos).is(fluid)) level.scheduleTick(pos, fluid, delay);
            ci.cancel();
        }
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pausePassenger(Entity mount, Entity passenger, CallbackInfo ci) {
        if (TimeStop.frozen(passenger)) ci.cancel();
    }
}
