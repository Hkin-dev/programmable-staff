package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.CelestialPayload;
import com.hkin.programmable_staff.spell.CelestialSpell;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

import java.util.HashSet;
import java.util.Set;

import static java.lang.Math.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class CelestialRenderer {
    private static final Set<CelestialPayload> FIELDS = new HashSet<>();
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/block/snow.png");
    private static final double CIRCLE = 2*PI;
    private final VertexConsumer buffer;
    private final Matrix4f matrix;
    private final CelestialPayload field;
    private final double t;
    private double opacity;

    public static void receive(CelestialPayload field) {
        var level = Minecraft.getInstance().level;
        if (level != null && field.dimension().equals(level.dimension().location())) FIELDS.add(field);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) FIELDS.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || FIELDS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var level = mc.level;
        long now = level.getGameTime();
        FIELDS.removeIf(f -> !level.dimension().location().equals(f.dimension()) || now-f.start() >= f.kind().duration);
        var type = RenderType.entityTranslucentEmissive(WHITE);
        var buffers = mc.renderBuffers().bufferSource();
        var stack = e.getPoseStack();
        for (var field : FIELDS) {
            var p = field.base();
            double age = now-field.start()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
            if (age < 0 || !e.getFrustum().isVisible(new AABB(p,p).inflate(125,256,125))) continue;
            var offset = p.subtract(e.getCamera().getPosition());
            stack.pushPose();
            stack.translate(offset.x,offset.y,offset.z);
            var draw = new CelestialRenderer(buffers.getBuffer(type), stack.last().pose(), field, age);
            draw.draw();
            stack.popPose();
        }
        buffers.endBatch(type);
    }

    private CelestialRenderer(VertexConsumer buffer, Matrix4f matrix, CelestialPayload field, double t) {
        this.buffer = buffer;
        this.matrix = matrix;
        this.field = field;
        this.t = t;
        this.opacity = smooth(t/14) * smooth((field.kind().duration-t)/22);
    }

    private void point(Vec3 p, int color) {
        buffer.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                .setColor((color&0xffffff) | ((int)((color>>>24)*opacity)<<24))
                .setUv(.52f,.52f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int bottom, int top) {
        point(a,bottom); point(b,bottom); point(c,top); point(d,top);
    }

    private static double smooth(double x) {
        x = clamp(x,0,1);
        return x*x*(3-2*x);
    }

    private static Vec3 polar(double r, double a, double y) {
        return new Vec3(r*cos(a),y,r*sin(a));
    }

    private void ring(Vec3 p, double r, double width, double lift, int n, int color) {
        for (int i=0; i<n; i++) {
            double a = CIRCLE*i/n, b = CIRCLE*(i+1)/n;
            quad(p.add(polar(r,a,0)),p.add(polar(r,b,0)),p.add(polar(r+width,b,lift)),
                    p.add(polar(r+width,a,lift)),color, lift == 0 ? color : color & 0xffffff);
        }
    }

    private void draw() {
        double r = CelestialSpell.front(field.kind(), t);
        switch (field.kind()) {
            case SOLAR_DESCENT -> {
                if (r > 0) ring(new Vec3(0,.4,0),r,.8,3.5,128,0xccff9325);
            }
            case SKYFALL -> {
                double f = min(1,t/CelestialSpell.IMPACT);
                if (f < 1) {
                    Vec3 p = new Vec3(0, 164*(1-f*f) + 2,0);
                    ring(new Vec3(0,.22,0), 8+30*f,.9,0,120,0xbaff5722);
                    ring(new Vec3(0,.3,0), 6+13*f,1,5,64,0x94ff9331);
                    meteor(p,14);
                } else {
                    double a = t-CelestialSpell.IMPACT;
                    ring(new Vec3(0,1,0),r,2,15*(1-a/110),96,0xebffad42);
                    ring(new Vec3(0,1,0),r+1,3,0,96,0x89fffbd1);
                    for (int i=0;i<88;i++) {
                        double d = a*(.36+.005*(i%37));
                        double y = a*(.8+.046*(i%23))-.023*a*a;
                        if (y > 0) crystal(polar(d,i*2.4,y),.45+(i%5)*.19,2.6,i,0xff632637,0xffffa622);
                    }
                }
            }
            case PERMAFROST -> winter(r);
            case STAR_BLADES -> blades();
        }
    }

    private void meteor(Vec3 p, double radius) {
        if (radius < .04) return;
        int n = 40;
        double spin = t*.043;
        var prev = new Vec3[n+1];
        for (int row=0;row<=n/2;row++) {
            double lat = CIRCLE*row/n - PI/2;
            Vec3 last = null, lower = null;
            for (int j=0;j<=n;j++) {
                double lon = CIRCLE*j/n;
                double x = cos(lat)*cos(lon), z = cos(lat)*sin(lon), y = sin(lat);
                double noise = sin(x*10+cos(y*8))*cos(z*13-3*x) + .5*sin(y*22+x*15+z*21);
                double u = radius*(1 + noise*.101);
                Vec3 v = p.add(polar(u*cos(lat),lon+spin,u*y).xRot((float)(t*.028)));
                if (row > 0 && j > 0) {
                    double heat = noise + .35*sin(42*y+sin(13*x)+t*.07);
                    int color = abs(heat)<.093 ? 0xffffdf56 : abs(heat)<.23 ? 0xffff5c0c :
                            heat > .68 ? 0xff281e28 : heat > 0 ? 0xff55343a : 0xff331c26;
                    quad(lower,prev[j],v,last,color,color);
                }
                lower = prev[j]; prev[j] = v; last = v;
            }
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 view = camera.subtract(field.base()).subtract(p);
        Vec3 u = view.cross(new Vec3(0,1,0)).normalize();
        Vec3 vertical = view.cross(u).normalize();
        // A soft rim stays tangent to the globe, even when viewed from below.
        for (int i=0;i<96;i++) {
            double a = i*CIRCLE/96, b = (i+1)*CIRCLE/96;
            var left = u.scale(cos(a)).add(vertical.scale(sin(a)));
            var right = u.scale(cos(b)).add(vertical.scale(sin(b)));
            quad(p.add(left.scale(radius*.97)), p.add(right.scale(radius*.97)),
                    p.add(right.scale(radius*1.3)), p.add(left.scale(radius*1.3)),
                    0x8aff4d12, 0x00ff4400);
        }
        wake(p, radius);
    }

    private void wake(Vec3 p, double radius) {
        for (int i=0;i<72;i++) {
            double angle = i*2.39996;
            double h = 21+57*(.5+.5*sin(i*3.7+t*.1));
            double r = radius*(.84+.21*sin(i*83.2));
            var a = p.add(polar(r,angle,1));
            var b = p.add(polar(r,angle+.32,1));
            for (int j=1;j<=7;j++) {
                double f = j/7.;
                double phase = i+t*.18-f*7;
                double w = r*(1 - f*.38) + 2*sin(phase);
                double theta = angle + .23*sin(phase*.85);
                var c = p.add(polar(w,theta+.32*(1-f),h*f));
                var d = p.add(polar(w,theta,h*f));
                int color = j<3 ? 0xffc224 : j<5 ? 0xff5913 : 0x912531;
                quad(a,b,c,d,color|((8-j)*20<<24),color|((7-j)*20<<24));
                a=d; b=c;
            }
            double f = (i*11.34+t*.031)%1;
            Vec3 chip = p.add(polar(radius*(1.1+.76*f),angle,4+f*52));
            crystal(chip,(1-f)*.96,2+f*3,angle,0xff46202c,0xffff7c19);
        }
    }

    private void crystal(Vec3 p, double w, double h, double angle, int dark, int light) {
        var tip = p.add(polar(.52*w,angle,h));
        for (int i=0;i<5;i++) {
            var a = p.add(polar(w,angle+i*CIRCLE/5,0));
            var b = p.add(polar(w,angle+(i+1)*CIRCLE/5,0));
            quad(a,b,tip,tip,dark,i%2 == 0 ? light : dark);
        }
    }

    private void winter(double r) {
        double a = t*.009;
        Vec3 hub = new Vec3(0, 14+sin(t*.04), 0);
        ring(hub,14,.4,0,72,0xdce5ffff);
        ring(hub,15,.22,0,72,0xdc55bfff);
        for (int i=0;i<6;i++) {
            double d = i*PI/3+a;
            Vec3 end = hub.add(polar(14,d,0));
            Vec3 half = hub.add(polar(6,d,0));
            Vec3 w = polar(.38,d+PI/2,0);
            quad(hub.subtract(w),hub.add(w),end,end,0xff72dcff,0xfff6ffff);
            for (int sign : new int[]{-1,1}) {
                var tip = half.add(polar(6,d+sign*.92,0));
                quad(half.subtract(w),half.add(w),tip,tip,0xff72dcff,0xffffffff);
            }
        }
        if (r <= 0) return;
        var level = Minecraft.getInstance().level;
        var base = field.base();
        int count = 36+(int)(r*1.6);
        for (int i=0;i<count;i++) {
            double theta = i*CIRCLE/count;
            double distance = max(0, r-3+2*sin(i*13));
            var foot = polar(distance, theta, 0);
            var pos = net.minecraft.core.BlockPos.containing(base.add(foot));
            if (!level.hasChunkAt(pos)) continue;
            double h = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    pos.getX(),pos.getZ())-base.y;
            if (abs(h) > 96) continue;
            foot = foot.add(0,h-.5,0);
            crystal(foot,1.35,5+3*sin(i*47+t*.09),theta,0x9d2474de,0xedecffff);
            for (int j=0;j<3;j++) {
                double y = (1500+i*73+j*5-t*.14)%16;
                Vec3 p = foot.add(sin(t*.08+i), y, cos(j+t*.06));
                Vec3 w = polar(.17, theta+.6,0);
                quad(p.subtract(w),p.add(w),p.add(0,.6,0),p.add(0,.6,0),0xffddffff,0x83bcfdff);
            }
        }
    }

    private void blades() {
        for (int i=0; i<field.heights().size(); i++) {
            double age = t-CelestialSpell.bladeTime(i);
            if (age < -54) continue;
            Vec3 base = field.base();
            var p = CelestialSpell.blade(Vec3.ZERO,i).add(0,field.heights().get(i)-base.y,0);
            double scale = i == 0 ? 1.7 : .82+.32*cos(i*31);
            double a = i*1.47;
            if (age < 0) ring(p.add(0,.18,0), 4.35,.22,0,24,0xd8ffda77);
            double fall = clamp(1+age/23,0,1);
            double y = (1-fall*fall)*(75+12*sin(i)) - 3*scale;
            Vec3 point = p.add(0,y,0);
            if (age < 0 && fall > 0) ring(point,.76,.8,36,6,0xa68dcdff);
            if (age >= 0 && age < 14) ring(p,age*.38,.5,5-age*.3,18,0xadeec8ff);
            blade(point,scale*smooth((age+54)/13),a);
        }
    }

    private void blade(Vec3 p, double s, double a) {
        var axis = polar(.15,a+.5,1).scale(s);
        var w = polar(s,a,0);
        var n = polar(.42*s,a+PI/2,0);
        Vec3 guard = p.add(axis.scale(15));
        Vec3 tip = p.add(axis.scale(4));
        for (int sign : new int[]{-1,1}) {
            var edge = w.scale(sign);
            var ridge = n.scale(sign);
            var wing = guard.add(edge.scale(4)).subtract(axis.scale(1.2));
            quad(guard.add(edge),guard.add(ridge),tip.add(ridge),tip.add(edge.scale(.8)),0xff7689df,0xffb9fcff);
            quad(guard.add(ridge),guard.subtract(edge),tip.subtract(edge.scale(.8)),tip.add(ridge),0xff283075,0xff649ff3);
            quad(tip.add(edge.scale(.8)),tip.add(ridge),p,p,0xffcafaff,0xffffffff);
            quad(tip.add(ridge),tip.subtract(edge.scale(.8)),p,p,0xff5daaff,0xfff5ffff);
            quad(guard.add(ridge),guard.add(ridge.scale(1.4)),tip.add(ridge.scale(1.4)),tip.add(ridge),
                    0xfffffbd1,0xff92ffff);
            quad(guard.subtract(axis),guard.add(axis),wing.add(axis.scale(.8)),wing,0xffae5224,0xffffee93);
            quad(guard.add(edge.scale(.4)),guard.subtract(edge.scale(.4)),guard.add(axis.scale(4)).subtract(edge.scale(.28)),
                    guard.add(axis.scale(4)).add(edge.scale(.28)),0xff582154,0xffffcd54);
            quad(guard.add(ridge.scale(1.3)),guard.subtract(ridge.scale(1.3)),guard.add(axis.scale(4)).subtract(ridge),
                    guard.add(axis.scale(4)).add(ridge),0xff61365e,0xffde8028);
        }
        crystal(guard.subtract(axis.scale(.9)),1.1*s,2.4*s,a,0xffa94af9,0xffffea9f);
        crystal(guard.add(axis.scale(3.9)),.74*s,1.75*s,a,0xffffa922,0xffffffca);
    }
}
