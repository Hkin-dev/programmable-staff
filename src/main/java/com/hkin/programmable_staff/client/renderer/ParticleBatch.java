package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

import java.io.IOException;

import static org.lwjgl.opengl.GL32C.*;

/** An empty VAO is sufficient. The shader expands each instance into four vertices. */
final class ParticleBatch {
    private ShaderInstance shader;
    private int vao, program, clip, viewport, origin, motion, params, well, tint, axis;
    private final float[] matrix = new float[16];
    private int oldProgram, oldArray, srcRGB, dstRGB, srcAlpha, dstAlpha;
    private boolean depth, mask, blend, cull;

    void register(RegisterShadersEvent event) {
        // The game owns this program, including disposal on F3+T.
        shader = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "spell_particles"),
                    DefaultVertexFormat.POSITION), loaded -> {
                shader = loaded;
                program = loaded.getId();
                clip = glGetUniformLocation(program, "Clip");
                viewport = glGetUniformLocation(program, "Viewport");
                origin = glGetUniformLocation(program, "Origin");
                motion = glGetUniformLocation(program, "Motion");
                params = glGetUniformLocation(program, "Params");
                well = glGetUniformLocation(program, "Well");
                tint = glGetUniformLocation(program, "Tint");
                axis = glGetUniformLocation(program, "Axis");
                if ((clip | viewport | origin | motion | params | well | tint | axis) < 0) {
                    shader = null;
                    LogUtils.getLogger().warn("Spell particle shader is missing uniforms. Keeping base spell visuals.");
                }
            });
        } catch (IOException | RuntimeException failure) {
            LogUtils.getLogger().warn("Spell particle shader unavailable. Keeping base spell visuals.", failure);
        }
    }

    boolean ready() { return shader != null; }

    void begin(Matrix4f transform, int width, int height) {
        if (vao == 0) vao = glGenVertexArrays();
        oldProgram = glGetInteger(GL_CURRENT_PROGRAM);
        oldArray = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        depth = glIsEnabled(GL_DEPTH_TEST);
        mask = glGetBoolean(GL_DEPTH_WRITEMASK);
        blend = glIsEnabled(GL_BLEND);
        cull = glIsEnabled(GL_CULL_FACE);
        srcRGB = glGetInteger(GL_BLEND_SRC_RGB);
        dstRGB = glGetInteger(GL_BLEND_DST_RGB);
        srcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
        dstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
        glEnable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ZERO, GL_ONE);
        glUseProgram(program);
        glBindVertexArray(vao);
        glUniformMatrix4fv(clip, false, transform.get(matrix));
        glUniform2f(viewport, width, height);
    }

    void draw(int count, SpellParticles.Style style, float x, float y, float z, float age, float seed,
              float vx, float vy, float vz, float radius, float alpha, int diameter,
              float wx, float wy, float wz, float pull) {
        glUniform4f(origin, x, y, z, age);
        glUniform4f(motion, vx, vy, vz, radius);
        glUniform4f(params, style.shape().id, seed, diameter, alpha);
        glUniform4f(well, wx, wy, wz, pull);
        int rgb = style.rgb();
        glUniform3f(tint, (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
        glUniform2f(axis, style.gravity(), style.ticks());
        glDrawArraysInstanced(GL_TRIANGLE_STRIP, 0, 4, count);
    }

    void end() {
        glBindVertexArray(oldArray);
        glUseProgram(oldProgram);
        glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha);
        glDepthMask(mask);
        restore(GL_DEPTH_TEST, depth);
        restore(GL_CULL_FACE, cull);
        restore(GL_BLEND, blend);
    }

    private static void restore(int state, boolean enabled) {
        if (enabled) glEnable(state);
        else glDisable(state);
    }

    void release() {
        if (vao != 0) glDeleteVertexArrays(vao);
        vao = 0;
    }
}
