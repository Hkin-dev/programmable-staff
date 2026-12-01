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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A compact faceted crystal with two counter-rotating energy cages. */
public final class MagicBoltProjectileRenderer extends EntityRenderer<MagicBoltProjectile> {
    private static final ResourceLocation CRYSTAL_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/amethyst_block.png");
    private static final ResourceLocation ENERGY_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/sea_lantern.png");

    public MagicBoltProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(MagicBoltProjectile entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        alignToMotion(poseStack, entity.getDeltaMovement());
        float age = entity.tickCount + partialTick;
        if (entity.isSparkVariant()) {
            poseStack.scale(0.68F, 0.68F, 0.68F);
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 11.0F));

        VertexConsumer crystal = buffers.getBuffer(RenderType.entityTranslucentEmissive(CRYSTAL_TEXTURE));
        renderBipyramid(poseStack, crystal, 0.18F, 0.50F, 8, 0xE6FFFFFF);

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 16.0F));
        VertexConsumer energy = buffers.getBuffer(RenderType.entityTranslucentEmissive(ENERGY_TEXTURE));
        renderCage(poseStack, energy, 0.255F, 0.31F, 0xB855E9FF);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(67.5F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-age * 12.0F));
        renderCage(poseStack, energy, 0.225F, 0.27F, 0xA9B44DFF);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, LightTexture.FULL_BRIGHT);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicBoltProjectile entity) {
        return CRYSTAL_TEXTURE;
    }

    private static void renderBipyramid(PoseStack stack, VertexConsumer buffer,
                                        float radius, float halfLength, int segments, int color) {
        PoseStack.Pose pose = stack.last();
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / segments);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / segments);
            float x0 = Mth.cos(a0) * radius;
            float y0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float y1 = Mth.sin(a1) * radius;
            triangle(buffer, pose, 0.0F, 0.0F, halfLength, x0, y0, 0.0F, x1, y1, 0.0F, color);
            triangle(buffer, pose, 0.0F, 0.0F, -halfLength, x1, y1, 0.0F, x0, y0, 0.0F, color);
        }
    }

    private static void renderCage(PoseStack stack, VertexConsumer buffer,
                                   float radius, float halfLength, int color) {
        PoseStack.Pose pose = stack.last();
        int segments = 12;
        float thickness = 0.027F;
        for (int i = 0; i < segments; i++) {
            float angle = (float) (Math.PI * 2.0D * i / segments);
            float x = Mth.cos(angle) * radius;
            float y = Mth.sin(angle) * radius;
            float tx = -Mth.sin(angle) * thickness;
            float ty = Mth.cos(angle) * thickness;
            quad(buffer, pose,
                    x - tx, y - ty, -halfLength,
                    x + tx, y + ty, -halfLength,
                    x + tx, y + ty, halfLength,
                    x - tx, y - ty, halfLength,
                    color);
        }
    }

    private static void alignToMotion(PoseStack stack, Vec3 movement) {
        if (movement.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 direction = movement.normalize();
        double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
        float yaw = (float) (Mth.atan2(direction.x, direction.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(direction.y, horizontal) * Mth.RAD_TO_DEG);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(-pitch));
    }

    private static void triangle(VertexConsumer buffer, PoseStack.Pose pose,
                                 float ax, float ay, float az,
                                 float bx, float by, float bz,
                                 float cx, float cy, float cz, int color) {
        quad(buffer, pose, ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz, color);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose,
                             float ax, float ay, float az,
                             float bx, float by, float bz,
                             float cx, float cy, float cz,
                             float dx, float dy, float dz, int color) {
        float[] normal = normal(ax, ay, az, bx, by, bz, cx, cy, cz);
        vertex(buffer, pose, ax, ay, az, 0.0F, 0.0F, normal, color);
        vertex(buffer, pose, bx, by, bz, 1.0F, 0.0F, normal, color);
        vertex(buffer, pose, cx, cy, cz, 1.0F, 1.0F, normal, color);
        vertex(buffer, pose, dx, dy, dz, 0.0F, 1.0F, normal, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float[] normal, int color) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, normal[0], normal[1], normal[2]);
    }

    private static float[] normal(float ax, float ay, float az,
                                  float bx, float by, float bz,
                                  float cx, float cy, float cz) {
        float ux = bx - ax;
        float uy = by - ay;
        float uz = bz - az;
        float vx = cx - ax;
        float vy = cy - ay;
        float vz = cz - az;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float length = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-5F) {
            return new float[]{0.0F, 0.0F, 1.0F};
        }
        return new float[]{nx / length, ny / length, nz / length};
    }
}
