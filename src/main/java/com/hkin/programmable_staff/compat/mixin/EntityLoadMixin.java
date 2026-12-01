package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.compat.PreviousRelease;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityLoadMixin {
    @Inject(method = "load", at = @At("HEAD"))
    private void programmable_staff$readPreviousData(CompoundTag entity, CallbackInfo ci) {
        PreviousRelease.readEntity(entity);
    }
}
