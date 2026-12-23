package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

public final class StaffHandVisuals {
    private StaffHandVisuals() { }
    public static void poseArms(HumanoidModel<?> model, LivingEntity entity, float partial) {
        if (!entity.isAlive() || entity.isFallFlying() || entity.isSwimming() || entity.isAutoSpinAttack()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            if (!(entity.getItemInHand(hand).getItem() instanceof StaffItem)) continue;
            if (entity.isUsingItem() && entity.getUsedItemHand() != hand
                    && !(entity.getUseItem().getItem() instanceof StaffItem)) continue;
            HumanoidArm side = hand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
            ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            float sign = side == HumanoidArm.RIGHT ? 1 : -1;
            var motion = StaffMotionState.sample(entity, hand, partial);
            float lift = motion.lift();
            // Keep locomotion on the resting arm. The casting arm follows the owner's gaze.
            arm.xRot = Mth.lerp(lift, arm.xRot * .35F - .26F,
                    -1.31F + Mth.clamp(model.head.xRot, -1.2F, 1.2F)) - motion.thrust() * .11F;
            arm.yRot = Mth.lerp(lift, arm.yRot, Mth.clamp(model.head.yRot, -.75F, .75F));
            arm.zRot = -sign * (Mth.lerp(lift, .10F, .035F) + .13F * motion.roll());
        }
    }
}
