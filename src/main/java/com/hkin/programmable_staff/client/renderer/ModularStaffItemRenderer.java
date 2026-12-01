package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.client.model.ModularStaffModel;
import com.hkin.programmable_staff.client.model.ProgrammableStaffModelLayers;
import com.hkin.programmable_staff.item.ModItems;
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

public class ModularStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation SOLID_MATERIAL = ResourceLocation.withDefaultNamespace(
            "textures/block/white_concrete.png");
    private static final ResourceLocation GALE_THUMBNAIL = thumbnail("gale_staff_thumbnail");
    private static final ResourceLocation WEAVER_THUMBNAIL = thumbnail("weaver_staff_thumbnail");
    private static final ResourceLocation SIEGE_THUMBNAIL = thumbnail("siege_staff_thumbnail");
    private static final ResourceLocation CONDUIT_THUMBNAIL = thumbnail("conduit_staff_thumbnail");
    private static final ResourceLocation CHAOS_THUMBNAIL = thumbnail("chaos_staff_thumbnail");

    private final ModularStaffModel galeModel;
    private final ModularStaffModel weaverModel;
    private final ModularStaffModel siegeModel;
    private final ModularStaffModel conduitModel;
    private final ModularStaffModel chaosModel;

    public ModularStaffItemRenderer(EntityModelSet entityModelSet) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), entityModelSet);
        this.galeModel = new ModularStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.GALE_STAFF),
                ModularStaffModel.Style.GALE);
        this.weaverModel = new ModularStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.WEAVER_STAFF),
                ModularStaffModel.Style.WEAVER);
        this.siegeModel = new ModularStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.SIEGE_STAFF),
                ModularStaffModel.Style.SIEGE);
        this.conduitModel = new ModularStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.CONDUIT_STAFF),
                ModularStaffModel.Style.CONDUIT);
        this.chaosModel = new ModularStaffModel(entityModelSet.bakeLayer(ProgrammableStaffModelLayers.CHAOS_STAFF),
                ModularStaffModel.Style.CHAOS);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (displayContext == ItemDisplayContext.GUI) {
            renderInventoryThumbnail(stack, poseStack, buffer, packedLight, thumbnailFor(stack));
            return;
        }

        ModularStaffModel model = modelFor(stack);
        float seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-180.0F));
        poseStack.translate(-0.5F, 0.0F, 0.5F);
        poseStack.scale(0.95F, 0.95F, 0.95F);
        float chantProgress = StaffRenderAnimation.apply(poseStack, stack, displayContext, seconds);
        model.setupAnimation(seconds, chantProgress);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer, model.renderType(SOLID_MATERIAL), false, stack.hasFoil());
        model.renderToBuffer(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private ModularStaffModel modelFor(ItemStack stack) {
        if (stack.is(ModItems.WEAVER_STAFF.get())) {
            return this.weaverModel;
        }
        if (stack.is(ModItems.SIEGE_STAFF.get())) {
            return this.siegeModel;
        }
        if (stack.is(ModItems.CONDUIT_STAFF.get())) {
            return this.conduitModel;
        }
        if (stack.is(ModItems.CHAOS_STAFF.get())) {
            return this.chaosModel;
        }
        return this.galeModel;
    }

    private static ResourceLocation thumbnailFor(ItemStack stack) {
        if (stack.is(ModItems.WEAVER_STAFF.get())) {
            return WEAVER_THUMBNAIL;
        }
        if (stack.is(ModItems.SIEGE_STAFF.get())) {
            return SIEGE_THUMBNAIL;
        }
        if (stack.is(ModItems.CONDUIT_STAFF.get())) {
            return CONDUIT_THUMBNAIL;
        }
        if (stack.is(ModItems.CHAOS_STAFF.get())) {
            return CHAOS_THUMBNAIL;
        }
        return GALE_THUMBNAIL;
    }

    private static void renderInventoryThumbnail(ItemStack stack, PoseStack poseStack,
                                                 MultiBufferSource buffer, int packedLight,
                                                 ResourceLocation texture) {
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(1.05F, 1.05F, 1.0F);
        poseStack.translate(-0.5F, -0.5F, 0.0F);

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer, RenderType.entityCutoutNoCull(texture), false, stack.hasFoil());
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

    private static ResourceLocation thumbnail(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                "programmable_staff", "textures/item/" + name + ".png");
    }
}
