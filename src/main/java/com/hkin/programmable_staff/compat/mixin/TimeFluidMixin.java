package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FluidState.class)
abstract class TimeFluidMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pauseFluid(Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (TimeStop.delay(level, pos) > 0) ci.cancel();
    }
}
