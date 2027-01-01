package com.hkin.programmable_staff.compat.mixin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.TagValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TagValueInput.class)
public interface EntityInputAccess {
    @Accessor("input") CompoundTag programmable_staff$entityTag();
}
