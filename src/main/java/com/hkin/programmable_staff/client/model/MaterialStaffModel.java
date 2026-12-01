package com.hkin.programmable_staff.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared straight geometry for the vanilla-material staff family. Geometry is
 * authored in model pixels. Surface-compatible block materials use their
 * vanilla textures directly, while flat item icons are translated into a
 * role-appropriate palette and closed three-dimensional geometry.
 */
public final class MaterialStaffModel {
    private static final float PIXEL_SCALE = 1.0F / 16.0F;
    private static final float MODEL_Y_ORIGIN = 32.0F;
    private static final int BLAZE_BODY_COLOR = 0xFFFF8A24;
    private static final int BLAZE_HIGHLIGHT_COLOR = 0xFFFFD45A;
    private static final int BLAZE_EMBER_COLOR = 0xFF7A2A12;
    private static final int NETHER_STAR_CENTER_COLOR = 0xFFF4FFFF;
    private static final int NETHER_STAR_INNER_COLOR = 0xFF79D9E8;
    private static final int NETHER_STAR_EDGE_COLOR = 0xFF35536E;
    private static final float CORE_BODY_RADIUS = 0.99F;
    private static final float CORE_TIP_RADIUS = 0.12F;
    private static final float[][] CORE_TOP = diamondRing(-1.45F, CORE_TIP_RADIUS);
    private static final float[][] CORE_UPPER = diamondRing(-0.70F, CORE_BODY_RADIUS);
    private static final float[][] CORE_LOWER = diamondRing(0.70F, CORE_BODY_RADIUS);
    private static final float[][] CORE_BOTTOM = diamondRing(1.45F, CORE_TIP_RADIUS);
    private static final float NETHER_STAR_DEPTH = 0.34F;
    private static final float[][] NETHER_STAR_FRONT = netherStarRing(NETHER_STAR_DEPTH);
    private static final float[][] NETHER_STAR_BACK = netherStarRing(-NETHER_STAR_DEPTH);
    private static final int[][] NETHER_STAR_ARMS = {
            {0, 1, 7}, {2, 3, 1}, {4, 5, 3}, {6, 7, 5}
    };

    public void render(PoseStack poseStack, MultiBufferSource buffer, MaterialSet materials,
                       int packedLight, int packedOverlay, boolean foil, float seconds,
                       float chantProgress) {
        poseStack.pushPose();
        poseStack.scale(PIXEL_SCALE, PIXEL_SCALE, PIXEL_SCALE);

        // MultiBufferSource may finish the previous RenderType as soon as a new
        // texture buffer is requested. Render each material completely before
        // acquiring the next consumer so inventory rendering never writes to a
        // BufferBuilder that has already ended.
        VertexConsumer shaftBuffer = materialBuffer(buffer, materials.shaftTexture(), foil);
        if (materials.shaftStyle() == ShaftStyle.BLAZE_PALETTE_ROD) {
            renderBlazePaletteShaft(poseStack, shaftBuffer, packedLight, packedOverlay);
        } else {
            renderStandardShaft(poseStack, shaftBuffer, packedLight, packedOverlay);
        }

        VertexConsumer ringBuffer = materialBuffer(buffer, materials.ringTexture(), foil);
        renderBox(poseStack, ringBuffer, packedLight, packedOverlay,
                0.0F, modelY(0.75F), 0.0F, 2.20F, 0.48F, 2.20F);
        renderBox(poseStack, ringBuffer, packedLight, packedOverlay,
                0.0F, modelY(8.0F), 0.0F, 2.05F, 0.38F, 2.05F);
        renderCylinder(poseStack, ringBuffer, packedLight, packedOverlay,
                0.0F, modelY(28.85F), 0.0F, 1.82F / 2.0F, 0.42F, 16, -1);
        renderCylinder(poseStack, ringBuffer, packedLight, packedOverlay,
                0.0F, modelY(29.55F), 0.0F, 2.05F / 2.0F, 1.0F, 16, -1);

        renderOuterRing(poseStack, ringBuffer, packedLight, packedOverlay, seconds, chantProgress);
        renderInnerRing(poseStack, ringBuffer, packedLight, packedOverlay, seconds, chantProgress);

        VertexConsumer coreBuffer = materialBuffer(buffer, materials.coreTexture(), foil);
        if (materials.coreStyle() == CoreStyle.NETHER_STAR) {
            renderNetherStarCore(poseStack, coreBuffer, packedLight, packedOverlay, seconds, chantProgress);
        } else {
            renderCore(poseStack, coreBuffer, packedLight, packedOverlay, seconds, chantProgress);
        }

        poseStack.popPose();
    }

