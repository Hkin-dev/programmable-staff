package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class TimeBlockMixin {
    @Inject(method = "shouldTickBlocksAt(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pauseBlockEntities(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (TimeStop.delay((Level)(Object)this, pos) > 0) cir.setReturnValue(false);
    }
}
