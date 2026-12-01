package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.client.model.MaterialStaffModel;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Renders the three progression staffs and seventeen numbered material variants. */
public final class MaterialStaffItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float FIRST_PERSON_GRIP_ANCHOR_Y = 27.50F / 16.0F;

    private static final MaterialStaffModel.MaterialSet SORCERER_MATERIALS = materials(
            "block/amethyst_block", "block/gold_block", "block/iron_block");
    private static final MaterialStaffModel.MaterialSet EXPERT_MATERIALS = materials(
            "block/netherite_block", "block/diamond_block", "block/quartz_block_side");
    private static final MaterialStaffModel.MaterialSet MASTER_MATERIALS = new MaterialStaffModel.MaterialSet(
            texture("misc/white"), texture("block/quartz_block_side"), texture("misc/white"),
            MaterialStaffModel.CoreStyle.NETHER_STAR,
            MaterialStaffModel.ShaftStyle.BLAZE_PALETTE_ROD);

    private static final List<MaterialStaffModel.MaterialSet> NUMBERED_MATERIALS = List.of(
            materials("block/emerald_block", "block/copper_block", "block/oak_log"),
            materials("block/redstone_block", "block/iron_block", "block/stone"),
            materials("block/lapis_block", "block/gold_block", "block/dark_oak_log"),
            materials("block/diamond_block", "block/exposed_copper", "block/prismarine"),
            materials("block/sea_lantern", "block/iron_block", "block/bamboo_block"),
            materials("block/glowstone", "block/gold_block", "block/netherrack"),
            materials("block/crying_obsidian", "block/amethyst_block", "block/deepslate_tiles"),
            materials("block/beacon", "block/end_stone_bricks", "block/purpur_pillar"),
            materials("block/prismarine", "block/dark_prismarine", "block/warped_stem"),
            materials("block/magma", "block/nether_bricks", "block/basalt_side"),
            materials("block/shroomlight", "block/copper_block", "block/crimson_stem"),
            materials("block/calcite", "block/iron_block", "block/bone_block_side"),
            materials("block/pearlescent_froglight_side", "block/obsidian", "block/end_rod"),
            materials("block/sculk_catalyst_side", "block/purpur_block", "block/obsidian"),
            materials("block/honeycomb_block", "block/gold_block", "block/blackstone"),
            materials("block/verdant_froglight_side", "block/diamond_block", "block/sculk"),
            materials("block/slime_block", "block/emerald_block", "block/moss_block")
    );

    private final MaterialStaffModel model = new MaterialStaffModel();
    private final Map<Item, MaterialStaffModel.MaterialSet> materialsByItem;
    private final Map<Item, ResourceLocation> thumbnailsByItem;

    public MaterialStaffItemRenderer(EntityModelSet entityModelSet) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), entityModelSet);
        Map<Item, MaterialStaffModel.MaterialSet> itemMaterials = new HashMap<>();
        itemMaterials.put(ModItems.SORCERER_STAFF.get(), SORCERER_MATERIALS);
        itemMaterials.put(ModItems.EXPERT_STAFF.get(), EXPERT_MATERIALS);
        itemMaterials.put(ModItems.MASTER_STAFF.get(), MASTER_MATERIALS);
        for (int index = 0; index < ModItems.NUMBERED_STAFFS.size(); index++) {
            itemMaterials.put(ModItems.NUMBERED_STAFFS.get(index).get(), NUMBERED_MATERIALS.get(index));
        }
        this.materialsByItem = Map.copyOf(itemMaterials);

        Map<Item, ResourceLocation> itemThumbnails = new HashMap<>();
        itemThumbnails.put(ModItems.SORCERER_STAFF.get(), thumbnail("sorcerer_staff"));
        itemThumbnails.put(ModItems.EXPERT_STAFF.get(), thumbnail("expert_staff"));
        itemThumbnails.put(ModItems.MASTER_STAFF.get(), thumbnail("master_staff"));
        for (int index = 0; index < ModItems.NUMBERED_STAFFS.size(); index++) {
            itemThumbnails.put(ModItems.NUMBERED_STAFFS.get(index).get(),
                    thumbnail(String.format("material_staff_%02d", index + 1)));
        }
        this.thumbnailsByItem = Map.copyOf(itemThumbnails);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (displayContext == ItemDisplayContext.GUI) {
            ResourceLocation thumbnail = this.thumbnailsByItem.getOrDefault(
                    stack.getItem(), thumbnail("sorcerer_staff"));
            renderInventoryThumbnail(stack, poseStack, buffer, packedLight, thumbnail);
            return;
        }

        boolean firstPerson = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        float seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-180.0F));
        poseStack.translate(-0.5F, 0.0F, 0.5F);
        poseStack.scale(0.95F, 0.95F, 0.95F);
        if (firstPerson) {
            poseStack.translate(0.0F, -FIRST_PERSON_GRIP_ANCHOR_Y, 0.0F);
        }
        float chantProgress = StaffRenderAnimation.apply(poseStack, stack, displayContext, seconds);

        MaterialStaffModel.MaterialSet materials = this.materialsByItem.getOrDefault(
                stack.getItem(), SORCERER_MATERIALS);
        this.model.render(poseStack, buffer, materials,
                packedLight, packedOverlay, stack.hasFoil(), seconds, chantProgress);
        poseStack.popPose();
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

    private static MaterialStaffModel.MaterialSet materials(String core, String ring, String shaft) {
        return new MaterialStaffModel.MaterialSet(
                texture(core), texture(ring), texture(shaft),
                MaterialStaffModel.CoreStyle.FACETED_GEM,
                MaterialStaffModel.ShaftStyle.TEXTURED_ROD);
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.withDefaultNamespace("textures/" + path + ".png");
    }

    private static ResourceLocation thumbnail(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                ProgrammableStaff.MODID, "textures/item/material_staff/" + name + ".png");
    }
}
