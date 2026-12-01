package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.entity.SawBladeProjectile;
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

/** A thin sixteen-tooth steel disc with a luminous enchanted hub. */
public final class SawBladeProjectileRenderer extends EntityRenderer<SawBladeProjectile> {
    private static final ResourceLocation STEEL_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");
    private static final ResourceLocation HUB_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/amethyst_block.png");

    public SawBladeProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.12F;
    }

    @Override
    public void render(SawBladeProjectile entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        alignToMotion(poseStack, entity.getDeltaMovement());
        poseStack.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTick) * 42.0F));

        VertexConsumer steel = buffers.getBuffer(RenderType.entityCutoutNoCull(STEEL_TEXTURE));
        renderBlade(poseStack, steel, packedLight, 0.095F, 0.34F, 0.42F, 0.055F, 16, 0xFFF3F6FA);

        VertexConsumer hub = buffers.getBuffer(RenderType.entityTranslucentEmissive(HUB_TEXTURE));
        renderHub(poseStack, hub, 0.115F, 0.075F, 12, 0xE7C25CFF);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SawBladeProjectile entity) {
        return STEEL_TEXTURE;
    }

    private static void renderBlade(PoseStack stack, VertexConsumer buffer, int light,
                                    float innerRadius, float bodyRadius, float toothRadius,
                                    float halfThickness, int teeth, int color) {
        PoseStack.Pose pose = stack.last();
        int points = teeth * 2;
        for (int i = 0; i < points; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / points);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / points);
            float r0 = (i & 1) == 0 ? toothRadius : bodyRadius;
            float r1 = ((i + 1) & 1) == 0 ? toothRadius : bodyRadius;
            float x0 = Mth.cos(a0) * r0;
            float y0 = Mth.sin(a0) * r0;
            float x1 = Mth.cos(a1) * r1;
            float y1 = Mth.sin(a1) * r1;
            float ix0 = Mth.cos(a0) * innerRadius;
            float iy0 = Mth.sin(a0) * innerRadius;
            float ix1 = Mth.cos(a1) * innerRadius;
            float iy1 = Mth.sin(a1) * innerRadius;

            quad(buffer, pose, light,
                    ix0, iy0, halfThickness, x0, y0, halfThickness,
                    x1, y1, halfThickness, ix1, iy1, halfThickness, 0.0F, 0.0F, 1.0F, color);
            quad(buffer, pose, light,
                    ix1, iy1, -halfThickness, x1, y1, -halfThickness,
                    x0, y0, -halfThickness, ix0, iy0, -halfThickness, 0.0F, 0.0F, -1.0F, color);

            float middle = (a0 + a1) * 0.5F;
            quad(buffer, pose, light,
                    x0, y0, -halfThickness, x1, y1, -halfThickness,
                    x1, y1, halfThickness, x0, y0, halfThickness,
                    Mth.cos(middle), Mth.sin(middle), 0.0F, color);
        }
    }

    private static void renderHub(PoseStack stack, VertexConsumer buffer,
                                  float radius, float halfThickness, int segments, int color) {
        PoseStack.Pose pose = stack.last();
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / segments);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / segments);
            float x0 = Mth.cos(a0) * radius;
            float y0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float y1 = Mth.sin(a1) * radius;
            triangle(buffer, pose, 0.0F, 0.0F, halfThickness, x0, y0, halfThickness,
                    x1, y1, halfThickness, 0.0F, 0.0F, 1.0F, color);
            triangle(buffer, pose, 0.0F, 0.0F, -halfThickness, x1, y1, -halfThickness,
                    x0, y0, -halfThickness, 0.0F, 0.0F, -1.0F, color);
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
                                 float cx, float cy, float cz,
                                 float nx, float ny, float nz, int color) {
        quad(buffer, pose, LightTexture.FULL_BRIGHT,
                ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz, nx, ny, nz, color);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, int light,
                             float ax, float ay, float az,
                             float bx, float by, float bz,
                             float cx, float cy, float cz,
                             float dx, float dy, float dz,
                             float nx, float ny, float nz, int color) {
        vertex(buffer, pose, ax, ay, az, 0.0F, 0.0F, light, nx, ny, nz, color);
        vertex(buffer, pose, bx, by, bz, 1.0F, 0.0F, light, nx, ny, nz, color);
        vertex(buffer, pose, cx, cy, cz, 1.0F, 1.0F, light, nx, ny, nz, color);
        vertex(buffer, pose, dx, dy, dz, 0.0F, 1.0F, light, nx, ny, nz, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v, int light,
                               float nx, float ny, float nz, int color) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
