package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.ScarletBloomPayload;
import com.hkin.programmable_staff.spell.ScarletWastes;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static com.hkin.programmable_staff.client.renderer.RoseMesh.smooth;
import static java.lang.Math.*;

/** The petals are local geometry, never entities or a stream of networked particles. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class ScarletBloomRenderer {
    private static final Set<ScarletBloomPayload> BLOOMS = new HashSet<>();
    private static final RenderType FACETS = layer("facets", RenderStateShard.NO_TRANSPARENCY, true);
    private static final RenderType GLOW = layer("glow", RenderStateShard.LIGHTNING_TRANSPARENCY, false);
    private static final RenderType SKY = layer("sky", RenderStateShard.TRANSLUCENT_TRANSPARENCY, false);
    private static final double LIFE = ScarletWastes.DURATION / 20.;
    private static final double CHARGE = ScarletWastes.CHARGE / 20.;
    private static final double OPEN = ScarletWastes.BLOOM / 20.;
    private static final double SIZE = 2.5;
    private static final Drop[] RAIN = drops();
    private record Drop(double angle, double radius, double phase, double period, double size, double spin,
                        int face, int shadow) {}

    private static RenderType layer(String name, RenderStateShard.TransparencyStateShard blend, boolean solid) {
        return RenderType.create(ProgrammableStaff.MODID + "_scarlet_" + name, DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 65536, RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setTransparencyState(blend)
                        .setWriteMaskState(solid ? RenderStateShard.COLOR_DEPTH_WRITE : RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    // One continuous angle for the seed, rays, bud, and petals. The integral of smootherstep
    // keeps angular velocity, acceleration and jerk continuous across the entire opening.
    static double rotation(double time) {
        double rest = 2*PI/90;
        double peak = 2*PI/26;
        double rise = OPEN-2;
        return rest*time + (peak-rest)*(ramp(time,rise)-ramp(time-rise,20));
    }

    private static double ramp(double time, double duration) {
        if (time <= 0) return 0;
        if (time >= duration) return time-duration/2;
        double u = time/duration;
        return duration*u*u*u*u*(2.5+u*(u-3));
    }

    private static Drop[] drops() {
        Drop[] drops = new Drop[3500];
        Random random = new Random(190389L);
        int[] light = {0xffff0c20,0xffff2631,0xfffa0318,0xffff4a44,0xffe50a1a};
        int[] dark  = {0xff830016,0xffc00019,0xffa30013,0xffe1081c,0xff710012};
        for (int i=0; i<drops.length; i++) {
            int j = random.nextInt(light.length);
            drops[i] = new Drop(random.nextDouble()*2*PI, sqrt(random.nextDouble())*(ScarletWastes.RADIUS-2),
                    random.nextDouble(), 11+random.nextDouble()*9, .316+pow(random.nextDouble(),2)*.468,
                    .89+random.nextDouble()*1.35, light[j], dark[j]);
        }
        return drops;
    }

    public static void receive(ScarletBloomPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension().location().equals(payload.dimension())) BLOOMS.add(payload);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) BLOOMS.clear();
    }

    private record Sky(double weight, double seconds) {}

    private static Sky strongest(Camera camera, double partial) {
        var level = Minecraft.getInstance().level;
        double weight = 0, seconds = 0;
        if (level != null) {
            for (var bloom : BLOOMS) {
                if (!level.dimension().location().equals(bloom.dimension())) continue;
                double t = (level.getGameTime()-bloom.start()+partial)/20.;
                double w = ScarletSky.strength(bloom,camera,t);
                if (w > weight) {
                    weight = w;
                    seconds = t;
                }
            }
        }
        return new Sky(weight,seconds);
    }

    public static boolean hideClouds() {
        if (BLOOMS.isEmpty()) return false;
        return strongest(Minecraft.getInstance().gameRenderer.getMainCamera(),0).weight > .065;
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (BLOOMS.isEmpty()) return;
        float f = (float)(.74*strongest(event.getCamera(),event.getPartialTick()).weight);
        event.setRed(event.getRed()*(1-f) + .57f*f);
        event.setGreen(event.getGreen()*(1-f) + .016f*f);
        event.setBlue(event.getBlue()*(1-f) + .065f*f);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (BLOOMS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        // AFTER_LEVEL keeps the emission out of shader packs' cloud and shadow passes.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        long now = mc.level.getGameTime();
        BLOOMS.removeIf(b -> now-b.start() >= b.duration()
                || !mc.level.dimension().location().equals(b.dimension())
                || ScarletWastes.distance(event.getCamera().getPosition(),b.base()) > ScarletWastes.RANGE+64);
        if (BLOOMS.isEmpty()) return;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Sky veil = strongest(event.getCamera(),partial);
        if (veil.weight > .002) {
            Matrix4f dome = new Matrix4f(event.getModelViewMatrix()).scale(mc.gameRenderer.getDepthFar()*.9f/64);
            ScarletSky.render(buffers.getBuffer(SKY),dome,veil.seconds,veil.weight);
            buffers.endBatch(SKY);
        }
        for (var bloom : BLOOMS) {
            var p = bloom.base();
            double time = (now - bloom.start() + partial) / 20.;
            double distance = ScarletWastes.distance(camera,p);
            double extent = time < CHARGE+3 ? 276 : ScarletWastes.RADIUS+12;
            if (time <= 0 || distance > ScarletWastes.RANGE || !event.getFrustum().isVisible(new AABB(
                    p.x-extent,p.y-48,p.z-extent,p.x+extent,p.y+270,p.z+extent))) continue;
            Matrix4f world = new Matrix4f(event.getModelViewMatrix())
                    .translate((float)(p.x-camera.x),(float)(p.y-camera.y),(float)(p.z-camera.z));
            boolean far = distance > 335 || BLOOMS.size() > 3;
            double opening = time-CHARGE;
            double seed = .26*smooth((opening+1.44)/.68)-.18*smooth((opening+.68)/.56);
            double surge = 1.015*(1-pow(1-Math.clamp(opening/1.06,0,1),3));
            double size = SIZE*(seed+surge-.095*smooth((opening-1.06)/1.25))*(1-.25*smooth((time-LIFE+6)/6));
            if (size > .001) {
                var vertices = buffers.getBuffer(FACETS);
                flower(vertices, world, bloom.yaw(), time, size, far ? RoseMesh.FAR : RoseMesh.FULL);
                if (time > CHARGE+.8) rain(vertices, new org.joml.Matrix4f(world).scale(bloom.radius()/192f,1,bloom.radius()/192f), bloom.yaw(), time, camera.subtract(p), mc.options.particles().get(), far);
                buffers.endBatch(FACETS);
            }
            if (opening < 2.6) {
                ScarletEnergy.emit(buffers.getBuffer(GLOW),world,event.getCamera(),bloom.yaw(),time);
                buffers.endBatch(GLOW);
            }
        }
    }

    private static void flower(VertexConsumer out, Matrix4f world, float yaw, double time, double size, RoseMesh mesh) {
        // The axis stays vertical. A player below sees the reverse of these same facets.
        Matrix4f heart = new Matrix4f(world)
                .translate(0,(float)(ScarletWastes.HEIGHT + sin(.35*time)),0)
                .rotateY((float)(yaw + rotation(time)%(2*PI))).scale((float)size);
        Matrix4f sheet = new Matrix4f();
        int stride = mesh.width+1;
        for (int index=0; index<mesh.petals.length; index++) {
            RoseMesh.Petal p = mesh.petals[index];
            boolean support = index >= RoseMesh.COUNT;
            float bud = (float)(1-smooth((time - CHARGE - 1.83*pow(1-p.layer,1.35))/(1.05+2.1*(1-p.layer))));
            double wilt = smooth((time - LIFE + 3 + 3*p.layer)/3);
            float a = (float)p.angle;
            sheet.set(heart);
            if (support) {
                sheet.scale((float)(1-smooth((time-LIFE+2)/2)));
            } else {
                if (wilt >= 1) continue;
                double recoil = smooth((time-CHARGE-.36)/.69)*(1-smooth((time-CHARGE-1.05)/1.38));
                float fold = (float)(.025*sin(time*.7+p.angle) - .076*p.layer*recoil - wilt*.89);
                sheet.rotateY(-a).translate((float)(p.layer*wilt*15),(float)(-wilt*39),0)
                        .rotateZ(fold).scale((float)(1-wilt)).rotateY(a);
            }
            float pulse = (float)(.46*pow(.5+.5*cos(1.54*time-p.angle-4*p.layer),4));
            for (int row=0; row<mesh.height; row++) {
                int start = row*stride;
                for (int k=start; k<start+mesh.width; k++) {
                    petalVertex(out,sheet,p,k,bud,pulse);
                    petalVertex(out,sheet,p,k+1,bud,pulse);
                    petalVertex(out,sheet,p,k+1+stride,bud,pulse);
                    petalVertex(out,sheet,p,k+stride,bud,pulse);
                }
            }
        }
    }

    private static void petalVertex(VertexConsumer out, Matrix4f pose, RoseMesh.Petal p, int k, float bud, float pulse) {
        int color = p.colors[k];
        if (p.seam[k] != 0) color = 0xff000000 | RoseMesh.blend(color,0xff796b,pulse*p.seam[k]*.01);
        if (bud == 0) {
            point(out,pose,p.x[k],p.y[k],p.z[k],color);
            return;
        }
        point(out,pose,p.x[k]+bud*(p.budX[k]-p.x[k]),p.y[k]+bud*(p.budY[k]-p.y[k]),
                p.z[k]+bud*(p.budZ[k]-p.z[k]),color);
    }

    private static void point(VertexConsumer out, Matrix4f pose, float x, float y, float z, int color) {
        out.addVertex(pose,x,y,z).setColor(color);
    }

    private static void rain(VertexConsumer out, Matrix4f world, float yaw, double time, Vec3 eye,
                             ParticleStatus setting, boolean far) {
        int count = far ? 900 : switch (setting) {
            case MINIMAL -> 1440;
            case DECREASED -> 2250;
            default -> RAIN.length;
        };
        Matrix4f leaf = new Matrix4f();
        double end = smooth((LIFE-time)/2.5);
        double gust = 3.6*sin(time*.56);
        double first = (time-CHARGE-.8)/(OPEN-CHARGE-.8);
        for (int i=0; i<count; i++) {
            Drop d = RAIN[i];
            // Accelerated first wave reaches the casting plane at precisely the infection cue.
            double cycle = (time < OPEN ? .75*first : .75+(time-OPEN)/d.period) - d.phase;
            if (cycle < 0) continue;
            double u = cycle-floor(cycle);
            double wind = time*d.spin + d.angle;
            // After release the angular motion decays even as the flower changes speed.
            double age = cycle < 1 && d.phase < .75
                    ? time-CHARGE-.8-d.phase*(OPEN-CHARGE-.8)/.75 : u*d.period;
            double a = d.angle - yaw - rotation(time-age+age/(1+.48*age)) + .059*sin(wind*.41);
            double r = d.radius*(.65 + .35*smooth(u*1.7)) + 2.25*sin(wind);
            double x = r*cos(a) + gust;
            double z = r*sin(a) + 2.6*cos(wind*.55);
            double y = 126 - u*168 + sin(wind)*.72 - 9*cos(d.angle)*d.phase;
            double dist2 = eye.distanceToSqr(x,y,z);
            if (dist2 < 9) continue;
            // Prevent a close flake from occupying the whole sight line.
            double angularLimit = sqrt(dist2)*.019;
            float size = (float)(min(d.size,angularLimit)*end*smooth(u*11)*smooth((1-u)*8)*smooth((dist2-9)/128));
            if (size < .02f) continue;
            leaf.set(world).translate((float)x,(float)y,(float)z).rotateY((float)wind)
                    .rotateZ((float)(.83*sin(wind*.87))).rotateX((float)(wind*.64)).scale(size);
            point(out,leaf,0,-1.13f,0,d.shadow);
            point(out,leaf,-.71f,.11f,.32f,d.shadow);
            point(out,leaf,-.44f,.64f,.29f,d.face);
            point(out,leaf,0,.91f,0,0xffff4143);
            point(out,leaf,0,-1.13f,0,d.shadow);
            point(out,leaf,0,.91f,0,0xffff4143);
            point(out,leaf,.6f,.56f,.25f,d.face);
            point(out,leaf,.5f,-.14f,.38f,d.face);
        }
    }
}
