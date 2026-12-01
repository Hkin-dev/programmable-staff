package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A glow per crystal material. The two orbiting stones of the chaos staff have separate centers. */
record CoreGlow(float x, float y, float z, float radius, int color, RenderType surface, int[] faceColors) {
    private static final ResourceLocation HALO = ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "textures/entity/staff_core_glow.png");

    static CoreGlow from(float[] v, int color, ResourceLocation texture) {
        float xMin = v[0], xMax = v[0], yMin = v[1], yMax = v[1], zMin = v[2], zMax = v[2];
        for (int i = 8; i < v.length; i += 8) {
            xMin = Math.min(xMin, v[i]);
            xMax = Math.max(xMax, v[i]);
            yMin = Math.min(yMin, v[i + 1]);
            yMax = Math.max(yMax, v[i + 1]);
            zMin = Math.min(zMin, v[i + 2]);
            zMax = Math.max(zMax, v[i + 2]);
        }
        int[] faces = new int[v.length / 24];
        for (int t = 0; t < faces.length; t++) {
            // A brighter set of facets rotates with the stone, including nearly round cuts.
            int i = t * 24;
            float nx = (v[i + 5] + v[i + 13] + v[i + 21]) / 3;
            float ny = (v[i + 6] + v[i + 14] + v[i + 22]) / 3;
            float nz = (v[i + 7] + v[i + 15] + v[i + 23]) / 3;
            float facing = Math.max(0, nx * .80F - ny * .22F + nz * .55F);
            faces[t] = intensity(color, .20F + .75F * facing * facing * facing);
        }
        float extent = Math.max(xMax - xMin, Math.max(yMax - yMin, zMax - zMin));
        return new CoreGlow((xMin + xMax) * .5F, (yMin + yMax) * .5F, (zMin + zMax) * .5F,
                extent * 1.12F, color, RenderType.eyes(texture), faces);
    }

    void drawHalo(PoseStack.Pose pose, MultiBufferSource buffers, float charge) {
        Matrix4f model = pose.pose();
        Vector3f center = model.transformPosition(x, y, z, new Vector3f());
        Vector3f scale = model.getScale(new Vector3f());
        float size = radius * Math.max(scale.x, Math.max(scale.y, scale.z)) * (1 + .16F * charge);
        // Vertices are emitted after the entire held/display transform. Face the actual render view
        // so first-person bob, a mirrored hand or an item-display rotation cannot turn the halo edge-on.
        Matrix4f view = RenderSystem.getModelViewMatrix();
        Vector3f right = view.positiveX(new Vector3f()).mul(size);
        Vector3f up = view.positiveY(new Vector3f()).mul(size);
        VertexConsumer out = buffers.getBuffer(RenderType.eyes(HALO));
        int tint = intensity(color, .85F + .15F * charge);
        corner(out, center, right, up, -1, -1, tint);
        corner(out, center, right, up, 1, -1, tint);
        corner(out, center, right, up, 1, 1, tint);
        corner(out, center, right, up, -1, 1, tint);
    }

    private static void corner(VertexConsumer out, Vector3f c, Vector3f r, Vector3f u, int sx, int sy, int tint) {
        out.addVertex(c.x + sx * r.x + sy * u.x, c.y + sx * r.y + sy * u.y, c.z + sx * r.z + sy * u.z)
                .setColor(tint).setUv((sx + 1) * .5F, (1 - sy) * .5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static int intensity(int color, float strength) {
        int r = Math.min(255, Math.round((color >> 16 & 255) * strength));
        int g = Math.min(255, Math.round((color >> 8 & 255) * strength));
        int b = Math.min(255, Math.round((color & 255) * strength));
        return 0xff000000 | r << 16 | g << 8 | b;
    }
}
