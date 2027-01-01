package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.StarFragmentPayload;
import com.hkin.programmable_staff.network.SupernovaPayload;
import com.hkin.programmable_staff.spell.Supernova;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.opengl.GL11;

import java.util.*;

import static java.lang.Math.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class SupernovaRenderer {
    private static final Set<SupernovaPayload> STARS = new LinkedHashSet<>();
    private static final Deque<Fragment> CHIPS = new ArrayDeque<>();
    private static final int MAX_CHIPS = 1152;

    // Stable world-space trajectories. One spawn message supplies a whole flight, even at low FPS.
    private record Fragment(SupernovaPayload star, int born, Vec3 from, BlockState state, double seed,
                            double scatter, double travel, double end, double radius, double height) {
        static Fragment launch(StarFragmentPayload batch, StarFragmentPayload.Piece piece) {
            Vec3 from = piece.pos().getCenter().subtract(batch.star().base());
            long bits = Mth.getSeed(piece.pos());
            double seed = (bits & 65535) * (2 * PI / 65536.);
            double scatter = ((bits >>> 16) & 1023) / 1024.;
            double latitude = ((bits >>> 26) & 2047) / 1024. - 1;
            double reach = 3.3 + 2.2 * scatter;
            int age = batch.age();
            double travel = 19.5 + from.horizontalDistance() * .37 + abs(Supernova.HEIGHT - from.y) * .135
                    + 6. * scatter + 8. * Supernova.smooth((age - 20.) / 35.);
            double end = age >= Supernova.FLASH ? min(age + 24, Supernova.DURATION)
                    : min(Supernova.FLASH - 5, max(73., age + travel));
            return new Fragment(batch.star(), age, from, Block.stateById(piece.stateId()), seed, scatter,
                    travel, end, reach * sqrt(1 - latitude * latitude), reach * latitude);
        }
    }

    public static void receive(SupernovaPayload star) {
        var level = Minecraft.getInstance().level;
        if (level != null && star.dimension().equals(level.dimension().location())) STARS.add(star);
    }

    public static void receive(StarFragmentPayload fragment) {
        if (!STARS.contains(fragment.star())) return;
        for (var piece : fragment.pieces()) {
            if (CHIPS.size() >= MAX_CHIPS) CHIPS.removeFirst();
            CHIPS.addLast(Fragment.launch(fragment, piece));
        }
    }

    public static boolean hideClouds() {
        if (STARS.isEmpty()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        for (var star : STARS) {
            long age = mc.level.getGameTime() - star.start();
            if (age > 66 && age < Supernova.SURFACE_END + 8
                    && star.base().distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < 290 * 290) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            STARS.clear();
            CHIPS.clear();
            StellarLens.release();
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (STARS.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        Vec3 camera = event.getCamera().getPosition();
        STARS.removeIf(star -> now - star.start() >= Supernova.DURATION
                || !star.dimension().equals(mc.level.dimension().location())
                || star.base().distanceToSqr(camera) > 528 * 528);
        if (STARS.isEmpty()) {
            CHIPS.clear();
            StellarLens.release();
            return;
        }
        double partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        debris(mc, event, now, partial, camera);
        // Process the nearest fields back to front. Only one owns the exposure of the world.
        var order = new ArrayList<>(STARS);
        order.sort(Comparator.comparingDouble(s -> s.base().distanceToSqr(camera)));
        for (int i = min(3, order.size()) - 1; i >= 0; i--) {
            SupernovaPayload star = order.get(i);
            double age = now - star.start() + partial;
            if (age <= 0 || age >= Supernova.DURATION) continue;
            Vec3 core = star.base().add(0, Supernova.HEIGHT, 0).subtract(camera);
            double weight = Supernova.smooth((Supernova.VISIBLE - core.length()) / 72.);
            if (weight > 0) SpellParticles.front(star.base().add(0, Supernova.HEIGHT, 0), age, star.start());
            if (weight > 0) StellarLens.draw(mc, event, core, age, star.yaw(), weight, i == 0);
        }
    }

    private static void debris(Minecraft mc, RenderLevelStageEvent event, long now, double partial, Vec3 camera) {
        if (CHIPS.isEmpty()) return;
        // Some shader packs leave depth writes disabled after the world pass. The lens uses
        // scene depth to identify sky, so fragments must write their own depth before it runs.
        boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean test = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            drawFragments(mc, event, now, partial, camera);
        } finally {
            RenderSystem.depthMask(write);
            RenderSystem.depthFunc(function);
            if (test) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    private static void drawFragments(Minecraft mc, RenderLevelStageEvent event, long now, double partial, Vec3 camera) {
        var buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        boolean drew = false;
        for (var it = CHIPS.iterator(); it.hasNext();) {
            var chip = it.next();
            double ticks = now - chip.star.start() + partial;
            double age = ticks - chip.born;
            if (ticks >= chip.end || !STARS.contains(chip.star)) {
                it.remove();
                continue;
            }
            if (age <= 0) continue;
            Vec3 base = chip.star.base();
            Vec3 from = chip.from;
            Vec3 p;
            double spin;
            float scale;
            if (chip.born >= Supernova.FLASH) {
                // Point outward along the terrain, arc under gravity, dissipate before landing.
                double t = age / (chip.end - chip.born);
                double travel = (10. + 10. * chip.scatter) * t * (1.25 - .25 * t);
                double height = (5. + 6. * chip.scatter) * 4. * t * (1. - t);
                Vec3 radial = new Vec3(from.x, 0., from.z).normalize();
                p = base.add(from).add(radial.scale(travel)).add(0., height, 0.).subtract(camera);
                spin = chip.seed + t * (6. + chip.scatter * 7.);
                scale = (float) ((.72 + .65 * chip.scatter) * (1. - pow(t, 2.5)));
            } else {
                // Pull the block free vertically, then bend the path into the plane of rotation.
                // The earliest arrivals orbit together in a compact mass until the shadow opens.
                double t = min(1., age / min(chip.travel, chip.end - chip.born));
                double lift = Supernova.smooth(t / .91);
                double close = Supernova.smooth((t - .18) / .82);
                double turn = t * t * (2.21 + t * (.55 + .59 * chip.scatter));
                Vec3 orbit = from.yRot((float) -turn).scale(1. - close);
                double loft = (3.4 + 12.4 * chip.scatter) * pow(sin(PI * t), 2);
                double bind = Supernova.smooth((t - .52) / .48) * (1 - Supernova.smooth((ticks - 53.) / 19.));
                double angle = chip.seed + ticks * .077;
                double x = orbit.x + cos(angle) * chip.radius * bind;
                double z = orbit.z + sin(angle) * chip.radius * bind;
                double y = (from.y - Supernova.HEIGHT) * (1 - lift) + loft + chip.height * bind;
                double gap = sqrt(x*x + y*y + z*z) - Supernova.horizon(ticks);
                if (gap <= 0.) continue;
                p = base.add(x, y + Supernova.HEIGHT, z).subtract(camera);
                spin = t * t * (3. + chip.seed) + max(0., age - chip.travel) * .1;
                scale = (float) ((1. + .23 * sin(PI * t)) * Supernova.smooth(gap / 1.45));
            }
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.mulPose(Axis.YP.rotation((float)spin));
            pose.mulPose(Axis.ZP.rotation((float)(spin * .54)));
            pose.scale(scale, scale, scale);
            pose.translate(-.5, -.5, -.5);
            mc.getBlockRenderer().renderSingleBlock(chip.state, pose, buffers,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            drew = true;
        }
        if (drew) buffers.endBatch();
    }
}