    private static VertexConsumer materialBuffer(MultiBufferSource buffer, ResourceLocation texture,
                                                  boolean foil) {
        return ItemRenderer.getFoilBufferDirect(
                buffer, RenderType.entityCutoutNoCull(texture), false, foil);
    }

    private static void renderStandardShaft(PoseStack poseStack, VertexConsumer buffer,
                                            int packedLight, int packedOverlay) {
        renderCylinder(poseStack, buffer, packedLight, packedOverlay,
                0.0F, modelY(14.80F), 0.0F, 1.25F / 2.0F, 28.50F, 16, -1);
        renderCylinder(poseStack, buffer, packedLight, packedOverlay,
                0.0F, modelY(4.50F), 0.0F, 2.05F / 2.0F, 6.30F, 16, -1);
    }

    private static void renderBlazePaletteShaft(PoseStack poseStack, VertexConsumer buffer,
                                                int packedLight, int packedOverlay) {
        // The blaze rod is interpreted as a palette, not inserted as a flat
        // item texture. All pieces overlap the central rod, preserving one
        // straight, continuous and hand-grippable silhouette.
        renderCylinder(poseStack, buffer, packedLight, packedOverlay,
                0.0F, modelY(14.80F), 0.0F, 1.25F / 2.0F, 28.50F, 16,
                BLAZE_BODY_COLOR);
        renderBox(poseStack, buffer, packedLight, packedOverlay,
                -0.59F, modelY(14.80F), 0.0F, 0.14F, 27.20F, 1.08F,
                BLAZE_EMBER_COLOR);
        renderBox(poseStack, buffer, packedLight, packedOverlay,
                0.59F, modelY(14.80F), 0.0F, 0.14F, 25.80F, 0.72F,
                BLAZE_HIGHLIGHT_COLOR);
        renderCylinder(poseStack, buffer, packedLight, packedOverlay,
                0.0F, modelY(4.50F), 0.0F, 2.05F / 2.0F, 6.30F, 16,
                BLAZE_EMBER_COLOR);
    }

