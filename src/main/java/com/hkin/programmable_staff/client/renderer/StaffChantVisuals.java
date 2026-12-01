package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.spell.StaffTargeting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.List;

/** Pure-client chanting HUD and target highlighting. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class StaffChantVisuals {
    private static final int BAR_WIDTH = 46;
    private static final int BAR_HEIGHT = 5;
    private static ChantContext currentContext;
    private static float previousZoom;
    private static float currentZoom;

    private StaffChantVisuals() {
    }

    @SubscribeEvent
    public static void renderTargetHighlight(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ChantContext context = currentContext;
        if (context == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        float progress = context.progress();
        float alpha = 0.58F + progress * 0.42F;
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());

        for (int index = 0; index < context.targets().size(); index++) {
            LivingEntity target = context.targets().get(index);
            AABB bounds = target.getBoundingBox().inflate(index == 0 ? 0.07D : 0.045D);
            if (index == 0) {
                LevelRenderer.renderLineBox(poseStack, lines, bounds, 0.33F, 0.95F, 1.0F, alpha);
            } else {
                LevelRenderer.renderLineBox(poseStack, lines, bounds, 0.75F, 0.28F, 1.0F, alpha * 0.90F);
            }
        }
        if (context.targets().isEmpty()
                && context.blockHit() != null
                && context.blockHit().getType() == HitResult.Type.BLOCK) {
            AABB bounds = new AABB(context.blockHit().getBlockPos()).inflate(0.025D);
            LevelRenderer.renderLineBox(poseStack, lines, bounds, 0.33F, 0.95F, 1.0F, alpha * 0.90F);
        }

        buffers.endBatch(RenderType.lines());
        poseStack.popPose();
    }

    @SubscribeEvent
    public static void renderChantProgress(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui) {
            return;
        }
        ChantContext context = currentContext;
        if (context == null) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int left = (graphics.guiWidth() - BAR_WIDTH) / 2;
        int top = graphics.guiHeight() / 2 + 18;
        int filled = Math.round((BAR_WIDTH - 2) * context.progress());
        int fillColor = context.progress() >= 1.0F ? 0xFF55F2FF : 0xFFB34DFF;

        graphics.fill(left, top, left + BAR_WIDTH, top + BAR_HEIGHT, 0xB0000000);
        graphics.fill(left + 1, top + 1, left + 1 + filled, top + BAR_HEIGHT - 1, fillColor);
        Component label = Component.translatable(context.progress() >= 1.0F
                ? "hud.programmable_staff.chant.ready"
                : "hud.programmable_staff.chant.progress");
        graphics.drawCenteredString(minecraft.font, label,
                graphics.guiWidth() / 2, top + BAR_HEIGHT + 3,
                context.progress() >= 1.0F ? 0xFFB8FBFF : 0xFFE4B8FF);
    }

    @SubscribeEvent
    public static void updateChantState(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        currentContext = resolveContext(minecraft);
        ChantContext context = currentContext;
        previousZoom = currentZoom;
        float zoomTarget = targetZoom(context);
        float response = zoomTarget > currentZoom ? 0.20F : 0.28F;
        currentZoom = Mth.lerp(response, currentZoom, zoomTarget);
        if (currentZoom < 0.001F && zoomTarget == 0.0F) {
            currentZoom = 0.0F;
        }
        if (context == null || context.targets().isEmpty() || minecraft.level.getGameTime() % 4L != 0L) {
            return;
        }
        for (int index = 0; index < context.targets().size(); index++) {
            if (index == 0 && context.progress() >= 1.0F) {
                continue;
            }
            LivingEntity living = context.targets().get(index);
            Vec3 target = StaffTargeting.targetPoint(living);
            double radius = 0.20D + living.getBbWidth() * 0.35D;
            double angle = minecraft.level.getGameTime() * 0.45D + index * 0.85D;
            minecraft.level.addParticle(
                    ParticleTypes.WITCH,
                    target.x + Math.cos(angle) * radius,
                    target.y,
                    target.z + Math.sin(angle) * radius,
                    0.0D, 0.015D, 0.0D);
        }
    }

    @SubscribeEvent
    public static void applyTargetingZoom(ViewportEvent.ComputeFov event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        float zoom = Mth.lerp((float) event.getPartialTick(), previousZoom, currentZoom);
        if (zoom <= 0.001F) {
            return;
        }
        event.setFOV(event.getFOV() * (1.0D - zoom));
    }

    public static float localChantProgress(ItemStack renderedStack) {
        ChantContext context = currentContext;
        if (context == null || !ItemStack.isSameItemSameComponents(context.stack(), renderedStack)) {
            return 0.0F;
        }
        return context.progress();
    }

    private static ChantContext resolveContext(Minecraft minecraft) {
        if (minecraft.level == null
                || minecraft.player == null
                || !minecraft.player.isUsingItem()
                || !(minecraft.player.getUseItem().getItem() instanceof StaffItem staff)) {
            return null;
        }

        ItemStack stack = minecraft.player.getUseItem();
        int requiredTicks = staff.chantDurationTicks(stack);
        float progress = Mth.clamp((float) minecraft.player.getTicksUsingItem() / requiredTicks, 0.0F, 1.0F);
        StaffData data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        StaffTargeting.TargetingProfile profile = StaffTargeting.resolveProfile(data);
        if (!profile.enabled()) {
            return new ChantContext(stack, progress, profile, List.of(), null);
        }
        List<LivingEntity> targets = StaffTargeting.findAssistedTargets(
                minecraft.player, profile, minecraft.player.getViewVector(1.0F));
        BlockHitResult blockHit = targets.isEmpty() ? StaffTargeting.findBlockTarget(minecraft.player, profile) : null;
        return new ChantContext(stack, progress, profile, targets, blockHit);
    }

    private static float targetZoom(ChantContext context) {
        if (context == null || !context.profile().enabled()) {
            return 0.0F;
        }
        int farsightLevel = context.profile().farsightLevel();
        float fullStrength = farsightLevel > 0
                ? 0.18F + farsightLevel * 0.045F
                : 0.16F;
        return fullStrength * context.progress();
    }

    private record ChantContext(ItemStack stack, float progress, StaffTargeting.TargetingProfile profile,
                                List<LivingEntity> targets, BlockHitResult blockHit) {
    }
}
