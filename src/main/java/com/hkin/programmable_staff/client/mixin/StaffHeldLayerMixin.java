package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffHeldContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemInHandLayer.class)
abstract class StaffHeldLayerMixin {
    @Redirect(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void programmable_staff$holder(ItemInHandRenderer renderer, LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                  boolean left, PoseStack poses, MultiBufferSource buffers, int light) {
        StaffHeldContext.renderVanillaArm(entity, () -> renderer.renderItem(entity, stack, display, left, poses, buffers, light));
    }
}
