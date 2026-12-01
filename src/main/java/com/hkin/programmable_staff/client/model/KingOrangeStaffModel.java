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
import net.minecraft.client.renderer.RenderType;

public class KingOrangeStaffModel extends Model {
    private final ModelPart main;

    public KingOrangeStaffModel(ModelPart root) {
        super(RenderType::entitySolid);
        this.main = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create(),
                PartPose.offset(8.0F, 24.0F, -8.0F));
        main.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(17, 30).addBox(-11.0F, -68.0F, 7.0F, 4.0F, 2.0F, 11.0F, new CubeDeformation(0.0F))
                        .texOffs(17, 45).addBox(-11.0F, -52.0F, 7.0F, 4.0F, 2.0F, 11.0F, new CubeDeformation(0.0F))
                        .texOffs(17, 2).mirror().addBox(-11.0F, -72.0F, 7.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false)
                        .texOffs(17, 12).addBox(-11.0F, -66.0F, 16.0F, 4.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);
        PartDefinition shaft = main.addOrReplaceChild("shaft", CubeListBuilder.create(), PartPose.ZERO);
        FacetedShaftGeometry.add(shaft, "shaft", 0, 2,
                -9.0F, -21.0F, 9.0F, 2.0F, 58.0F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.main.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
