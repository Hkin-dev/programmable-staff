package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.network.SunQuestPayload.Pose;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.hkin.programmable_staff.network.SunQuestPayload.DARK;
import static com.hkin.programmable_staff.network.SunQuestPayload.MERGER;
import static java.lang.Math.*;

/** Loose blocks in the pull of a cultivated dark sun. No entities or extra block updates. */
final class DarkSunDebris {
    private DarkSunDebris() {}

    private static final int STREAMS = 120, LIMIT = 256, RANGE = 256;
    private static final List<Cloud> clouds = new ArrayList<>(3);
    private static final Block[] NETHER = {Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.BASALT,
            Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK, Blocks.SOUL_SAND, Blocks.NETHER_QUARTZ_ORE,
            Blocks.GLOWSTONE, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK};
    private static final Block[] EARTH = {Blocks.STONE, Blocks.GRANITE, Blocks.COBBLESTONE, Blocks.OAK_LOG,
            Blocks.DEEPSLATE, Blocks.DIRT, Blocks.SANDSTONE, Blocks.ANDESITE, Blocks.TUFF, Blocks.GRASS_BLOCK};
    private static final Block[] END = {Blocks.END_STONE, Blocks.OBSIDIAN, Blocks.END_STONE};

    static void clear() { clouds.clear(); ImpactDebris.clear(); }

    private static double ease(double t) {
        t = clamp(t, 0., 1.);
        return t*t*(3.-2.*t);
    }

    // At contact the server replaces both stars with one body at the point of tangency.
    // The old rubble flies out on impact before the returning fragments take over.
    private static Vec3 offset(Pose body, double age) {
        return body.phase() == DARK ? Vec3.ZERO :
                body.impactAxis().scale(-24. * (1.-ease((age-6.)/115.)));
    }

