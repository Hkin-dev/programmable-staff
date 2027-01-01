package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

import java.io.IOException;
import java.util.Arrays;
import java.util.IdentityHashMap;

import static org.lwjgl.opengl.GL32C.*;

/** Dense volleys reuse the original meshes. Small casts, outlines and shader failures use the entity renderer. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class ProjectileBatch {
    // 48 matrices plus the camera fit OpenGL 3.2's minimum vertex uniform budget.
    private static final int GROUP = 48;
    private static final Mesh ICE = new Mesh(), SHARD = new Mesh();
    private static final IdentityHashMap<ElementalProjectile, Boolean> seen = new IdentityHashMap<>();
    private static final float[] page = new float[GROUP * 16];
    private static int program, models, clip;
    private static boolean active;
    private static final PoseStack local = new PoseStack();

    private ProjectileBatch() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        ICE.release();
        SHARD.release();
        program = 0;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "projectile_mesh"),
                    DefaultVertexFormat.POSITION_COLOR), s -> {
                int id = s.getId();
                models = glGetUniformLocation(id, "Models[0]");
                clip = glGetUniformLocation(id, "Clip");
                if ((models | clip) >= 0) program = id;
                else LogUtils.getLogger().warn("Projectile mesh uniforms unavailable, retaining entity geometry");
            });
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Cannot load projectile mesh, retaining entity geometry", e);
        }
    }

    @SubscribeEvent
    public static void begin(RenderFrameEvent.Pre event) {
        clear();
        var mc = Minecraft.getInstance();
        if (mc.level == null || program == 0 || mc.getMainRenderTarget().getDepthTextureId() < 0) return;
        int count = 0;
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof ElementalProjectile p && p.isIce() && !p.isInvisible() && ++count >= 32) {
                active = true;
                return;
            }
        }
    }

    private static void clear() {
        active = false;
        seen.clear();
        ICE.count = SHARD.count = 0;
    }

    static boolean submit(ElementalProjectile shot, float partial, float seed) {
        if (!active || Minecraft.getInstance().shouldEntityAppearGlowing(shot)) return false;
        // Iris can visit the same body in both the shadow and the main pass.
        if (seen.put(shot, Boolean.TRUE) == null) {
            var mesh = shot.isShard() ? SHARD : ICE;
            float age = shot.tickCount + partial;
            var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var pos = shot.getPosition(partial).add(ProjectileMotion.offset(shot, partial)).subtract(eye);
            // Iris shadow poses are in light space. Build a camera-relative model
            // from the same interpolated flight state, regardless of which pass saw it first.
            local.pushPose();
            local.translate(pos.x, pos.y, pos.z);
            if (pos.lengthSqr() < 9 && shot.getOwner() == Minecraft.getInstance().player) {
                float scale = ProjectileMotion.nearScale(pos.length());
                local.scale(scale, scale, scale);
            }
            ProjectileMotion.align(local, shot, partial);
            local.mulPose(com.mojang.math.Axis.ZP.rotation(seed + age * .13F));
            mesh.append(local.last().pose());
            local.popPose();
        }
        return true;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
            ICE.release();
            SHARD.release();
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !active) return;
        active = false;
        if (seen.isEmpty() || program == 0) return;
        var target = Minecraft.getInstance().getMainRenderTarget();
        if (GlStateManager.getBoundFramebuffer() != target.frameBufferId) return;
        int oldProgram = glGetInteger(GL_CURRENT_PROGRAM), oldVao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int oldBuffer = glGetInteger(GL_ARRAY_BUFFER_BINDING);
        boolean mask = glGetBoolean(GL_DEPTH_WRITEMASK), depth = glIsEnabled(GL_DEPTH_TEST);
        boolean blend = glIsEnabled(GL_BLEND), cull = glIsEnabled(GL_CULL_FACE);
        try {
            glEnable(GL_DEPTH_TEST);
            glDepthMask(true);
            glDisable(GL_BLEND);
            glDisable(GL_CULL_FACE);
            glUseProgram(program);
            var transform = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
            glUniformMatrix4fv(clip, false, transform.get(new float[16]));
            ICE.draw();
            SHARD.draw();
        } finally {
            glBindBuffer(GL_ARRAY_BUFFER, oldBuffer);
            glBindVertexArray(oldVao);
            glUseProgram(oldProgram);
            glDepthMask(mask);
            if (!depth) glDisable(GL_DEPTH_TEST);
            if (blend) glEnable(GL_BLEND);
            if (cull) glEnable(GL_CULL_FACE);
            clear();
        }
    }

    private static final class Mesh {
        int vao, buffer, vertices, count;
        float[] instances = new float[16 * GROUP];

        void append(Matrix4f pose) {
            int at = count++ * 16;
            if (at == instances.length) instances = Arrays.copyOf(instances, at * 2);
            pose.get(instances, at);
        }

        void draw() {
            if (count == 0) return;
            if (vao == 0) upload();
            glBindVertexArray(vao);
            for (int start = 0; start < count; start += GROUP) {
                int n = Math.min(count - start, GROUP);
                System.arraycopy(instances, start * 16, page, 0, n * 16);
                glUniformMatrix4fv(models, false, page);
                glDrawArraysInstanced(GL_TRIANGLES, 0, vertices, n);
            }
        }

        void upload() {
            Builder builder = new Builder();
            ElementalProjectileRenderer.ice(new PoseStack(), builder, this == SHARD);
            vertices = builder.length / 6;
            vao = glGenVertexArrays();
            glBindVertexArray(vao);
            buffer = glGenBuffers();
            glBindBuffer(GL_ARRAY_BUFFER, buffer);
            glBufferData(GL_ARRAY_BUFFER, Arrays.copyOf(builder.data, builder.length), GL_STATIC_DRAW);
            for (String name : new String[]{"Position","Color"}) {
                int loc = glGetAttribLocation(program, name);
                glEnableVertexAttribArray(loc);
                glVertexAttribPointer(loc, 3, GL_FLOAT, false, 24, name.equals("Position") ? 0L : 12L);
            }
        }

        void release() {
            if (vao != 0) {
                glDeleteBuffers(buffer);
                glDeleteVertexArrays(vao);
                vao = buffer = 0;
            }
            instances = new float[GROUP * 16];
        }
    }

    /** Capture the untextured, opaque quads once, with the same colors and rotation as the normal path. */
    private static final class Builder implements VertexConsumer {
        private final float[] quad = new float[24];
        private float[] data = new float[4096];
        private int cursor, length;

        public VertexConsumer addVertex(float x, float y, float z) {
            quad[cursor++] = x; quad[cursor++] = y; quad[cursor++] = z;
            return this;
        }

        public VertexConsumer setColor(int r, int g, int b, int a) {
            quad[cursor++] = r / 255F; quad[cursor++] = g / 255F; quad[cursor++] = b / 255F;
            if (cursor == 24) {
                if (length + 36 > data.length) data = Arrays.copyOf(data, data.length * 2);
                System.arraycopy(quad, 0, data, length, 18);
                System.arraycopy(quad, 0, data, length + 18, 6);
                System.arraycopy(quad, 12, data, length + 24, 12);
                length += 36;
                cursor = 0;
            }
            return this;
        }
        public VertexConsumer setUv(float u, float v) { return this; }
        public VertexConsumer setUv1(int u, int v) { return this; }
        public VertexConsumer setUv2(int u, int v) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
