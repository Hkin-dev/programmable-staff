package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.client.model.ApprenticeStaffModel;
import com.hkin.programmable_staff.client.model.ProgrammableStaffModelLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ApprenticeStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "textures/entity/apprentice_staff.png");
    private static final ResourceLocation INVENTORY_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "textures/item/apprentice_staff_thumbnail.png");
    private static final RenderType INVENTORY_RENDER_TYPE = RenderType.entityCutoutNoCull(INVENTORY_TEXTURE);
    private static final float FIRST_PERSON_GRIP_ANCHOR_Y = 27.50F / 16.0F;

    private final ApprenticeStaffModel model;

    public ApprenticeStaffItemRenderer(EntityModelSet entityModelSet) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), entityModelSet);
        this.model = new ApprenticeStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.APPRENTICE_STAFF));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (displayContext == ItemDisplayContext.GUI) {
            renderInventoryThumbnail(stack, poseStack, buffer, packedLight);
            return;
        }

        float seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        this.model.setupAnimation(seconds, StaffChantVisuals.localChantProgress(stack));
        boolean firstPerson = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-180.0F));
        poseStack.translate(-0.5F, 0.0F, 0.5F);
        poseStack.scale(0.95F, 0.95F, 0.95F);
        if (firstPerson) {
            // Rebase first-person rendering to the center of the leather grip.
            // The pommel then extends into the hand instead of ending beside it.
            poseStack.translate(0.0F, -FIRST_PERSON_GRIP_ANCHOR_Y, 0.0F);
        }
        StaffRenderAnimation.apply(poseStack, stack, displayContext, seconds);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer, this.model.renderType(TEXTURE), false, stack.hasFoil());
        this.model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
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
