package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffHeldContext;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandRenderer.class)
abstract class StaffHeldItemMixin {
    @WrapMethod(method="renderItem")
    private void programmable_staff$held(LivingEntity holder, ItemStack stack, ItemDisplayContext display, PoseStack poses,
            net.minecraft.client.renderer.SubmitNodeCollector buffers, int light,Operation<Void> original) {
        StaffHeldContext.render(holder,()->original.call(holder,stack,display,poses,buffers,light));
    }
}