    private static void renderOuterRing(PoseStack poseStack, VertexConsumer buffer,
                                        int packedLight, int packedOverlay, float seconds,
                                        float chantProgress) {
        poseStack.pushPose();
        poseStack.translate(0.0F, modelY(33.0F), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * 42.0F + chantProgress * chantProgress * 720.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(68.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(18.0F));
        renderRing(poseStack, buffer, packedLight, packedOverlay, 2.85F, 0.34F, 0.40F, 16);
        poseStack.popPose();
    }

    private static void renderInnerRing(PoseStack poseStack, VertexConsumer buffer,
                                        int packedLight, int packedOverlay, float seconds,
                                        float chantProgress) {
        poseStack.pushPose();
        poseStack.translate(0.0F, modelY(33.0F), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * -58.0F - chantProgress * chantProgress * 900.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(18.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(72.0F));
        renderRing(poseStack, buffer, packedLight, packedOverlay, 2.30F, 0.26F, 0.32F, 14);
        poseStack.popPose();
    }

    private static void renderRing(PoseStack poseStack, VertexConsumer buffer,
                                   int packedLight, int packedOverlay,
                                   float radius, float thickness, float depth, int segments) {
        float length = (2.0F * (float) Math.PI * radius / segments) * 0.93F;
        for (int index = 0; index < segments; index++) {
            float angle = 360.0F * index / segments;
            float radians = angle * ((float) Math.PI / 180.0F);
            poseStack.pushPose();
            poseStack.translate((float) Math.cos(radians) * radius,
                    (float) Math.sin(radians) * radius, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(angle + 90.0F));
            renderBox(poseStack, buffer, packedLight, packedOverlay,
                    0.0F, 0.0F, 0.0F, length, thickness, depth);
            poseStack.popPose();
        }
    }

    private static void renderCore(PoseStack poseStack, VertexConsumer buffer,
                                   int packedLight, int packedOverlay, float seconds, float chantProgress) {
        poseStack.pushPose();
        poseStack.translate(0.0F, modelY(33.0F), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * 24.0F + chantProgress * chantProgress * 396.0F));
        float glowScale = 1.0F + chantProgress
                * (0.08F + 0.025F * (float) Math.sin(seconds * 10.0F));
        poseStack.scale(glowScale, glowScale, glowScale);
        PoseStack.Pose pose = poseStack.last();
        int coreLight = chantProgress > 0.0F ? LightTexture.FULL_BRIGHT : packedLight;

        renderCoreFace(buffer, pose, coreLight, packedOverlay,
                CORE_TOP[0], CORE_TOP[1], CORE_TOP[2], CORE_TOP[3]);
        for (int index = 0; index < 4; index++) {
            int next = (index + 1) % 4;
            renderCoreFace(buffer, pose, coreLight, packedOverlay,
                    CORE_TOP[index], CORE_UPPER[index], CORE_UPPER[next], CORE_TOP[next]);
            renderCoreFace(buffer, pose, coreLight, packedOverlay,
                    CORE_UPPER[index], CORE_LOWER[index], CORE_LOWER[next], CORE_UPPER[next]);
            renderCoreFace(buffer, pose, coreLight, packedOverlay,
                    CORE_LOWER[index], CORE_BOTTOM[index], CORE_BOTTOM[next], CORE_LOWER[next]);
        }
        renderCoreFace(buffer, pose, coreLight, packedOverlay,
                CORE_BOTTOM[0], CORE_BOTTOM[3], CORE_BOTTOM[2], CORE_BOTTOM[1]);
        poseStack.popPose();
    }

    private static void renderNetherStarCore(PoseStack poseStack, VertexConsumer buffer,
                                             int packedLight, int packedOverlay,
                                             float seconds, float chantProgress) {
        poseStack.pushPose();
        poseStack.translate(0.0F, modelY(33.0F), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * 24.0F + chantProgress * chantProgress * 396.0F));
        float glowScale = 1.0F + chantProgress
                * (0.08F + 0.025F * (float) Math.sin(seconds * 10.0F));
        poseStack.scale(glowScale, glowScale, glowScale);
        PoseStack.Pose pose = poseStack.last();
        int coreLight = chantProgress > 0.0F ? LightTexture.FULL_BRIGHT : packedLight;
        float[] frontCenter = {0.0F, 0.0F, NETHER_STAR_DEPTH};
        float[] backCenter = {0.0F, 0.0F, -NETHER_STAR_DEPTH};

        for (int[] arm : NETHER_STAR_ARMS) {
            renderNetherStarArm(buffer, pose, coreLight, packedOverlay,
                    NETHER_STAR_FRONT[arm[0]], NETHER_STAR_FRONT[arm[1]],
                    frontCenter, NETHER_STAR_FRONT[arm[2]], false);
            renderNetherStarArm(buffer, pose, coreLight, packedOverlay,
                    NETHER_STAR_BACK[arm[0]], NETHER_STAR_BACK[arm[2]],
                    backCenter, NETHER_STAR_BACK[arm[1]], true);
        }

        for (int index = 0; index < NETHER_STAR_FRONT.length; index++) {
            int next = (index + 1) % NETHER_STAR_FRONT.length;
            renderCoreFace(buffer, pose, coreLight, packedOverlay,
                    NETHER_STAR_FRONT[index], NETHER_STAR_FRONT[next],
                    NETHER_STAR_BACK[next], NETHER_STAR_BACK[index],
                    NETHER_STAR_EDGE_COLOR);
        }
        poseStack.popPose();
    }

