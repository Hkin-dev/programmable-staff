package com.hkin.programmable_staff.client.model;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Shared vertical polygonal shaft geometry for baked staff models. */
final class FacetedShaftGeometry {
    static final int SEGMENTS = 16;

    private FacetedShaftGeometry() {
    }

    static void add(PartDefinition parent, String prefix, int u, int v,
                    float centerX, float centerY, float centerZ,
                    float radius, float height) {
        float step = (float) (Math.PI * 2.0D / SEGMENTS);
        float panelWidth = 2.0F * radius * (float) Math.tan(Math.PI / SEGMENTS) * 0.99F;
        float panelDepth = Math.max(0.06F,
                radius * (1.0F - (float) Math.cos(Math.PI / SEGMENTS)) * 2.0F + 0.04F);
        float panelRadius = radius - panelDepth / 2.0F;

        for (int index = 0; index < SEGMENTS; index++) {
            float angle = step * index;
            float x = centerX + (float) Math.cos(angle) * panelRadius;
            float z = centerZ + (float) Math.sin(angle) * panelRadius;
            parent.addOrReplaceChild(prefix + "_face_" + index,
                    CubeListBuilder.create().texOffs(u, v)
                            .addBox(-panelWidth / 2.0F, -height / 2.0F, -panelDepth / 2.0F,
                                    panelWidth, height, panelDepth, new CubeDeformation(0.0F)),
                    PartPose.offsetAndRotation(x, centerY, z,
                            0.0F, angle + (float) Math.PI / 2.0F, 0.0F));
        }
    }

    /**
     * Adds the same sixteen-sided silhouette with a solid centre. The centre
     * cuboid closes the top and bottom faces, which prevents the shaft from
     * being visible through a pedestal when viewed from above.
     */
    static void addCapped(PartDefinition parent, String prefix, int u, int v,
                          float centerX, float centerY, float centerZ,
                          float radius, float height) {
        add(parent, prefix, u, v, centerX, centerY, centerZ, radius, height);
        float centreSize = radius * 1.41421356F;
        parent.addOrReplaceChild(prefix + "_centre",
                CubeListBuilder.create().texOffs(u, v)
                        .addBox(-centreSize / 2.0F, -height / 2.0F, -centreSize / 2.0F,
                                centreSize, height, centreSize, new CubeDeformation(0.0F)),
                PartPose.offset(centerX, centerY, centerZ));
    }
}
