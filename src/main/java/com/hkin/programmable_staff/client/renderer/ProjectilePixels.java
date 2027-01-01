package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Full-bright cutouts with a hard pixel edge, in the caller's local plane. */
final class ProjectilePixels {
    private ProjectilePixels() {}

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "textures/entity/" + name + ".png");
    }

    static void sprite(VertexConsumer out, PoseStack.Pose pose, float radius, float z, int tint) {
        corner(out, pose, -radius, -radius, z, tint, 0, 1);
        corner(out, pose, radius, -radius, z, tint, 1, 1);
        corner(out, pose, radius, radius, z, tint, 1, 0);
        corner(out, pose, -radius, radius, z, tint, 0, 0);
    }

    static void corner(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                               int color, float u, float v) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