    private static void renderNetherStarArm(VertexConsumer buffer, PoseStack.Pose pose,
                                            int packedLight, int packedOverlay,
                                            float[] tip, float[] innerOne,
                                            float[] center, float[] innerTwo, boolean backFace) {
        float normalZ = backFace ? -1.0F : 1.0F;
        vertex(buffer, pose, tip[0], tip[1], tip[2], 0.5F, 0.0F,
                packedLight, packedOverlay, 0.0F, 0.0F, normalZ,
                NETHER_STAR_EDGE_COLOR);
        vertex(buffer, pose, innerOne[0], innerOne[1], innerOne[2], 1.0F, 0.5F,
                packedLight, packedOverlay, 0.0F, 0.0F, normalZ,
                NETHER_STAR_INNER_COLOR);
        vertex(buffer, pose, center[0], center[1], center[2], 0.5F, 0.5F,
                packedLight, packedOverlay, 0.0F, 0.0F, normalZ,
                NETHER_STAR_CENTER_COLOR);
        vertex(buffer, pose, innerTwo[0], innerTwo[1], innerTwo[2], 0.0F, 0.5F,
                packedLight, packedOverlay, 0.0F, 0.0F, normalZ,
                NETHER_STAR_INNER_COLOR);
    }

    private static void renderCoreFace(VertexConsumer buffer, PoseStack.Pose pose,
                                       int packedLight, int packedOverlay,
                                       float[] a, float[] b, float[] c, float[] d) {
        renderCoreFace(buffer, pose, packedLight, packedOverlay, a, b, c, d, -1);
    }

    private static void renderCoreFace(VertexConsumer buffer, PoseStack.Pose pose,
                                       int packedLight, int packedOverlay,
                                       float[] a, float[] b, float[] c, float[] d, int color) {
        float[] normal = faceNormal(a, b, c);
        vertex(buffer, pose, a[0], a[1], a[2], 0.0F, 0.0F,
                packedLight, packedOverlay, normal[0], normal[1], normal[2], color);
        vertex(buffer, pose, b[0], b[1], b[2], 1.0F, 0.0F,
                packedLight, packedOverlay, normal[0], normal[1], normal[2], color);
        vertex(buffer, pose, c[0], c[1], c[2], 1.0F, 1.0F,
                packedLight, packedOverlay, normal[0], normal[1], normal[2], color);
        vertex(buffer, pose, d[0], d[1], d[2], 0.0F, 1.0F,
                packedLight, packedOverlay, normal[0], normal[1], normal[2], color);
    }

    private static void renderCylinder(PoseStack poseStack, VertexConsumer buffer,
                                       int packedLight, int packedOverlay,
                                       float centerX, float centerY, float centerZ,
                                       float radius, float height, int segments, int color) {
        float y0 = centerY - height / 2.0F;
        float y1 = centerY + height / 2.0F;
        PoseStack.Pose pose = poseStack.last();
        for (int index = 0; index < segments; index++) {
            float angle0 = (float) (Math.PI * 2.0D * index / segments);
            float angle1 = (float) (Math.PI * 2.0D * (index + 1) / segments);
            float x0 = centerX + (float) Math.cos(angle0) * radius;
            float z0 = centerZ + (float) Math.sin(angle0) * radius;
            float x1 = centerX + (float) Math.cos(angle1) * radius;
            float z1 = centerZ + (float) Math.sin(angle1) * radius;
            float middle = (angle0 + angle1) / 2.0F;

            quad(buffer, pose, packedLight, packedOverlay,
                    x1, y0, z1, x0, y0, z0, x0, y1, z0, x1, y1, z1,
                    (float) Math.cos(middle), 0.0F, (float) Math.sin(middle), color);

            // Degenerate quads form triangle-fan caps while keeping the
            // entity render type's native quad vertex format.
            quad(buffer, pose, packedLight, packedOverlay,
                    centerX, y0, centerZ, x0, y0, z0, x1, y0, z1, centerX, y0, centerZ,
                    0.0F, -1.0F, 0.0F, color);
            quad(buffer, pose, packedLight, packedOverlay,
                    centerX, y1, centerZ, x1, y1, z1, x0, y1, z0, centerX, y1, centerZ,
                    0.0F, 1.0F, 0.0F, color);
        }
    }

    private static void renderBox(PoseStack poseStack, VertexConsumer buffer,
                                  int packedLight, int packedOverlay,
                                  float centerX, float centerY, float centerZ,
                                  float sizeX, float sizeY, float sizeZ) {
        renderBox(poseStack, buffer, packedLight, packedOverlay,
                centerX, centerY, centerZ, sizeX, sizeY, sizeZ, -1);
    }

