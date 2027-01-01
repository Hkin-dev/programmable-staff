package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.entity.SawBladeProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A banked steel cutting disc with a luminous enchanted hub. */
public final class SawBladeProjectileRenderer extends EntityRenderer<SawBladeProjectile> {
    private static final ResourceLocation BLADE = ProjectilePixels.texture("saw_blade");

    public SawBladeProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.12F;
    }

    @Override
    public Vec3 getRenderOffset(SawBladeProjectile entity, float partialTick) {
        return ProjectileMotion.offset(entity, partialTick);
    }

    @Override
    public void render(SawBladeProjectile entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        ProjectileMotion.align(poseStack, entity, partialTick);
        // Lead with a cutting edge. A slight bank keeps the teeth readable from behind and to the side.
        poseStack.mulPose(Axis.ZP.rotationDegrees(-32));
        poseStack.mulPose(Axis.XP.rotationDegrees(65));
        poseStack.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 39.0F));

        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(BLADE));
        // The bank is visible from either face. Recess the dark steel between both bright rims.
        for (int i = -3; i <= 3; i++) {
            ProjectilePixels.sprite(out, poseStack.last(), .43F, i * .010F, Math.abs(i) == 3 ? 0xFFFFFFFF : 0xFF687295);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SawBladeProjectile entity) {
        return BLADE;
    }
}
