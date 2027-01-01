package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.SunQuestPayload;
import com.hkin.programmable_staff.spell.ModEffects;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.*;

import static com.hkin.programmable_staff.network.SunQuestPayload.*;

/** Draw sky and near-field bodies together. A second pass per sun would copy the full scene each time. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class CultivatedSky {
    private CultivatedSky() {}
    private static final WorldSpellPass PASS = new WorldSpellPass();
    private static final int TEXELS = 3;  // sphere, phase, contact axis
    private static final FloatBuffer pixels = BufferUtils.createFloatBuffer(MAX_BODIES * TEXELS * 4);
    private static final ArrayList<Visible> visible = new ArrayList<>();
    private static int texture;
    private static ShaderInstance program, fragments;
    private static SunQuestPayload state;
    private static boolean captured;
    private static int terrainDepth, depthWidth, depthHeight;
    private static long received;
    private static Set<UUID> crowns = Set.of();
    record Visible(Pose pose, Vec3 delta, double distance) {}

    public static void receive(SunQuestPayload packet) {
        var level = Minecraft.getInstance().level;
        if (level == null || !packet.dimension().equals(level.dimension().location())) return;
        received = level.getGameTime();
        state = packet;
        crowns = Set.copyOf(packet.crowns());
        if (packet.bodies().isEmpty()) release();
    }

    static boolean crowned(UUID id) { return crowns.contains(id); }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "stellar_fragments"),
                DefaultVertexFormat.POSITION_TEX_COLOR), shader -> fragments = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "cultivated_sky"),
                DefaultVertexFormat.POSITION), shader -> program = shader);
    }

    private static void release() {
        if (texture != 0) GlStateManager._deleteTexture(texture);
        texture = 0;
        if (terrainDepth != 0) GlStateManager._deleteTexture(terrainDepth);
        terrainDepth = 0;
        captured = false;
        visible.clear();
        DarkSunDebris.clear();
        PASS.release();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            release();
            state = null;
            crowns = Set.of();
        }
    }

    // The shattered shells share the depth buffer with the world. The sky pass
    // below can therefore light and occlude their front AND back sides correctly.
    private static void fracture(RenderLevelStageEvent event, double elapsed) {
        if (fragments == null) return;
        BufferBuilder batch = null;
        int count = 0;
        for (int i=visible.size()-1;i>=0 && count<3;--i) {
            var view = visible.get(i);
            if (view.distance>370.) break;
            var body = view.pose;
            if (body.phase()!=MERGER || body.age()>=255) continue;
            if (batch==null)
                batch = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_TEX_COLOR);
            var out = batch;
            StellarFragments.draw((x,y,z,u,v,edge,day,seed,light) ->
                            out.addVertex(x,y,z).setUv(u,v).setColor(edge,day,seed,light),
                    view.delta.toVector3f(),body.impactAxis().toVector3f(),
                    body.age()+(body.chilled()?0.f:(float)elapsed));
            ++count;
        }
        if (batch==null) return;
        var mesh = batch.build();
        if (mesh==null) return;
        boolean write = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int function = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        var previous = RenderSystem.getShader();
        try {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShader(() -> fragments);
            fragments.safeGetUniform("Clip").set(new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()));
            BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.setShader(() -> previous);
            RenderSystem.depthMask(write);
            RenderSystem.depthFunc(function);
            if (!depth) RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull();
            if (blend) RenderSystem.enableBlend();
        }
    }

    private static void upload() {
        int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (texture == 0) {
                texture = GlStateManager._genTexture();
                GlStateManager._bindTexture(texture);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, TEXELS * MAX_BODIES, 1, 0,
                        GL11.GL_RGBA, GL11.GL_FLOAT, 0L);
            } else GlStateManager._bindTexture(texture);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, visible.size()*TEXELS, 1,
                    GL11.GL_RGBA, GL11.GL_FLOAT, pixels.flip());
        } finally {
            GlStateManager._bindTexture(old);
        }
    }

    // Preserve depth before translucent clouds. Sample it only when a distant sun is visible.
    private static void rememberTerrain(Minecraft mc) {
        captured = false;
        var scene = mc.getMainRenderTarget();
        if (GlStateManager.getBoundFramebuffer() != scene.frameBufferId || scene.getDepthTextureId() < 0
                || scene.width < 1 || scene.height < 1) return;
        int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (terrainDepth == 0 || depthWidth != scene.width || depthHeight != scene.height) {
                if (terrainDepth == 0) terrainDepth = GlStateManager._genTexture();
                GlStateManager._bindTexture(terrainDepth);
                depthWidth = scene.width;
                depthHeight = scene.height;
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT32F, depthWidth, depthHeight, 0,
                        GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, 0L);
            } else GlStateManager._bindTexture(terrainDepth);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, scene.width, scene.height);
            captured = true;
        } finally {
            GlStateManager._bindTexture(old);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderLevelStageEvent event) {
        boolean beforeClouds = event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if ((!beforeClouds && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) ||
                state == null || state.bodies().isEmpty() || program == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !state.dimension().equals(mc.level.dimension().location())) return;
        double now = (double)mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double drift = Math.clamp(received - state.tick(), 0L, 2L);
        double elapsed = Math.clamp(now - received + drift, 0, 21);
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        var proj = event.getProjectionMatrix();
        visible.clear();
        if (beforeClouds) captured = false;
        Vec3 focus = new Vec3(0,1,0);
        float collapse = 0;
        double nearestImpact = Double.POSITIVE_INFINITY;
        for (var body : state.bodies()) {
            Vec3 rel = body.center().subtract(eye).add(body.velocity().scale(Math.min(3, elapsed)));
            double distance = rel.length();
            boolean distant = body.phase() == SUN && body.center().y >= 1000 && distance > 500;
            if (beforeClouds && !distant) continue;
            if (body.phase() >= MERGER) {
                if (distance > 40000) continue;
                if (distance < nearestImpact) {
                    nearestImpact = distance;
                    focus = rel;
                    float time = body.age() + (body.chilled() ? 0 : (float)elapsed);
                    // Only the authoritative flash can ignite the scene.
                    collapse = body.phase() == FLASH ? 600 + time : Math.min(time, 599.99f);
                }
            } else {
                // Ignore off-screen bodies, but keep the corona beyond the normal far plane.
                if (distance > Math.max(40000, body.radius()*4000)) continue;
                var cam = event.getModelViewMatrix().transformDirection(rel.toVector3f());
                double pad = Math.max(5.5*body.radius(), distance*.116);
                if (cam.z > pad || (Math.abs(cam.x)-pad)*Math.abs(proj.m00()) > -cam.z + pad
                        || (Math.abs(cam.y)-pad)*Math.abs(proj.m11()) > -cam.z + pad) continue;
            }
            if (beforeClouds) {
                rememberTerrain(mc);
                return;
            }
            visible.add(new Visible(body, rel, distance));
        }
        if (beforeClouds) return;
        if (visible.isEmpty()) {
            DarkSunDebris.clear();
            return;
        }
        visible.sort(Comparator.comparingDouble(Visible::distance).reversed());
        pixels.clear();
        for (var view : visible) {
            var body = view.pose;
            pixels.put((float)view.delta.x).put((float)view.delta.y).put((float)view.delta.z).put(body.radius());
            pixels.put(body.phase()).put(body.age() + (body.chilled() ? 0 : (float)elapsed));
            pixels.put(body.element()).put((body.chilled() ? 1 : 0) + (body.stable() ? 2 : 0));
            Vec3 axis = body.impactAxis();
            pixels.put((float)axis.x).put((float)axis.y).put((float)axis.z).put(0f);
        }
        DarkSunDebris.render(mc, event, visible, now, elapsed);
        fracture(event,elapsed);
        upload();
        float clock = (float)((now % 24000) / 20);
        float timer = collapse;
        boolean sight = mc.player != null && mc.player.hasEffect(ModEffects.SUN_SIGHT);
        PASS.draw(mc, event, program, focus, s -> {
            s.setSampler("Bodies", texture);
            s.setSampler("Terrain", captured ? terrainDepth : mc.getMainRenderTarget().getDepthTextureId());
            s.safeGetUniform("Count").set(visible.size());
            s.safeGetUniform("Phase").set(timer, clock, sight ? 1f : 0f);
        });
    }
}
