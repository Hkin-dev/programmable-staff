package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffHandVisuals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class StaffHumanoidPoseMixin {
    // Vanilla shares the model between entities and never resets the head
    // and torso X/Z pivots. Restore the previous bases before the next render.
    @Unique private boolean programmable_staff$shifted;
    @Unique private float programmable_staff$headX, programmable_staff$headZ;
    @Unique private float programmable_staff$bodyX, programmable_staff$bodyZ;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void programmable_staff$restore(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!programmable_staff$shifted) return;
        var model = (HumanoidModel<?>)(Object)this;
        model.head.x = programmable_staff$headX;
        model.head.z = programmable_staff$headZ;
        model.body.x = programmable_staff$bodyX;
        model.body.z = programmable_staff$bodyZ;
        programmable_staff$shifted = false;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void programmable_staff$pose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        var model = (HumanoidModel<?>)(Object)this;
        programmable_staff$headX = model.head.x;
        programmable_staff$headZ = model.head.z;
        programmable_staff$bodyX = model.body.x;
        programmable_staff$bodyZ = model.body.z;
        StaffHandVisuals.poseArms(model, entity, Math.clamp(age - entity.tickCount, 0, 1));
        programmable_staff$shifted = model.body.z != programmable_staff$bodyZ || model.body.x != programmable_staff$bodyX;
    }
}
