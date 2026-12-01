package com.hkin.programmable_staff.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;

/**
 * Straight apprentice staff based on USER_AREA/res/apprentice_staff_blockbench_v3.
 * The shaft and grip are each one continuous sixteen-sided rod. The two stabilizer rings and
 * the mana crystal keep separate pivots so their client-only animation never
 * touches item data or spell logic.
 */
public class ApprenticeStaffModel extends Model {
    private static final float MODEL_Y_ORIGIN = 32.0F;
    private static final float MODEL_PIXEL_SCALE = 1.0F / 16.0F;
    private static final float DEG_TO_RAD = (float) Math.PI / 180.0F;
    private static final float CRYSTAL_BODY_RADIUS = 0.99F;
    private static final float CRYSTAL_TIP_RADIUS = 0.12F;
    private static final float[][] CRYSTAL_TOP = createDiamondRing(-1.45F, CRYSTAL_TIP_RADIUS);
    private static final float[][] CRYSTAL_UPPER = createDiamondRing(-0.70F, CRYSTAL_BODY_RADIUS);
    private static final float[][] CRYSTAL_LOWER = createDiamondRing(0.70F, CRYSTAL_BODY_RADIUS);
    private static final float[][] CRYSTAL_BOTTOM = createDiamondRing(1.45F, CRYSTAL_TIP_RADIUS);

    private final ModelPart body;
    private final ModelPart grip;
    private final ModelPart metal;
    private final ModelPart outerRing;
    private final ModelPart innerRing;
    private final ModelPart outerEnergy;
    private final ModelPart innerEnergy;
    private final ModelPart crystal;
    private float chantProgress;
    private float animationSeconds;

