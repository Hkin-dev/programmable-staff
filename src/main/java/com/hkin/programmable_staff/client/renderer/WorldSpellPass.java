package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.function.Consumer;

/** Composite against resolved world color AND depth, before the hand and HUD.
 * The private target receives only color. No depth blit across incompatible shader formats. */
final class WorldSpellPass {
    private TextureTarget scratch;

    void release() {
        if (scratch != null) {
            scratch.destroyBuffers();
            scratch = null;
        }
    }

    void draw(Minecraft mc, RenderLevelStageEvent event, ShaderInstance program, Vec3 core,
              Consumer<ShaderInstance> uniforms) {
        RenderTarget scene = mc.getMainRenderTarget();
        if (program == null || scene.width == 0 || scene.height == 0 || scene.getDepthTextureId() < 0) return;
        if (GlStateManager.getBoundFramebuffer() != scene.frameBufferId) return;
        int width = scene.width, height = scene.height;
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blending = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean culling = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean writing = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        var previous = RenderSystem.getShader();
        try {
            if (scratch == null) scratch = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            if (scratch.width != width || scratch.height != height) scratch.resize(width, height, Minecraft.ON_OSX);
            scratch.bindWrite(true);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(() -> program);
            program.setSampler("Scene", scene.getColorTextureId());
            program.setSampler("Depth", scene.getDepthTextureId());
            var projection = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
            program.safeGetUniform("Clip").set(projection);
            program.safeGetUniform("Unclip").set(new Matrix4f(projection).invert());
            program.safeGetUniform("Centre").set((float)core.x, (float)core.y, (float)core.z);
            uniforms.accept(program);
            var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            quad.addVertex(-1, -1, 0);
            quad.addVertex(1, -1, 0);
            quad.addVertex(1, 1, 0);
            quad.addVertex(-1, 1, 0);
            BufferUploader.drawWithShader(quad.buildOrThrow());
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, scratch.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, width, height, 0, 0, width, height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        } finally {
            scene.bindWrite(true);
            RenderSystem.setShader(() -> previous);
            RenderSystem.depthMask(writing);
            if (depth) RenderSystem.enableDepthTest();
            if (blending) RenderSystem.enableBlend();
            if (culling) RenderSystem.enableCull();
        }
    }
}
