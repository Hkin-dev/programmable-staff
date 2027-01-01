package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.SolarSkyPayload;
import com.hkin.programmable_staff.spell.SolarSphere;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class SolarSky {
    private static final WorldSpellPass PASS = new WorldSpellPass();
    private static ShaderInstance program;
    private static final List<Sun> active = new ArrayList<>(), pending = new ArrayList<>();
    private static int texture;
    private static FloatBuffer data;
    private static int width;
    private static Branch tree;

    // Depth-first bounds let fragments skip whole groups of distant suns. Expand the bounds
    // for the full corona and three ticks of client extrapolation, including moving bodies.
    private record Branch(Vec3 low, Vec3 high, int from, int to, Branch left, Branch right) {
        static Branch build(int from, int to) {
            if (to-from <= 12) return new Branch(null,null,from,to,null,null);
            double x0=Double.MAX_VALUE, y0=x0, z0=x0, x1=-x0, y1=-x0, z1=-x0;
            for (int i=from; i<to; i++) {
                var sun = active.get(i);
                Vec3 c = sun.sphere.center();
                double pad = 5.5*sun.sphere.radius()+3*sun.wave.velocity().length();
                x0=Math.min(x0,c.x-pad); y0=Math.min(y0,c.y-pad); z0=Math.min(z0,c.z-pad);
                x1=Math.max(x1,c.x+pad); y1=Math.max(y1,c.y+pad); z1=Math.max(z1,c.z+pad);
            }
            var axis = net.minecraft.core.Direction.Axis.X;
            if (z1-z0 > x1-x0) axis = net.minecraft.core.Direction.Axis.Z;
            if (y1-y0 > Math.max(x1-x0,z1-z0)) axis = net.minecraft.core.Direction.Axis.Y;
            var split = axis;
            active.subList(from,to).sort(Comparator.comparingDouble(b -> b.sphere.center().get(split)));
            int mid = (from+to)>>>1;
            return new Branch(new Vec3(x0,y0,z0),new Vec3(x1,y1,z1),from,to,build(from,mid),build(mid,to));
        }

        void pack(Vec3 camera, double now) {
            if (left == null) {
                for (int i=from; i<to; i++) {
                    var sun = active.get(i);
                    if (now >= sun.wave.end()) continue;
                    put(sun.relative(camera, now),sun.sphere.radius());
                }
                return;
            }
            int jump = data.position()+7;
            put(low.subtract(camera), -1);
            put(high.subtract(camera), 0);
            left.pack(camera,now);
            right.pack(camera,now);
            data.put(jump, data.position()/4);
        }

        static void put(Vec3 v, float w) {
            data.put((float)v.x).put((float)v.y).put((float)v.z).put(w);
        }
    }

    private record Sun(SolarSphere sphere, SolarSkyPayload.Wave wave, long tick) {
        Vec3 relative(Vec3 camera, double now) {
            Vec3 delta = sphere.center().subtract(camera);
            if (wave.velocity().lengthSqr() == 0) return delta;
            return delta.add(wave.velocity().scale(Math.clamp(now-tick,0.,3.)));
        }
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "solar_sky"),
                DefaultVertexFormat.POSITION), shader -> program = shader);
    }

    public static void receive(SolarSkyPayload snapshot) {
        var level = Minecraft.getInstance().level;
        if (level != null && snapshot.dimension().equals(level.dimension().location())) {
            if (snapshot.first()) pending.clear();
            for (var wave : snapshot.waves()) {
                for (int i = 0; i < wave.count(); i++) {
                    var sphere = wave.displaced() ? new SolarSphere(wave.origin(), wave.radius())
                            : SolarSphere.spawn(wave.slot()+i, wave.origin(), wave.tilt());
                    pending.add(new Sun(sphere, wave, snapshot.tick()));
                }
            }
            if (snapshot.last()) {
                active.clear();
                active.addAll(pending);
                tree = Branch.build(0, active.size());
                pending.clear();
                if (active.isEmpty()) release();
            }
        }
    }

    private static void release() {
        tree = null;
        if (texture != 0) GlStateManager._deleteTexture(texture);
        texture = 0;
        if (data != null) MemoryUtil.memFree(data);
        data = null;
        PASS.release();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            pending.clear();
            active.clear();
            release();
        }
    }

    private static float strength(double partial) {
        var mc = Minecraft.getInstance();
        if (active.isEmpty() || mc.level == null || program == null ||
                mc.gameRenderer.getMainCamera().getFluidInCamera()!=FogType.NONE) return 0;
        double now = mc.level.getGameTime()+partial;
        float light = 0;
        for (var sun : active) {
            var w = sun.wave;
            float x = (float)Math.clamp(Math.min((now-w.start())/12.,(w.end()-now)/16.), 0., 1.);
            light = Math.max(light, x*x*(3-2*x));
            if (light == 1) break;
        }
        return light;
    }

    // One RGBA32F texel per body plus two per branch, all camera-relative before narrowing.
    private static void prepare(int size) {
        if (data == null || data.capacity() < size*4) {
            if (data != null) MemoryUtil.memFree(data);
            width = Math.min(2048, Integer.highestOneBit(size)*2);
            int height = (size + width - 1) / width;
            data = MemoryUtil.memAllocFloat(4*width*height);
            if (texture == 0) texture = GlStateManager._genTexture();
            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GlStateManager._bindTexture(texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, width, height, 0,
                    GL11.GL_RGBA, GL11.GL_FLOAT, 0L);
            GlStateManager._bindTexture(previous);
        }
        data.clear();
    }

    public static boolean hideClouds() { return strength(0) > .03f; }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        float f = strength(event.getPartialTick())*.68f;
        if (f <= 0) return;
        event.setRed(event.getRed()*(1-f) + f);
        event.setGreen(event.getGreen()*(1-f) + f*.49f);
        event.setBlue(event.getBlue()*(1-f) + f*.18f);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float strength = strength(partial);
        if (mc.level == null || strength <= 0) return;
        double now = mc.level.getGameTime()+partial;
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 axis = new Vec3(0,1,0);
        double largest = -1;
        int count = 0;
        for (var sun : active) {
            if (now >= sun.wave.end()) continue;
            Vec3 p = sun.relative(camera, now);
            float r = sun.sphere.radius();
            double size = r*r / Math.max(1., p.lengthSqr());
            if (size > largest) {
                largest = size;
                if (p.lengthSqr() > .01) axis = p.normalize();
            }
            count++;
        }
        if (count == 0) return;
        prepare(active.size()*2);
        tree.pack(camera,now);
        int texels = data.position()/4;
        float visible = count;
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager._bindTexture(texture);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, width, (texels+width-1)/width,
                GL11.GL_RGBA, GL11.GL_FLOAT, data.rewind());
        GlStateManager._bindTexture(previous);
        PASS.draw(mc,event,program,axis,s -> {
            s.setSampler("Bodies", texture);
            s.safeGetUniform("Texels").set(texels);
            s.safeGetUniform("Phase").set(visible, (float)((now%120000)/20), strength);
        });
    }
}