    public ApprenticeStaffModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        ModelPart main = root.getChild("main");
        this.body = main.getChild("body");
        this.grip = main.getChild("grip");
        this.metal = main.getChild("metal");
        this.outerRing = main.getChild("outer_ring");
        this.innerRing = main.getChild("inner_ring");
        this.outerEnergy = main.getChild("outer_energy");
        this.innerEnergy = main.getChild("inner_energy");
        this.crystal = main.getChild("crystal");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create(), PartPose.ZERO);

        PartDefinition body = main.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        FacetedShaftGeometry.add(body, "straight_wood_shaft", 0, 0,
                0.0F, MODEL_Y_ORIGIN - 14.80F, 0.0F, 1.25F / 2.0F, 28.50F);

        PartDefinition grip = main.addOrReplaceChild("grip", CubeListBuilder.create(), PartPose.ZERO);
        FacetedShaftGeometry.add(grip, "leather_grip", 16, 0,
                0.0F, MODEL_Y_ORIGIN - 4.50F, 0.0F, 2.05F / 2.0F, 6.30F);

        PartDefinition metal = main.addOrReplaceChild("metal", CubeListBuilder.create(), PartPose.ZERO);
        addCollar(metal, "pommel", 0.0F, 0.75F, 0.0F, 1.08F, 0.24F, 0.34F, 32, 0);
        addCollar(metal, "grip_collar", 0.0F, 8.0F, 0.0F, 1.02F, 0.22F, 0.32F, 32, 0);
        addCollar(metal, "emitter_collar", 0.0F, 28.85F, 0.0F, 0.76F, 0.22F, 0.30F, 32, 0);
        FacetedShaftGeometry.addCapped(metal, "core_pedestal", 32, 0,
                0.0F, MODEL_Y_ORIGIN - 29.55F, 0.0F, 2.05F / 2.0F, 1.0F);

        PartDefinition outerRing = main.addOrReplaceChild("outer_ring", CubeListBuilder.create(),
                pivotPose(33.0F, 68.0F, 0.0F, 18.0F));
        addRing(outerRing, "outer_segment", 2.85F, 0.34F, 0.40F, 16, 32, 0);

        PartDefinition innerRing = main.addOrReplaceChild("inner_ring", CubeListBuilder.create(),
                pivotPose(33.0F, 18.0F, 0.0F, 72.0F));
        addRing(innerRing, "inner_segment", 2.30F, 0.26F, 0.32F, 14, 32, 0);

        PartDefinition outerEnergy = main.addOrReplaceChild("outer_energy", CubeListBuilder.create(),
                pivotPose(33.0F, 68.0F, 0.0F, 18.0F));
        addEnergyNode(outerEnergy, "node_a", 2.60F, -0.48F, 0.0F, 0.46F);
        addEnergyNode(outerEnergy, "node_b", -1.85F, 1.15F, 0.0F, 0.40F);
        addEnergyNode(outerEnergy, "node_c", -0.42F, -2.05F, 0.0F, 0.36F);

        PartDefinition innerEnergy = main.addOrReplaceChild("inner_energy", CubeListBuilder.create(),
                pivotPose(33.0F, 18.0F, 0.0F, 72.0F));
        addEnergyNode(innerEnergy, "particle_n", 0.0F, -1.75F, 0.0F, 0.24F);
        addEnergyNode(innerEnergy, "particle_s", 0.0F, 1.75F, 0.0F, 0.24F);
        addEnergyNode(innerEnergy, "particle_e", 1.75F, 0.0F, 0.0F, 0.24F);
        addEnergyNode(innerEnergy, "particle_w", -1.75F, 0.0F, 0.0F, 0.24F);

        // The crystal is rendered below as one continuous faceted mesh. Keeping only
        // this pivot here preserves its independent rotation without cuboid seams.
        main.addOrReplaceChild("crystal", CubeListBuilder.create(),
                PartPose.offset(0.0F, MODEL_Y_ORIGIN - 33.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public void setupAnimation(float seconds) {
        setupAnimation(seconds, 0.0F);
    }

    public void setupAnimation(float seconds, float chantProgress) {
        this.animationSeconds = seconds;
        this.chantProgress = chantProgress;
        float chargeRotation = chantProgress * chantProgress * 720.0F;
        float outerAngle = (seconds * 42.0F + chargeRotation) * DEG_TO_RAD;
        float innerAngle = (seconds * -58.0F - chargeRotation * 1.25F) * DEG_TO_RAD;
        this.outerRing.yRot = outerAngle;
        this.outerEnergy.yRot = outerAngle;
        this.innerRing.yRot = innerAngle;
        this.innerEnergy.yRot = innerAngle;
        this.crystal.yRot = (seconds * 24.0F + chargeRotation * 0.55F) * DEG_TO_RAD;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.grip.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.metal.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.outerRing.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.innerRing.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.outerEnergy.render(poseStack, buffer, LightTexture.FULL_BRIGHT, packedOverlay, color);
        this.innerEnergy.render(poseStack, buffer, LightTexture.FULL_BRIGHT, packedOverlay, color);
        poseStack.pushPose();
        this.crystal.translateAndRotate(poseStack);
        // ModelPart cubes convert model pixels to world units internally. This
        // custom mesh must apply the same conversion explicitly.
        poseStack.scale(MODEL_PIXEL_SCALE, MODEL_PIXEL_SCALE, MODEL_PIXEL_SCALE);
        float glowScale = 1.0F + this.chantProgress
                * (0.08F + 0.025F * (float) Math.sin(this.animationSeconds * 10.0F));
        poseStack.scale(glowScale, glowScale, glowScale);
        int crystalLight = this.chantProgress > 0.0F ? LightTexture.FULL_BRIGHT : packedLight;
        renderCrystalMesh(poseStack, buffer, crystalLight, packedOverlay, color);
        poseStack.popPose();
    }

    private static void addCenteredBox(PartDefinition parent, String name, int u, int v,
                                       float centerX, float centerY, float centerZ,
                                       float sizeX, float sizeY, float sizeZ) {
        parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v)
                        .addBox(-sizeX / 2.0F, -sizeY / 2.0F, -sizeZ / 2.0F,
                                sizeX, sizeY, sizeZ, new CubeDeformation(0.0F)),
                PartPose.offset(centerX, MODEL_Y_ORIGIN - centerY, centerZ));
    }

    private static PartPose pivotPose(float centerY, float rotationX, float rotationY, float rotationZ) {
        return PartPose.offsetAndRotation(0.0F, MODEL_Y_ORIGIN - centerY, 0.0F,
                rotationX * DEG_TO_RAD, rotationY * DEG_TO_RAD, rotationZ * DEG_TO_RAD);
    }

    private static void addCollar(PartDefinition parent, String prefix,
                                  float centerX, float centerY, float centerZ,
                                  float radius, float thickness, float depth, int u, int v) {
        int segments = 8;
        float length = (2.0F * (float) Math.PI * radius / segments) * 0.94F;
        for (int index = 0; index < segments; index++) {
            float angle = (2.0F * (float) Math.PI * index) / segments;
            float x = centerX + (float) Math.cos(angle) * radius;
            float z = centerZ + (float) Math.sin(angle) * radius;
            parent.addOrReplaceChild(prefix + "_" + index, CubeListBuilder.create().texOffs(u, v)
                            .addBox(-length / 2.0F, -thickness / 2.0F, -depth / 2.0F,
                                    length, thickness, depth, new CubeDeformation(0.0F)),
                    PartPose.offsetAndRotation(x, MODEL_Y_ORIGIN - centerY, z,
                            0.0F, angle + ((float) Math.PI / 2.0F), 0.0F));
        }
    }

    private static void addRing(PartDefinition parent, String prefix, float radius,
                                float thickness, float depth, int segments, int u, int v) {
        float length = (2.0F * (float) Math.PI * radius / segments) * 0.93F;
        for (int index = 0; index < segments; index++) {
            float angle = (2.0F * (float) Math.PI * index) / segments;
            float x = (float) Math.cos(angle) * radius;
            float y = (float) Math.sin(angle) * radius;
            parent.addOrReplaceChild(prefix + "_" + index, CubeListBuilder.create().texOffs(u, v)
                            .addBox(-length / 2.0F, -thickness / 2.0F, -depth / 2.0F,
                                    length, thickness, depth, new CubeDeformation(0.0F)),
                    PartPose.offsetAndRotation(x, y, 0.0F, 0.0F, 0.0F,
                            angle + ((float) Math.PI / 2.0F)));
        }
    }

    private static void addEnergyNode(PartDefinition parent, String name,
                                      float centerX, float centerY, float centerZ, float size) {
        parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(48, 32)
                        .addBox(-size / 2.0F, -size / 2.0F, -size / 2.0F,
                                size, size, size, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(centerX, centerY, centerZ,
                        0.0F, 45.0F * DEG_TO_RAD, 45.0F * DEG_TO_RAD));
    }

    private static float[][] createDiamondRing(float y, float radius) {
        return new float[][]{
                {0.0F, y, -radius},
                {radius, y, 0.0F},
                {0.0F, y, radius},
                {-radius, y, 0.0F}
        };
    }

    private static void renderCrystalMesh(PoseStack poseStack, VertexConsumer buffer,
                                          int packedLight, int packedOverlay, int color) {
        PoseStack.Pose pose = poseStack.last();

        renderCrystalFace(buffer, pose, packedLight, packedOverlay, color,
                CRYSTAL_TOP[0], CRYSTAL_TOP[1], CRYSTAL_TOP[2], CRYSTAL_TOP[3], 0);

        for (int index = 0; index < 4; index++) {
            int next = (index + 1) % 4;
            renderCrystalFace(buffer, pose, packedLight, packedOverlay, color,
                    CRYSTAL_TOP[index], CRYSTAL_UPPER[index],
                    CRYSTAL_UPPER[next], CRYSTAL_TOP[next], index);
            renderCrystalFace(buffer, pose, packedLight, packedOverlay, color,
                    CRYSTAL_UPPER[index], CRYSTAL_LOWER[index],
                    CRYSTAL_LOWER[next], CRYSTAL_UPPER[next], index);
            renderCrystalFace(buffer, pose, packedLight, packedOverlay, color,
                    CRYSTAL_LOWER[index], CRYSTAL_BOTTOM[index],
                    CRYSTAL_BOTTOM[next], CRYSTAL_LOWER[next], index);
        }

        renderCrystalFace(buffer, pose, packedLight, packedOverlay, color,
                CRYSTAL_BOTTOM[0], CRYSTAL_BOTTOM[3], CRYSTAL_BOTTOM[2], CRYSTAL_BOTTOM[1], 2);
    }

    private static void renderCrystalFace(VertexConsumer buffer, PoseStack.Pose pose,
                                          int packedLight, int packedOverlay, int color,
                                          float[] a, float[] b, float[] c, float[] d,
                                          int textureCell) {
        float edgeOneX = b[0] - a[0];
        float edgeOneY = b[1] - a[1];
        float edgeOneZ = b[2] - a[2];
        float edgeTwoX = c[0] - a[0];
        float edgeTwoY = c[1] - a[1];
        float edgeTwoZ = c[2] - a[2];
        float normalX = edgeOneY * edgeTwoZ - edgeOneZ * edgeTwoY;
        float normalY = edgeOneZ * edgeTwoX - edgeOneX * edgeTwoZ;
        float normalZ = edgeOneX * edgeTwoY - edgeOneY * edgeTwoX;
        float normalLength = (float) Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
        normalX /= normalLength;
        normalY /= normalLength;
        normalZ /= normalLength;

        int cellX = 32 + (textureCell % 2) * 16;
        int cellY = 16 + (textureCell / 2) * 16;
        float u0 = cellX / 64.0F;
        float u1 = (cellX + 15.0F) / 64.0F;
        float v0 = cellY / 64.0F;
        float v1 = (cellY + 15.0F) / 64.0F;

        crystalVertex(buffer, pose, color, packedLight, packedOverlay, a, u0, v0, normalX, normalY, normalZ);
        crystalVertex(buffer, pose, color, packedLight, packedOverlay, b, u1, v0, normalX, normalY, normalZ);
        crystalVertex(buffer, pose, color, packedLight, packedOverlay, c, u1, v1, normalX, normalY, normalZ);
        crystalVertex(buffer, pose, color, packedLight, packedOverlay, d, u0, v1, normalX, normalY, normalZ);
    }

    private static void crystalVertex(VertexConsumer buffer, PoseStack.Pose pose, int color,
                                      int packedLight, int packedOverlay, float[] vertex, float u, float v,
                                      float normalX, float normalY, float normalZ) {
        buffer.addVertex(pose, vertex[0], vertex[1], vertex[2])
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, normalX, normalY, normalZ);
    }
}
