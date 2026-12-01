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

import java.util.List;

/**
 * Runtime cuboid models for the five role-based staffs introduced in 0.7.0.
 * The geometry mirrors USER_AREA/res/staff_model_redesign_v2 and deliberately
 * keeps one continuous main spine between the grip and head socket.
 */
public class ModularStaffModel extends Model {
    // KingOrangeStaffModel places its main part at Y=24 and its shaft ends at local Y=8,
    // so the held-item grip anchor is effectively Y=32. Matching that anchor keeps the
    // pommel inside the player's hand instead of leaving the whole model floating beside it.
    private static final float MODEL_Y_ORIGIN = 32.0F;

    private final List<RenderedPart> renderedParts;
    private float chantProgress;
    private float animationSeconds;

    public ModularStaffModel(ModelPart root, Style style) {
        super(RenderType::entitySolid);
        ModelPart main = root.getChild("main");
        this.renderedParts = style.parts().stream()
                .map(spec -> new RenderedPart(main.getChild(spec.name()), spec.color(), spec.emissive()))
                .toList();
    }

    public static LayerDefinition createBodyLayer(Style style) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create(), PartPose.ZERO);
        for (PartSpec spec : style.parts()) {
            PartPose pose = PartPose.offsetAndRotation(spec.centerX(), MODEL_Y_ORIGIN - spec.centerY(), spec.centerZ(),
                    radians(spec.rotationX()), radians(spec.rotationY()), radians(spec.rotationZ()));
            if (isRoundShaft(spec.name())) {
                PartDefinition shaft = main.addOrReplaceChild(spec.name(), CubeListBuilder.create(), pose);
                FacetedShaftGeometry.add(shaft, spec.name(), 0, 0,
                        0.0F, 0.0F, 0.0F, spec.sizeX() / 2.0F, spec.sizeY());
            } else if (isRoundPedestal(spec.name())) {
                PartDefinition pedestal = main.addOrReplaceChild(spec.name(), CubeListBuilder.create(), pose);
                float radius = (spec.sizeX() + spec.sizeZ()) / 4.0F;
                FacetedShaftGeometry.addCapped(pedestal, spec.name(), 0, 0,
                        0.0F, 0.0F, 0.0F, radius, spec.sizeY());
            } else {
                main.addOrReplaceChild(spec.name(), CubeListBuilder.create()
                                .texOffs(0, 0)
                                .addBox(-spec.sizeX() / 2.0F, -spec.sizeY() / 2.0F, -spec.sizeZ() / 2.0F,
                                        spec.sizeX(), spec.sizeY(), spec.sizeZ(), new CubeDeformation(0.0F)),
                        pose);
            }
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    public void setupAnimation(float seconds, float chantProgress) {
        this.animationSeconds = seconds;
        this.chantProgress = chantProgress;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, int color) {
        for (RenderedPart renderedPart : this.renderedParts) {
            int partLight = renderedPart.emissive() && this.chantProgress > 0.0F
                    ? LightTexture.FULL_BRIGHT
                    : packedLight;
            ModelPart part = renderedPart.part();
            float glowScale = renderedPart.emissive()
                    ? 1.0F + this.chantProgress
                    * (0.07F + 0.025F * (float) Math.sin(this.animationSeconds * 10.0F))
                    : 1.0F;
            part.xScale = glowScale;
            part.yScale = glowScale;
            part.zScale = glowScale;
            part.render(poseStack, buffer, partLight, packedOverlay, renderedPart.color());
            part.xScale = 1.0F;
            part.yScale = 1.0F;
            part.zScale = 1.0F;
        }
    }

    private static boolean isRoundShaft(String name) {
        return name.equals("grip") || name.equals("main_spine");
    }

    private static boolean isRoundPedestal(String name) {
        return name.equals("core_pedestal")
                || name.equals("frame_base")
                || name.equals("armor_socket")
                || name.equals("reservoir_base")
                || name.equals("offset_socket");
    }

    private static float radians(float degrees) {
        return degrees * ((float) Math.PI / 180.0F);
    }

    public enum Style {
        GALE(galeParts()),
        WEAVER(weaverParts()),
        SIEGE(siegeParts()),
        CONDUIT(conduitParts()),
        CHAOS(chaosParts());

        private final List<PartSpec> parts;

        Style(List<PartSpec> parts) {
            this.parts = parts;
        }

        public List<PartSpec> parts() {
            return this.parts;
        }
    }

    private static List<PartSpec> galeParts() {
        return List.of(
                rotated("pommel", 0, 1.0F, 0, 3.8F, 2.0F, 3.8F, 0, 45, 0, 0xFF183777),
                part("grip", 0, 5.0F, 0, 3.0F, 6.2F, 3.0F, 0xFFD7E0DF),
                part("grip_band", 0, 6.2F, 0, 3.8F, 1.0F, 3.8F, 0xFF2B78C7),
                part("main_spine", 0, 17.0F, 0, 2.6F, 20.0F, 2.6F, 0xFFBCCBD1),
                emissive("wind_inlay", 0, 17.0F, 1.55F, 0.75F, 15.0F, 0.55F, 0xFF28D5EB),
                part("shaft_band_lower", 0, 10.0F, 0, 3.3F, 0.8F, 3.3F, 0xFF2863A6),
                part("shaft_band_upper", 0, 23.2F, 0, 3.3F, 0.8F, 3.3F, 0xFF2863A6),
                part("core_pedestal", 0, 27.0F, 0, 4.8F, 2.5F, 4.2F, 0xFF2D568F),
                part("pedestal_neck", 0, 29.0F, 0, 2.8F, 2.0F, 2.8F, 0xFFE6ECE7),
                rotatedEmissive("wind_core", 0, 31.2F, 0, 4.0F, 4.0F, 4.0F, 0, 45, 0, 0xFF34DDEB),
                part("core_cap", 0, 33.4F, 0, 4.5F, 0.9F, 4.5F, 0xFFE7ECE5),
                rotated("left_frame", -3.0F, 33.2F, 0, 1.1F, 8.5F, 2.0F, 0, 0, -15, 0xFFE7ECE5),
                rotated("right_frame", 3.0F, 33.2F, 0, 1.1F, 8.5F, 2.0F, 0, 0, 15, 0xFFE7ECE5),
                rotated("left_wing", -4.0F, 36.0F, 0.2F, 0.7F, 4.2F, 2.1F, 0, 0, -20, 0xFF247AC7),
                rotated("right_wing", 4.0F, 36.0F, 0.2F, 0.7F, 4.2F, 2.1F, 0, 0, 20, 0xFF247AC7)
        );
    }

    private static List<PartSpec> weaverParts() {
        return List.of(
                rotated("pommel", 0, 1.0F, 0, 4.0F, 2.0F, 4.0F, 0, 45, 0, 0xFF422354),
                part("grip", 0, 5.0F, 0, 3.2F, 6.2F, 3.2F, 0xFF76502E),
                part("grip_band", 0, 6.4F, 0, 4.0F, 1.0F, 4.0F, 0xFFC59B44),
                part("main_spine", 0, 17.0F, 0, 3.0F, 20.0F, 3.0F, 0xFF56306C),
                emissive("rune_channel", 0, 17.0F, 1.75F, 0.8F, 15.5F, 0.55F, 0xFFE7BD4E),
                rotated("loom_band_lower", 0, 11.0F, 0, 4.0F, 0.9F, 4.0F, 0, 45, 0, 0xFFB88B35),
                rotated("loom_band_upper", 0, 22.0F, 0, 4.0F, 0.9F, 4.0F, 0, 45, 0, 0xFFB88B35),
                part("frame_base", 0, 27.0F, 0, 7.0F, 2.2F, 4.0F, 0xFFBD9139),
                part("frame_neck", 0, 28.6F, 0, 3.0F, 2.0F, 3.0F, 0xFF5A326F),
                rotatedEmissive("rune_core", 0, 32.0F, 0, 3.8F, 3.8F, 3.8F, 20, 45, 20, 0xFFBD5BE8),
                part("frame_left", -3.0F, 32.0F, 0, 1.0F, 8.0F, 2.0F, 0xFFD4B45B),
                part("frame_right", 3.0F, 32.0F, 0, 1.0F, 8.0F, 2.0F, 0xFFD4B45B),
                part("frame_top", 0, 36.0F, 0, 7.0F, 1.0F, 2.0F, 0xFFD4B45B),
                part("left_rune_plate", -4.0F, 32.0F, 0, 1.8F, 3.0F, 0.8F, 0xFF784394),
                part("right_rune_plate", 4.0F, 32.0F, 0, 1.8F, 3.0F, 0.8F, 0xFF784394)
        );
    }

    private static List<PartSpec> siegeParts() {
        return List.of(
                part("pommel", 0, 1.0F, 0, 5.0F, 2.0F, 5.0F, 0xFF25282D),
                part("grip", 0, 5.0F, 0, 4.2F, 6.2F, 4.2F, 0xFF49382E),
                part("grip_guard", 0, 7.6F, 0, 5.8F, 1.2F, 5.8F, 0xFF6C7077),
                part("main_spine", 0, 17.0F, 0, 4.2F, 20.0F, 4.2F, 0xFF30343B),
                part("shaft_face", 0, 17.0F, 2.3F, 2.3F, 14.5F, 0.6F, 0xFF8E3D24),
                part("band_a", 0, 11.0F, 0, 4.8F, 1.3F, 4.8F, 0xFF797F86),
                part("band_b", 0, 22.5F, 0, 4.8F, 1.3F, 4.8F, 0xFF797F86),
                part("armor_socket", 0, 27.0F, 0, 7.2F, 3.2F, 6.0F, 0xFF454A50),
                part("socket_left", -4.3F, 27.0F, 0, 2.0F, 2.4F, 4.5F, 0xFF777D83),
                part("socket_right", 4.3F, 27.0F, 0, 2.0F, 2.4F, 4.5F, 0xFF777D83),
                emissive("furnace_core", 0, 30.5F, 0, 4.8F, 4.8F, 4.8F, 0xFFD45526),
                part("core_front_bar", 0, 30.5F, 2.8F, 6.0F, 1.0F, 0.8F, 0xFF25282D),
                part("hammer_neck", 0, 33.5F, 0, 4.8F, 3.5F, 4.8F, 0xFF444950),
                part("hammer_body", 0, 36.0F, 0, 12.0F, 3.8F, 5.8F, 0xFF363B42),
                part("hammer_left", -7.0F, 36.0F, 0, 3.0F, 5.2F, 6.4F, 0xFF6E747B),
                part("hammer_right", 7.0F, 36.0F, 0, 3.0F, 5.2F, 6.4F, 0xFF6E747B),
                emissive("impact_rune", 0, 36.0F, 3.2F, 4.0F, 2.0F, 0.8F, 0xFFFF7A2E)
        );
    }

    private static List<PartSpec> conduitParts() {
        return List.of(
                rotated("pommel", 0, 1.0F, 0, 3.8F, 2.0F, 3.8F, 0, 45, 0, 0xFF174F59),
                part("grip", 0, 5.0F, 0, 3.2F, 6.2F, 3.2F, 0xFFB8AA76),
                emissive("grip_inlay", 0, 5.0F, 1.85F, 1.2F, 4.4F, 0.55F, 0xFF2DD5C4),
                part("main_spine", 0, 17.0F, 0, 3.0F, 20.0F, 3.0F, 0xFF23656A),
                part("left_pipe", -1.8F, 17.0F, 0, 0.8F, 16.0F, 1.2F, 0xFF55A7A4),
                part("right_pipe", 1.8F, 17.0F, 0, 0.8F, 16.0F, 1.2F, 0xFF83CBBD),
                emissive("flow_line", 0, 17.0F, 1.75F, 0.65F, 15.0F, 0.55F, 0xFF27E3D1),
                part("lower_valve", 0, 11.0F, 0, 5.2F, 1.0F, 4.0F, 0xFFAA9D69),
                part("upper_valve", 0, 23.0F, 0, 5.2F, 1.0F, 4.0F, 0xFFAA9D69),
                part("reservoir_base", 0, 27.0F, 0, 6.0F, 2.2F, 4.8F, 0xFFB7AA72),
                part("reservoir_neck", 0, 28.6F, 0, 3.0F, 2.0F, 3.0F, 0xFF23656A),
                emissive("reservoir", 0, 31.5F, 0, 4.8F, 5.0F, 4.0F, 0xFF2BC7C3),
                part("reservoir_cap", 0, 34.2F, 0, 5.4F, 1.0F, 4.6F, 0xFFD5CB98),
                rotated("left_frame", -3.5F, 32.5F, 0, 1.0F, 8.0F, 2.0F, 0, 0, -10, 0xFF469D9E),
                rotated("right_frame", 3.5F, 32.5F, 0, 1.0F, 8.0F, 2.0F, 0, 0, 10, 0xFF469D9E),
                part("top_bridge", 0, 36.2F, 0, 7.8F, 1.0F, 2.0F, 0xFFD8CF9F)
        );
    }

    private static List<PartSpec> chaosParts() {
        return List.of(
                rotated("pommel", 0, 1.0F, 0, 4.2F, 2.0F, 4.2F, 0, 45, 0, 0xFF30213F),
                part("grip", 0, 5.0F, 0, 3.2F, 6.2F, 3.2F, 0xFF6F3D29),
                rotated("crooked_grip_shell", 0.7F, 5.0F, 0.3F, 1.2F, 4.5F, 3.8F, 0, 0, 8, 0xFF684080),
                part("main_spine", 0, 17.0F, 0, 3.0F, 20.0F, 3.0F, 0xFF292036),
                rotated("shell_lower", 0.8F, 12.0F, 0.3F, 1.5F, 6.0F, 3.8F, 0, 0, 10, 0xFF784393),
                rotated("shell_middle", -0.8F, 17.0F, -0.2F, 1.5F, 5.5F, 3.8F, 0, 0, -12, 0xFF325A83),
                rotated("shell_upper", 0.9F, 22.0F, 0.2F, 1.5F, 5.5F, 3.8F, 0, 0, 12, 0xFFA45D31),
                rotated("offset_socket", 0, 27.0F, 0, 7.0F, 2.4F, 4.0F, 0, 0, 7, 0xFF6C3D84),
                rotated("left_support", -2.7F, 29.0F, 0, 1.2F, 4.0F, 2.0F, 0, 0, -12, 0xFF9E5C31),
                rotated("right_support", 2.7F, 29.0F, 0, 1.2F, 4.0F, 2.0F, 0, 0, 12, 0xFF3D7898),
                rotatedEmissive("core_a", -1.2F, 31.5F, 0.4F, 3.3F, 3.3F, 3.3F, 20, 35, 15, 0xFFE04B78),
                rotatedEmissive("core_b", 2.0F, 32.2F, -0.4F, 2.4F, 2.4F, 2.4F, 35, 15, 35, 0xFF33C5D9),
                rotated("long_frame", -2.8F, 35.0F, 0, 1.2F, 8.0F, 2.0F, 0, 0, -14, 0xFF603879),
                rotated("short_frame", 3.0F, 34.0F, 0, 1.4F, 6.0F, 2.0F, 0, 0, 16, 0xFFB96B35),
                rotated("top_bridge", 0, 38.0F, 0, 6.5F, 1.2F, 2.0F, 0, 0, -8, 0xFF49305E),
                rotatedEmissive("crown_shard", 2.2F, 39.6F, 0, 2.0F, 3.0F, 2.0F, 15, 15, 22, 0xFFE04B78)
        );
    }

    private static PartSpec part(String name, float centerX, float centerY, float centerZ,
                                 float sizeX, float sizeY, float sizeZ, int color) {
        return new PartSpec(name, centerX, centerY, centerZ, sizeX, sizeY, sizeZ,
                0, 0, 0, color, false);
    }

    private static PartSpec emissive(String name, float centerX, float centerY, float centerZ,
                                     float sizeX, float sizeY, float sizeZ, int color) {
        return new PartSpec(name, centerX, centerY, centerZ, sizeX, sizeY, sizeZ,
                0, 0, 0, color, true);
    }

    private static PartSpec rotated(String name, float centerX, float centerY, float centerZ,
                                    float sizeX, float sizeY, float sizeZ,
                                    float rotationX, float rotationY, float rotationZ, int color) {
        return new PartSpec(name, centerX, centerY, centerZ, sizeX, sizeY, sizeZ,
                rotationX, rotationY, rotationZ, color, false);
    }

    private static PartSpec rotatedEmissive(String name, float centerX, float centerY, float centerZ,
                                            float sizeX, float sizeY, float sizeZ,
                                            float rotationX, float rotationY, float rotationZ, int color) {
        return new PartSpec(name, centerX, centerY, centerZ, sizeX, sizeY, sizeZ,
                rotationX, rotationY, rotationZ, color, true);
    }

    private record PartSpec(String name, float centerX, float centerY, float centerZ,
                            float sizeX, float sizeY, float sizeZ,
                            float rotationX, float rotationY, float rotationZ,
                            int color, boolean emissive) {
    }

    private record RenderedPart(ModelPart part, int color, boolean emissive) {
    }
}
