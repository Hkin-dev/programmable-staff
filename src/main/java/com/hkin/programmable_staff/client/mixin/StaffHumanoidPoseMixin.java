package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffHandVisuals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class StaffHumanoidPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void programmable_staff$pose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        StaffHandVisuals.poseArms((HumanoidModel<?>)(Object)this, entity, Math.max(0, Math.min(1, age - entity.tickCount)));
    }
}