    static void render(Minecraft mc, RenderLevelStageEvent event, List<CultivatedSky.Visible> visible,
                       double now, double elapsed) {
        for (var cloud : clouds) cloud.active = false;
        int count = 0;
        // The sky is sorted back to front. Reserve the budget for the nearest dark suns.
        for (int i = visible.size()-1; i >= 0 && count < 3; --i) {
            var view = visible.get(i);
            if (view.distance() >= RANGE) break;
            Pose body = view.pose();
            if (body.phase() != DARK && (body.phase() != MERGER || body.age() >= 66)) continue;
            double age = body.age() + (body.chilled() ? 0. : elapsed);
            Vec3 shift = offset(body, age);
            Vec3 center = body.center().add(shift);
            Cloud match = null;
            double best = 64.*64.;
            // Snapshots do not carry persistent IDs. Keep spins and material choices continuous
            // across updates, even when the camera overtakes a star or two stars make contact.
            for (var cloud : clouds) {
                if (cloud.active) continue;
                if (cloud.body == body) { match = cloud; break; }
                double d = center.distanceToSqr(cloud.center);
                if (d < best) { match = cloud; best = d; }
            }
            if (match == null) {
                if (body.phase() == MERGER) continue;
                match = new Cloud(mc.level, center, body.age());
                clouds.add(match);
            }
            match.update(body, center, view.delta().add(shift), view.distance(), age, now);
            ++count;
        }
        clouds.removeIf(cloud -> !cloud.active);
        int fragments = ImpactDebris.prepare(visible,elapsed);
        if (count == 0 && fragments == 0) return;

        // Draw into the actual world depth buffer before the photosphere composites over it.
        boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean test = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            var buffers = mc.renderBuffers().bufferSource();
            var pose = new PoseStack();
            pose.mulPose(event.getModelViewMatrix());
            int drawn = ImpactDebris.draw(mc,pose,buffers);
            for (var cloud : clouds) drawn += cloud.draw(mc, pose, buffers, (LIMIT-fragments) / count);
            if (drawn != 0) buffers.endBatch();
        } finally {
            RenderSystem.depthMask(write);
            RenderSystem.depthFunc(function);
            if (test) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    private static final class Cloud {
        final Flight[] flights = new Flight[STREAMS];
        final Block[] palette;
        Pose body;
        Vec3 center, delta;
        boolean active;
        double clock, previous, collapse, visibility;

        Cloud(ClientLevel level, Vec3 center, int age) {
            palette = level.dimension() == Level.NETHER ? NETHER : level.dimension() == Level.END ? END : EARTH;
            Random random = new Random(BlockPos.containing(center).asLong() ^ 0x36e55bL);
            for (int i=0; i<flights.length; ++i) flights[i] = new Flight(random, i);
            clock = age;
        }

        void update(Pose body, Vec3 center, Vec3 delta, double distance, double age, double now) {
            active = true;
            if (this.body != null && !body.chilled()) clock += max(0., now-previous);
            previous = now;
            this.body = body;
            this.center = center;
            this.delta = delta;
            collapse = body.phase() == MERGER ? ease((age-3.)/63.) : 0.;
            visibility = 1.-ease((distance-95.)/(RANGE-95.));
        }

        int draw(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers, int limit) {
            int drawn = 0;
            for (var f : flights) {
                if (drawn >= limit) break;
                // Cull the smallest pieces first and fade gently across the distance threshold.
                double lod = ease((visibility - f.cutoff)*6.);
                if (lod == 0.) continue;
                drawn += f.draw(mc, pose, buffers, this, lod, limit-drawn);
            }
            return drawn;
        }
    }

    /** One tumbling boulder, a broken slab or a loose chip, on its own inclined orbit. */
    private static final class Flight {
        final double period, delay, phase, turn, spin, size, cut, cutoff;
        final double ux, uz, vx, vy, vz;
        final int pieces, chips, seed;
        long lap = Long.MIN_VALUE;
        double start, radius;
        BlockState material, matrix;

        Flight(Random rng, int index) {
            seed = rng.nextInt(65536);
            pieces = index%9 == 0 ? 3 + rng.nextInt(3) : index%5 == 0 ? 2 : 1;
            size = pieces > 2 ? 1.18 + rng.nextDouble()*.62 :
                    .48 + 1.29*pow(rng.nextDouble(), 1.35);
            chips = pieces > 2 ? 3 : pieces == 2 || size > 1.24 && seed%3==0 ? 1 : 0;
            cutoff = pieces > 2 ? .02 : (.89-size*.26)*rng.nextDouble();
            period = 63. + 46.*size + rng.nextDouble()*64.;
            delay = rng.nextDouble();
            phase = 2.*PI*rng.nextDouble();
            turn = (4.7 + 5.9*rng.nextDouble())*(index%7 == 1 ? -1. : 1.);
            spin = (.037 + .137*rng.nextDouble())*(rng.nextBoolean() ? -1. : 1.)/size;
            cut = 1.5 + 4.6*rng.nextDouble();
            // A turbulent main current, with steep and retrograde paths cutting across it.
            double axis = index%3 == 0 ? 2.*PI*rng.nextDouble() : .30 + rng.nextGaussian()*.48;
            double tilt = index%3 == 0 ? 1.04 + rng.nextDouble()*.82 : .59 + rng.nextGaussian()*.42;
            ux = cos(axis);
            uz = sin(axis);
            vx = -uz*cos(tilt);
            vz = ux*cos(tilt);
            vy = sin(tilt);
        }

        private void launch(ClientLevel level, Cloud cloud, long cycle) {
            lap = cycle;
            start = phase + (cycle%8192)*2.39996323;
            double c = cos(start), s = sin(start);
            double x = ux*c + vx*s, y = vy*s, z = uz*c + vz*s;
            radius = 38. + seed%14;
            // Query only loaded client chunks, once per flight. Keep the original block state
            // throughout a tumble. If the crater is empty, its cloud still contains old rubble.
            if (!cloud.body.stable() && seed%4 != 0) {
                var pos = new BlockPos.MutableBlockPos();
                for (int k=0; k<4; ++k) {
                    double d = 37. + 4.*k;
                    pos.set(cloud.center.x + x*d, cloud.center.y + y*d, cloud.center.z + z*d);
                    if (level.isOutsideBuildHeight(pos)) continue;
                    var chunk = level.getChunkSource().getChunkNow(pos.getX()>>4, pos.getZ()>>4);
                    if (chunk == null) continue;
                    BlockState state = chunk.getBlockState(pos);
                    if (state.isAir() || state.hasBlockEntity() || state.getRenderShape()!=RenderShape.MODEL ||
                            state.getDestroySpeed(level,pos)<0 || !state.isSolidRender(level,pos)) continue;
                    material = state;
                    radius = d;
                    return;
                }
            }
            material = cloud.palette[floorMod(seed + 7*cycle,cloud.palette.length)].defaultBlockState();
        }

        int draw(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers,
                 Cloud cloud, double lod, int remaining) {
            double time = cloud.clock / period + delay;
            long cycle = (long)floor(time);
            if (lap != cycle) {
                launch(mc.level, cloud, cycle);
                matrix = material.is(Blocks.MAGMA_BLOCK) || material.is(Blocks.NETHER_QUARTZ_ORE)
                        ? Blocks.NETHERRACK.defaultBlockState() : material;
            }
            double t = time-cycle;
            // Lift away from the wall, overshoot, then accelerate into the photosphere.
            double a = start + turn*t*(.39+.61*t);
            double u = cos(a), v = sin(a);
            double r = 22. + (radius-22.)*(1.-t) + cut*sin(PI*t)*cos(2.*PI*t+phase);
            r += (seed%3 == 1 ? 11. : 4.) * sin(PI*min(1., t/.48)) * (1.-t);
            r *= 1.+.49*sin(PI*cloud.collapse)-.67*cloud.collapse;
            double x = cloud.delta.x + r*(ux*u + vx*v);
            double y = cloud.delta.y + r*vy*v;
            double z = cloud.delta.z + r*(uz*u + vz*v);
            double scale = size*lod*ease(t/.085)*ease((r-23.)/3.)*ease((x*x+y*y+z*z-4.)/45.);
            if (scale < .055) return 0;
            double angle = phase + spin*t*period*(.63+.37*t);
            pose.pushPose();
            pose.translate(x,y,z);
            pose.mulPose(Axis.YP.rotation((float)angle));
            pose.mulPose(Axis.ZP.rotation((float)(phase + angle*.713)));
            pose.mulPose(Axis.XP.rotation((float)(angle*.327)));
            float side = (float)scale;
            pose.scale(side,side,side);
            pose.translate(-.5,-.5,-.5);
            int blocks = min(remaining,pieces);
            for (int i=0; i<blocks; ++i) {
                switch (i) {
                    case 1 -> pose.translate(1,0,0);
                    case 2 -> pose.translate(-1,1,0);
                    case 3 -> pose.translate(0,-1,1);
                    case 4 -> pose.translate(-1,0,-1);
                }
                block(mc, i == 0 || i == 3 ? material : matrix, pose, buffers);
            }
            pose.popPose();
            // Slivers torn from heavy chunks follow the same arc, lagging and peeling away.
            double wake = ease(t/.21) * ease((cloud.visibility-.46)*3.);
            for (int i=0; i<chips && blocks<remaining && wake>0.; ++i) {
                double chip = scale*(.47-.091*i)*wake;
                double lag = (.064+.082*i)*wake*signum(turn);
                double pu = cos(a-lag), pv = sin(a-lag);
                double reach = r+sin(phase+4.*t+2.2*i)*(1.2+.82*i);
                double sx = cloud.delta.x + reach*(ux*pu + vx*pv);
                double sy = cloud.delta.y + reach*vy*pv + cos(phase+5.*t+1.6*i)*1.8;
                double sz = cloud.delta.z + reach*(uz*pu + vz*pv);
                chip *= ease((sx*sx+sy*sy+sz*sz-1.)/16.);
                if (chip < .15) continue;
                pose.pushPose();
                pose.translate(sx,sy,sz);
                pose.mulPose(Axis.XP.rotation((float)(angle*(2.+i))));
                pose.mulPose(Axis.YP.rotation((float)(-angle*1.93)));
                float small = (float)chip;
                pose.scale(small,small,small);
                pose.translate(-.5,-.5,-.5);
                block(mc, i == 0 ? matrix : material, pose, buffers);
                pose.popPose();
                ++blocks;
            }
            return blocks;
        }

        private static void block(Minecraft mc, BlockState state, PoseStack pose,
                                  MultiBufferSource.BufferSource buffers) {
            mc.getBlockRenderer().renderSingleBlock(state, pose, buffers, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        }
    }
}
