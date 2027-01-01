package com.hkin.programmable_staff.client.renderer;

import net.minecraft.client.model.geom.EntityModelSet;

/** Retained for callers of the old renderer. All staff variants use the shared mesh pipeline. */
@Deprecated
public class ModularStaffItemRenderer extends BlenderStaffItemRenderer {
    public ModularStaffItemRenderer(EntityModelSet entityModelSet) {
        super(entityModelSet);
    }
}
