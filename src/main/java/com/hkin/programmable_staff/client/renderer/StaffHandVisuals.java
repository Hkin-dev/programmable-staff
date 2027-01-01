package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Vector3f;

public final class StaffHandVisuals {
    private StaffHandVisuals() { }
    public static void poseArms(HumanoidModel<?> model, LivingEntity entity, float partial) {
        if (!entity.isAlive() || entity.isFallFlying() || entity.isSwimming() || entity.isAutoSpinAttack()) return;
        StaffMotionCurve.Sweep leading = StaffMotionCurve.Sweep.REST;
        HumanoidArm leadSide = null;
        for (InteractionHand hand : InteractionHand.values()) {
            if (!(entity.getItemInHand(hand).getItem() instanceof StaffItem)) continue;
            if (entity.isUsingItem() && entity.getUsedItemHand() != hand
                    && !(entity.getUseItem().getItem() instanceof StaffItem)) continue;
            HumanoidArm side = hand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
            ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            float sign = side == HumanoidArm.RIGHT ? 1 : -1;
            var sweep = StaffMotionState.sweep(entity, hand, partial);
            float rest = 1 - sweep.weight();
            arm.xRot = sweep.armPitch() + rest * arm.xRot * .35F;
            arm.yRot = arm.yRot * rest + sign * sweep.armYaw();
            arm.zRot = sign * sweep.armRoll();
            if (sweep.weight() > 0) {
                // Compose aim before the local shoulder arc. Adding yaw to the arm's
                // Euler angles would move the staff behind the head on sideways looks.
                var angles = new Matrix3f().rotationY(aimYaw(model, sweep))
                        .rotateX((sweep.reach() + .4F * sweep.draw()) * Mth.clamp(model.head.xRot, -1.2F, 1.2F))
                        .rotateZYX(arm.zRot, arm.yRot, arm.xRot).getEulerAnglesZYX(new Vector3f());
                arm.setRotation(angles.x, angles.y, angles.z);
            }
            if (sweep.weight() > leading.weight()) {
                leading = sweep;
                leadSide = side;
            }
        }
        if (leadSide != null) poseBody(model, entity, leadSide, leading);
    }

    private static float aimYaw(HumanoidModel<?> model, StaffMotionCurve.Sweep sweep) {
        return Mth.clamp(model.head.yRot, -1.05F, 1.05F) * sweep.weight();
    }

    private static void poseBody(HumanoidModel<?> model, LivingEntity entity, HumanoidArm side,
                                 StaffMotionCurve.Sweep sweep) {
        float sign = side == HumanoidArm.RIGHT ? 1 : -1;
        float draw = sweep.draw(), reach = sweep.reach();
        float rest = 1 - sweep.weight();
        float turn = sign * sweep.twist();
        float bodyYaw = Mth.clamp(aimYaw(model, sweep) + turn, -1.28F, 1.28F);
        float lean = model.crouching || model.riding ? 0 : sweep.lean();
        model.body.yRot += bodyYaw;
        model.body.xRot += lean;

        // Lean about the hips. Head, body and arms are separate vanilla parts.
        float shift = -12 * Mth.sin(lean);
        float drop = 12 * (1 - Mth.cos(lean));
        float forward = shift * Mth.cos(bodyYaw);
        float across = shift * Mth.sin(bodyYaw);
        model.body.z += forward;
        model.body.x += across;
        model.head.x += across;
        model.head.z += forward;
        model.body.y += drop;
        model.head.y += drop;
        model.hat.copyFrom(model.head);
        float x = 5 * Mth.cos(model.body.yRot), z = 5 * Mth.sin(model.body.yRot);
        model.rightArm.x = across - x;
        model.rightArm.z = forward + z;
        model.leftArm.x = across + x;
        model.leftArm.z = forward - z;
        model.rightArm.y += drop;
        model.leftArm.y += drop;

        HumanoidArm other = side.getOpposite();
        if (entity.getItemInHand(other == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND).isEmpty()) {
            ModelPart guide = other == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
            // Both wrists converge on the shaft. Keep the support hand ahead
            // of the gripping hand by rotating its shoulder toward the target.
            float pitch = guide.xRot * rest - 1.22F * draw - .34F * sweep.lift() - 1.465F * reach;
            float yaw = guide.yRot * rest + sign * (.50F * draw + .54F * reach);
            float aim = (.4F * draw + reach) * Mth.clamp(model.head.xRot, -1.2F, 1.2F);
            var angles = new Matrix3f().rotationY(aimYaw(model, sweep)).rotateX(aim)
                    .rotateZYX(guide.zRot * rest, yaw, pitch).getEulerAnglesZYX(new Vector3f());
            guide.setRotation(angles.x, angles.y, angles.z);
        }
        if (entity.onGround() && !model.riding && !model.crouching) {
            float plant = sweep.weight() * (1 - Mth.clamp(entity.walkAnimation.speed() * 3, 0, 1));
            model.rightLeg.xRot += sign * .285F * plant;
            model.leftLeg.xRot -= sign * .285F * plant;
            model.rightLeg.zRot += .145F * plant;
            model.leftLeg.zRot -= .145F * plant;
        }
    }
}
