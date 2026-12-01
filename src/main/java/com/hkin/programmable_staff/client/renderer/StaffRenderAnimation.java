package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Shared held-model motion so every staff visibly participates in chanting. */
final class StaffRenderAnimation {
    private StaffRenderAnimation() {
    }

    static float apply(PoseStack poseStack, ItemStack stack,
                       ItemDisplayContext displayContext, float seconds) {
        float progress = StaffChantVisuals.localChantProgress(stack);
        if (progress <= 0.0F || displayContext == ItemDisplayContext.GUI
                || displayContext == ItemDisplayContext.GROUND
                || displayContext == ItemDisplayContext.FIXED) {
            return progress;
        }

        float eased = progress * progress * (3.0F - 2.0F * progress);
        boolean leftHand = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean firstPerson = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        float handSign = leftHand ? -1.0F : 1.0F;

        // Pivot around the renderer's grip anchor. The staff now moves from
        // its ordinary held angle toward the sight line without appearing to
        // rise from below the screen. All terms depend only on chant progress,
        // so a fully charged staff remains perfectly steady.
        poseStack.mulPose(Axis.XP.rotationDegrees((firstPerson ? -12.0F : -24.0F) * eased));
        poseStack.mulPose(Axis.YP.rotationDegrees(handSign * 8.0F * eased));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-handSign * (firstPerson ? 24.0F : 10.0F) * eased));
        return progress;
    }
}
