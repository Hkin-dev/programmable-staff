package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.event.ToolRuneUtilityEvents;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
import com.hkin.programmable_staff.item.ToolRuneResolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.HashSet;
import java.util.Set;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class MiningToolGhostRenderer {
    private static final RenderType GHOST_RENDER_TYPE =
            RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS);
    private static final int GHOST_ALPHA = 145;
    private static final int PARTICLE_INTERVAL_TICKS = 6;
    private static final float UTILITY_GHOST_DURATION_TICKS = 8.0F;
    private static final float SWORD_GHOST_DURATION_TICKS = 8.0F;
    private static long lastParticleTick = Long.MIN_VALUE;
    private static final Set<BlockPos> utilityProcessedBlocks = new HashSet<>();
    private static UtilityGhostState utilityGhost;
    private static SwordGhostState swordGhost;

    private MiningToolGhostRenderer() {
    }

    @SubscribeEvent
    public static void renderMiningGhost(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        UtilityContext utilityContext = resolveUtilityContext(minecraft, partialTick);
        if (utilityContext != null) {
            float utilitySwing = Mth.sin(Mth.sqrt(utilityContext.progress()) * (float) Math.PI);
            float utilityAngle = -55.0F + utilitySwing * 100.0F;
            renderGhost(event, minecraft, utilityContext.rune().referenceStack(),
                    utilityContext.position(), utilityAngle, 1.25F);
            return;
        }

        MiningContext miningContext = resolveMiningContext(minecraft);
        if (miningContext != null) {
            float attackProgress = minecraft.player.getAttackAnim(partialTick);
            if (attackProgress <= 0.001F) {
                float cycleTicks = Mth.clamp(12.0F - miningContext.selection().speed() * 0.5F, 5.0F, 11.0F);
                attackProgress = ((minecraft.level.getGameTime() + partialTick) % cycleTicks) / cycleTicks;
            }
            float swing = Mth.sin(Mth.sqrt(attackProgress) * (float) Math.PI);
            float swingAngle = -55.0F + swing * 100.0F;

            Direction direction = miningContext.hit().getDirection();
            Vec3 normal = Vec3.atLowerCornerOf(direction.getNormal());
            Vec3 ghostPosition = Vec3.atCenterOf(miningContext.hit().getBlockPos()).add(normal.scale(0.58D));
            renderGhost(event, minecraft, miningContext.selection().rune().referenceStack(),
                    ghostPosition, swingAngle, 1.25F);
            return;
        }

        SwordContext swordContext = resolveSwordContext(minecraft, partialTick);
        if (swordContext == null) {
            return;
        }
        float swordSwing = Mth.sin(Mth.sqrt(swordContext.progress()) * (float) Math.PI);
        float swordAngle = -65.0F + swordSwing * 130.0F;
        renderGhost(event, minecraft, swordContext.rune().referenceStack(),
                swordContext.position(), swordAngle, 1.35F);
    }

    private static void renderGhost(RenderLevelStageEvent event, Minecraft minecraft, ItemStack ghostStack,
                                    Vec3 ghostPosition, float swingAngle, float scale) {
        Vec3 cameraPosition = event.getCamera().getPosition();

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(
                ghostPosition.x - cameraPosition.x,
                ghostPosition.y - cameraPosition.y,
                ghostPosition.z - cameraPosition.z);
        poseStack.mulPose(event.getCamera().rotation());
        poseStack.mulPose(Axis.ZP.rotationDegrees(swingAngle));
        poseStack.translate(0.08F, 0.03F, 0.0F);
        poseStack.scale(scale, scale, scale);

        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        MultiBufferSource ghostBuffers = ignored ->
                new GhostVertexConsumer(buffers.getBuffer(GHOST_RENDER_TYPE));
        ItemRenderer itemRenderer = minecraft.getItemRenderer();
        itemRenderer.renderStatic(
                ghostStack,
                ItemDisplayContext.FIXED,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                ghostBuffers,
                minecraft.level,
                0);
        buffers.endBatch(GHOST_RENDER_TYPE);
        poseStack.popPose();
    }

    @SubscribeEvent
    public static void addMiningParticles(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || minecraft.player == null
                || !minecraft.options.keyAttack.isDown()) {
            utilityProcessedBlocks.clear();
        }
        MiningContext context = resolveMiningContext(minecraft);
        if (context == null) {
            return;
        }

        long gameTick = minecraft.level.getGameTime();
        if (lastParticleTick != Long.MIN_VALUE
                && gameTick >= lastParticleTick
                && gameTick - lastParticleTick < PARTICLE_INTERVAL_TICKS) {
            return;
        }
        lastParticleTick = gameTick;

        Vec3 normal = Vec3.atLowerCornerOf(context.hit().getDirection().getNormal());
        Vec3 impact = context.hit().getLocation().add(normal.scale(0.04D));
        spawnMagicParticles(minecraft, impact, normal, 2);
    }

    @SubscribeEvent
    public static void captureSwordAttack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.hitResult instanceof BlockHitResult blockHit
                && utilityProcessedBlocks.contains(blockHit.getBlockPos())) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }

        if (minecraft.level == null
                || minecraft.player == null
                || minecraft.screen != null
                || minecraft.player.isSpectator()
                || !(minecraft.hitResult instanceof EntityHitResult entityHit)) {
            return;
        }

        ItemStack staffStack = minecraft.player.getMainHandItem();
        if (!(staffStack.getItem() instanceof StaffItem)) {
            return;
        }

        ToolRuneItem swordRune = ToolRuneResolver.strongestSword(staffStack);
        if (swordRune == null) {
            return;
        }

        swordGhost = new SwordGhostState(entityHit.getEntity().getId(), swordRune, minecraft.level.getGameTime());
        Vec3 attackDirection = entityHit.getLocation().subtract(minecraft.player.getEyePosition()).normalize();
        spawnMagicParticles(minecraft, entityHit.getLocation(), attackDirection, 3);
    }

    @SubscribeEvent
    public static void captureUtilityUse(ToolRuneUtilityEvents.UtilityUseEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || minecraft.player == null
                || !event.player().level().isClientSide()
                || event.player() != minecraft.player) {
            return;
        }

        utilityProcessedBlocks.add(event.pos().immutable());
        utilityGhost = new UtilityGhostState(
                event.pos(),
                event.face(),
                event.rune(),
                minecraft.level.getGameTime());
        Vec3 normal = Vec3.atLowerCornerOf(event.face().getNormal());
        Vec3 impact = Vec3.atCenterOf(event.pos()).add(normal.scale(0.52D));
        spawnMagicParticles(minecraft, impact, normal, 2);
    }

    private static void spawnMagicParticles(Minecraft minecraft, Vec3 impact, Vec3 direction, int count) {
        for (int index = 0; index < count; index++) {
            double offsetX = (minecraft.player.getRandom().nextDouble() - 0.5D) * 0.16D;
            double offsetY = (minecraft.player.getRandom().nextDouble() - 0.5D) * 0.16D;
            double offsetZ = (minecraft.player.getRandom().nextDouble() - 0.5D) * 0.16D;
            minecraft.level.addParticle(
                    ParticleTypes.WITCH,
                    impact.x + offsetX,
                    impact.y + offsetY,
                    impact.z + offsetZ,
                    direction.x * 0.015D,
                    direction.y * 0.015D + 0.01D,
                    direction.z * 0.015D);
        }
    }

    private static MiningContext resolveMiningContext(Minecraft minecraft) {
        if (minecraft.level == null
                || minecraft.player == null
                || minecraft.screen != null
                || minecraft.player.isSpectator()
                || !minecraft.options.keyAttack.isDown()
                || !(minecraft.hitResult instanceof BlockHitResult blockHit)) {
            return null;
        }

        ItemStack staffStack = minecraft.player.getMainHandItem();
        if (!(staffStack.getItem() instanceof StaffItem)) {
            return null;
        }

        BlockState state = minecraft.level.getBlockState(blockHit.getBlockPos());
        if (state.isAir() || state.getDestroySpeed(minecraft.level, blockHit.getBlockPos()) < 0.0F) {
            return null;
        }

        ToolRuneResolver.MiningSelection selection = ToolRuneResolver.selectMiningTool(staffStack, state);
        return selection == null ? null : new MiningContext(blockHit, selection);
    }

    private static UtilityContext resolveUtilityContext(Minecraft minecraft, float partialTick) {
        if (utilityGhost == null || minecraft.level == null || minecraft.player == null) {
            return null;
        }

        float elapsed = minecraft.level.getGameTime() - utilityGhost.startTick() + partialTick;
        if (elapsed < 0.0F || elapsed >= UTILITY_GHOST_DURATION_TICKS) {
            utilityGhost = null;
            return null;
        }

        ItemStack staffStack = minecraft.player.getMainHandItem();
        if (!(staffStack.getItem() instanceof StaffItem)
                || !ToolRuneResolver.utilityToolsInSlotOrder(staffStack).contains(utilityGhost.rune())) {
            utilityGhost = null;
            return null;
        }

        Vec3 normal = Vec3.atLowerCornerOf(utilityGhost.face().getNormal());
        Vec3 position = Vec3.atCenterOf(utilityGhost.pos()).add(normal.scale(0.58D));
        float progress = Mth.clamp(elapsed / UTILITY_GHOST_DURATION_TICKS, 0.0F, 1.0F);
        return new UtilityContext(position, utilityGhost.rune(), progress);
    }

    private static SwordContext resolveSwordContext(Minecraft minecraft, float partialTick) {
        if (swordGhost == null || minecraft.level == null || minecraft.player == null) {
            return null;
        }

        float elapsed = minecraft.level.getGameTime() - swordGhost.startTick() + partialTick;
        if (elapsed < 0.0F || elapsed >= SWORD_GHOST_DURATION_TICKS) {
            swordGhost = null;
            return null;
        }

        ItemStack staffStack = minecraft.player.getMainHandItem();
        if (!(staffStack.getItem() instanceof StaffItem)
                || ToolRuneResolver.strongestSword(staffStack) != swordGhost.rune()) {
            swordGhost = null;
            return null;
        }

        Entity target = minecraft.level.getEntity(swordGhost.entityId());
        if (target == null || target.isRemoved()) {
            swordGhost = null;
            return null;
        }

        float progress = Mth.clamp(elapsed / SWORD_GHOST_DURATION_TICKS, 0.0F, 1.0F);
        return new SwordContext(target.getBoundingBox().getCenter(), swordGhost.rune(), progress);
    }

    private record MiningContext(BlockHitResult hit, ToolRuneResolver.MiningSelection selection) {
    }

    private record UtilityContext(Vec3 position, ToolRuneItem rune, float progress) {
    }

    private record UtilityGhostState(BlockPos pos, Direction face, ToolRuneItem rune, long startTick) {
    }

    private record SwordContext(Vec3 position, ToolRuneItem rune, float progress) {
    }

    private record SwordGhostState(int entityId, ToolRuneItem rune, long startTick) {
    }

    private static final class GhostVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;

        private GhostVertexConsumer(VertexConsumer delegate) {
            this.delegate = delegate;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            int tintedRed = Mth.clamp((red * 3 + 178) / 4, 0, 255);
            int tintedGreen = Mth.clamp((green * 3 + 104) / 4, 0, 255);
            int tintedBlue = Mth.clamp((blue * 3 + 255) / 4, 0, 255);
            int translucentAlpha = alpha == 0 ? 0 : Math.min(alpha, GHOST_ALPHA);
            delegate.setColor(tintedRed, tintedGreen, tintedBlue, translucentAlpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(240, 240);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            delegate.setNormal(normalX, normalY, normalZ);
            return this;
        }
    }
}
