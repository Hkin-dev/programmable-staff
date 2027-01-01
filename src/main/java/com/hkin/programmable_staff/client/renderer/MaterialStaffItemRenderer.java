package com.hkin.programmable_staff.client.renderer;

import net.minecraft.client.model.geom.EntityModelSet;

/** Retained for callers of the old renderer. All staff variants use the shared mesh pipeline. */
@Deprecated
public final class MaterialStaffItemRenderer extends BlenderStaffItemRenderer {
    public MaterialStaffItemRenderer(EntityModelSet entityModelSet) {
        super(entityModelSet);
    }
}
