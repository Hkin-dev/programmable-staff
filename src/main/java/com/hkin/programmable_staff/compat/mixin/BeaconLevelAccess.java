package com.hkin.programmable_staff.compat.mixin;

import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BeaconBlockEntity.class)
public interface BeaconLevelAccess {
    @Accessor("levels") int programmable_staff$levels();
}
