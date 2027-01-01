package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.WorldView;
import net.minecraft.client.*;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.joml.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class WorldViewMixin {
    @Inject(method="renderLevel",at=@At("HEAD"))
    private void programmable_staff$capture(GraphicsResourceAllocator pool,DeltaTracker timer,boolean outline,Camera eye,
        Matrix4f view,Matrix4f projection,Matrix4f culling,GpuBufferSlice fog,Vector4f color,boolean sky,CallbackInfo ci){
        WorldView.capture(eye,timer,view,projection);
    }
}
