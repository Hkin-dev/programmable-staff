package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.client.model.KingOrangeStaffModel;
import com.hkin.programmable_staff.client.model.ProgrammableStaffModelLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class TestStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "textures/entity/king_orange_staff.png");
    private static final ResourceLocation INVENTORY_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "textures/item/test_staff_thumbnail.png");
    private static final RenderType INVENTORY_RENDER_TYPE = RenderType.entityCutoutNoCull(INVENTORY_TEXTURE);

    private final KingOrangeStaffModel staffModel;
    private final BlockRenderDispatcher blockRenderer = Minecraft.getInstance().getBlockRenderer();

    public TestStaffItemRenderer(EntityModelSet entityModelSet) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), entityModelSet);
        this.staffModel = new KingOrangeStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.KING_ORANGE_STAFF));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (displayContext == ItemDisplayContext.GUI) {
            renderInventoryThumbnail(stack, poseStack, buffer, packedLight);
            return;
        }

        float seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        float chantProgress;
        poseStack.pushPose();
        chantProgress = StaffRenderAnimation.apply(poseStack, stack, displayContext, seconds);

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-180.0F));
        poseStack.translate(-0.5F, 0.0F, 0.5F);
        poseStack.scale(0.6875F, 0.6875F, 0.6875F);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffer, this.staffModel.renderType(TEXTURE), false, stack.hasFoil());
        this.staffModel.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.pushPose();
        float corePulse = 1.0F + chantProgress
                * (0.08F + 0.025F * (float) Math.sin(seconds * 10.0F));
        poseStack.scale(0.6F * corePulse, 0.6F * corePulse, 0.6F * corePulse);
        poseStack.translate(0.4F, 2.0F, 0.4F);
        int coreLight = chantProgress > 0.0F ? LightTexture.FULL_BRIGHT : packedLight;
        this.blockRenderer.renderSingleBlock(Blocks.COMMAND_BLOCK.defaultBlockState(), poseStack, buffer, coreLight, packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void renderInventoryThumbnail(ItemStack stack, PoseStack poseStack,
                                                 MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(1.05F, 1.05F, 1.0F);
        poseStack.translate(-0.5F, -0.5F, 0.0F);

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer, INVENTORY_RENDER_TYPE, false, stack.hasFoil());
        thumbnailVertex(consumer, pose, packedLight, 0.0F, 0.0F, 0.0F, 1.0F);
        thumbnailVertex(consumer, pose, packedLight, 1.0F, 0.0F, 1.0F, 1.0F);
        thumbnailVertex(consumer, pose, packedLight, 1.0F, 1.0F, 1.0F, 0.0F);
        thumbnailVertex(consumer, pose, packedLight, 0.0F, 1.0F, 0.0F, 0.0F);
        poseStack.popPose();
    }

    private static void thumbnailVertex(VertexConsumer consumer, PoseStack.Pose pose, int packedLight,
                                        float x, float y, float u, float v) {
        consumer.addVertex(pose, x, y, 0.0F)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(packedLight)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }
}
