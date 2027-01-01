package com.hkin.programmable_staff.client.renderer;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import java.util.WeakHashMap;

/** No entity references survive extraction. Render states may be reused between draws. */
public final class StaffRenderScale {
    private static final WeakHashMap<EntityRenderState,Float> scales=new WeakHashMap<>();
    public static void set(EntityRenderState state,float scale){
        if(scale>=1)scales.remove(state);else scales.put(state,scale);
    }
    public static float get(EntityRenderState state){return scales.getOrDefault(state,1f);}
}