    private static void renderBox(PoseStack poseStack, VertexConsumer buffer,
                                  int packedLight, int packedOverlay,
                                  float centerX, float centerY, float centerZ,
                                  float sizeX, float sizeY, float sizeZ, int color) {
        float x0 = centerX - sizeX / 2.0F;
        float x1 = centerX + sizeX / 2.0F;
        float y0 = centerY - sizeY / 2.0F;
        float y1 = centerY + sizeY / 2.0F;
        float z0 = centerZ - sizeZ / 2.0F;
        float z1 = centerZ + sizeZ / 2.0F;
        PoseStack.Pose pose = poseStack.last();

        quad(buffer, pose, packedLight, packedOverlay,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.0F, 0.0F, 1.0F, color);
        quad(buffer, pose, packedLight, packedOverlay,
                x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.0F, 0.0F, -1.0F, color);
        quad(buffer, pose, packedLight, packedOverlay,
                x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1.0F, 0.0F, 0.0F, color);
        quad(buffer, pose, packedLight, packedOverlay,
                x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1.0F, 0.0F, 0.0F, color);
        quad(buffer, pose, packedLight, packedOverlay,
                x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0.0F, -1.0F, 0.0F, color);
        quad(buffer, pose, packedLight, packedOverlay,
                x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0.0F, 1.0F, 0.0F, color);
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose,
                             int packedLight, int packedOverlay,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float normalX, float normalY, float normalZ, int color) {
        vertex(buffer, pose, ax, ay, az, 0.0F, 0.0F,
                packedLight, packedOverlay, normalX, normalY, normalZ, color);
        vertex(buffer, pose, bx, by, bz, 1.0F, 0.0F,
                packedLight, packedOverlay, normalX, normalY, normalZ, color);
        vertex(buffer, pose, cx, cy, cz, 1.0F, 1.0F,
                packedLight, packedOverlay, normalX, normalY, normalZ, color);
        vertex(buffer, pose, dx, dy, dz, 0.0F, 1.0F,
                packedLight, packedOverlay, normalX, normalY, normalZ, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               int packedLight, int packedOverlay,
                               float normalX, float normalY, float normalZ) {
        vertex(buffer, pose, x, y, z, u, v, packedLight, packedOverlay,
                normalX, normalY, normalZ, -1);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               int packedLight, int packedOverlay,
                               float normalX, float normalY, float normalZ, int color) {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, normalX, normalY, normalZ);
    }

    private static float[] faceNormal(float[] a, float[] b, float[] c) {
        float edgeOneX = b[0] - a[0];
        float edgeOneY = b[1] - a[1];
        float edgeOneZ = b[2] - a[2];
        float edgeTwoX = c[0] - a[0];
        float edgeTwoY = c[1] - a[1];
        float edgeTwoZ = c[2] - a[2];
        float normalX = edgeOneY * edgeTwoZ - edgeOneZ * edgeTwoY;
        float normalY = edgeOneZ * edgeTwoX - edgeOneX * edgeTwoZ;
        float normalZ = edgeOneX * edgeTwoY - edgeOneY * edgeTwoX;
        float length = (float) Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
        return new float[]{normalX / length, normalY / length, normalZ / length};
    }

    private static float[][] diamondRing(float y, float radius) {
        return new float[][]{
                {0.0F, y, -radius},
                {radius, y, 0.0F},
                {0.0F, y, radius},
                {-radius, y, 0.0F}
        };
    }

    private static float[][] netherStarRing(float z) {
        return new float[][]{
                {0.0F, -1.55F, z},
                {0.38F, -0.38F, z},
                {1.55F, 0.0F, z},
                {0.38F, 0.38F, z},
                {0.0F, 1.55F, z},
                {-0.38F, 0.38F, z},
                {-1.55F, 0.0F, z},
                {-0.38F, -0.38F, z}
        };
    }

    private static float modelY(float authoredY) {
        return MODEL_Y_ORIGIN - authoredY;
    }

    public enum CoreStyle {
        FACETED_GEM,
        NETHER_STAR
    }

    public enum ShaftStyle {
        TEXTURED_ROD,
        BLAZE_PALETTE_ROD
    }

    public record MaterialSet(ResourceLocation coreTexture,
                              ResourceLocation ringTexture,
                              ResourceLocation shaftTexture,
                              CoreStyle coreStyle,
                              ShaftStyle shaftStyle) {
    }
}
