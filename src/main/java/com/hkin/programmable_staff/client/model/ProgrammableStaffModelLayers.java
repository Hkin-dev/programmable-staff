package com.hkin.programmable_staff.client.model;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.ResourceLocation;

public final class ProgrammableStaffModelLayers {
    public static final ModelLayerLocation KING_ORANGE_STAFF = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "king_orange_staff"), "main");
    public static final ModelLayerLocation APPRENTICE_STAFF = layer("apprentice_staff");
    public static final ModelLayerLocation GALE_STAFF = layer("gale_staff");
    public static final ModelLayerLocation WEAVER_STAFF = layer("weaver_staff");
    public static final ModelLayerLocation SIEGE_STAFF = layer("siege_staff");
    public static final ModelLayerLocation CONDUIT_STAFF = layer("conduit_staff");
    public static final ModelLayerLocation CHAOS_STAFF = layer("chaos_staff");

    private ProgrammableStaffModelLayers() {
    }

    private static ModelLayerLocation layer(String path) {
        return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path), "main");
    }
}
