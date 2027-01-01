package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Trigger sparks and magic bolts share the projectile entity, but have separate silhouettes. */
public final class MagicBoltProjectileRenderer extends EntityRenderer<MagicBoltProjectile> {
    private static final ResourceLocation SPARK = ProjectilePixels.texture("trigger_spark");
    private static final ResourceLocation BOLT = ProjectilePixels.texture("magic_bolt");

    public MagicBoltProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public Vec3 getRenderOffset(MagicBoltProjectile entity, float partialTick) {
        return ProjectileMotion.offset(entity, partialTick);
    }

    @Override
    public void render(MagicBoltProjectile entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        float age = entity.tickCount + partialTick;
        if (entity.isSummonVariant()) {
            poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(SPARK));
            float phase = age * .24F;
            ProjectilePixels.sprite(out, poseStack.last(), .27F, 0, 0xFF81FFBA);
            for (int i = 0; i < 3; i++, phase += Mth.TWO_PI / 3) {
                poseStack.pushPose();
                poseStack.translate(.16F * Mth.cos(phase), .16F * Mth.sin(phase), 0);
                ProjectilePixels.sprite(out, poseStack.last(), .09F, 0, 0xFFA9FF70);
                poseStack.popPose();
            }
        } else if (entity.isSparkVariant()) {
            poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
            float phase = (entity.getId() & 7) + age * 1.3F;
            poseStack.mulPose(Axis.ZP.rotation(.19F * Mth.sin(phase)));
            ProjectilePixels.sprite(buffers.getBuffer(RenderType.entityCutoutNoCull(SPARK)), poseStack.last(),
                    .255F + .026F * Mth.sin(phase * 1.5F), 0, 0xFFFFFFFF);
        } else {
            renderBolt(entity, age, poseStack, buffers);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, LightTexture.FULL_BRIGHT);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicBoltProjectile entity) {
        return entity.isSparkVariant() || entity.isSummonVariant() ? SPARK : BOLT;
    }

    private void renderBolt(MagicBoltProjectile entity, float age, PoseStack stack, MultiBufferSource buffers) {
        var view = entityRenderDispatcher.cameraOrientation();
        stack.mulPose(view);
        // Vary the pulse and the crescent's rotation across a volley.
        float phase = age * .57F + (entity.getId() & 255) * 2.4F;
        float pulse = Mth.sin(phase);
        float radius = .234F + .009F * pulse;
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(BOLT));
        tile(out, stack.last(), 0, 0, 0, 0, radius, radius, 0, 0xFFFFFFFF);

        Vector3f travel = entity.getDeltaMovement().toVector3f();
        if (travel.lengthSquared() > 1.0E-6F) {
            view.transformInverse(travel.normalize());
            float side = Mth.sqrt(travel.x * travel.x + travel.y * travel.y);
            if (side > .16F) {
                stack.pushPose();
                stack.mulPose(Axis.ZP.rotation((float) Mth.atan2(travel.y, travel.x) + .07F * pulse));
                renderFlame(out, stack.last(), phase, side);
                stack.popPose();
            }
        }

        stack.mulPose(Axis.ZP.rotation(phase * .32F));
        float rim = .265F - .011F * pulse;
        tile(out, stack.last(), 0, .5F, 0, 0, rim, rim, .015F, 0xFFFFFFFF);
    }

    // Foreshorten the flame along the line of sight. Leave the star clear when aiming.
    private static void renderFlame(VertexConsumer out, PoseStack.Pose pose, float phase, float side) {
        float halfLength = (.28F + .026F * Mth.sin(phase * 1.6F)) * side;
        float fade = Math.min(1, (side - .16F) * 2);
        tile(out, pose, .5F, 0, -.09F - halfLength, 0, halfLength, .191F * fade, -.006F, 0xFFFFFFFF);

        // Local glints separate and vanish in less than one block, even for a fast shot.
        for (int i = 0; i < 3; i++) {
            float t = Mth.frac(phase * .24F + i / 3F);
            float x = -(.26F + t * .59F) * side;
            float y = (.09F + .09F * t) * Mth.sin(phase * .44F + 2.4F * i);
            float r = (.080F - .026F * t) * fade * Mth.sin(t * Mth.PI);
            int color = i == 1 ? 0xFF96FCFF : 0xFFEDBBFF;
            tile(out, pose, .5F, .5F, x, y, r, r, -.01F, color);
        }
    }

    // The native 32x32 sheet contains four 16x16 tiles: core, flame, crescent and glint.
    private static void tile(VertexConsumer out, PoseStack.Pose pose, float u, float v, float x, float y,
                             float w, float h, float z, int color) {
        ProjectilePixels.corner(out, pose, x - w, y - h, z, color, u, v + .5F);
        ProjectilePixels.corner(out, pose, x + w, y - h, z, color, u + .5F, v + .5F);
        ProjectilePixels.corner(out, pose, x + w, y + h, z, color, u + .5F, v);
        ProjectilePixels.corner(out, pose, x - w, y + h, z, color, u, v);
    }
}
