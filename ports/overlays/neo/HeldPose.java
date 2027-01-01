package com.hkin.programmable_staff.client.renderer;

import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.world.entity.LivingEntity;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import com.hkin.programmable_staff.item.StaffItem;

/** A render state can be reused between frames, and multiple players can carry the same model. */
public final class HeldPose {
    private static final WeakHashMap<LivingEntityRenderState, WeakReference<LivingEntity>> owners=new WeakHashMap<>();
    public static void update(LivingEntityRenderState state,LivingEntity entity){
        if(entity.getMainHandItem().getItem() instanceof StaffItem || entity.getOffhandItem().getItem() instanceof StaffItem)
            owners.put(state,new WeakReference<>(entity));
        else owners.remove(state);
    }
    public static LivingEntity owner(LivingEntityRenderState state){
        var ref=owners.get(state);
        return ref==null?null:ref.get();
    }
}
