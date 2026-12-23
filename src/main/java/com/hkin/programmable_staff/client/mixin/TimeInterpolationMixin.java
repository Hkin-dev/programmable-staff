package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class TimeInterpolationMixin {
    // DeltaTracker only holds the interpolation factor during a GLOBAL tick freeze.
    // Otherwise local arrows would replay their last fraction of a step twenty times a second.
    @ModifyVariable(method = "renderEntity", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float programmable_staff$holdPose(float value, Entity entity, double x, double y, double z,
                                              float partial, PoseStack poseStack, MultiBufferSource buffers) {
        return TimeStop.frozen(entity) ? 1f : value;
    }
}
