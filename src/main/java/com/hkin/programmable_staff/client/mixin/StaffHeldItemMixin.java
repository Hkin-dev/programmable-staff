package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffHeldContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Carry the real holder through model providers' standard held-item renderer too. */
@Mixin(ItemInHandRenderer.class)
abstract class StaffHeldItemMixin {
    @Redirect(method = "renderItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V"))
    private void programmable_staff$holder(ItemRenderer renderer, LivingEntity holder, ItemStack stack,
                                  ItemDisplayContext display, boolean left, PoseStack poses,
                                  MultiBufferSource buffers, Level level, int light, int overlay, int seed) {
        StaffHeldContext.render(holder, () -> renderer.renderStatic(holder, stack, display, left,
                poses, buffers, level, light, overlay, seed));
    }
}
