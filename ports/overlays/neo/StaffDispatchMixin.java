package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.StaffRenderScale;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class StaffDispatchMixin {
    @Inject(method="submit",at=@At("HEAD"),cancellable=true)
    private void programmable_staff$hidden(EntityRenderState state, net.minecraft.client.renderer.state.CameraRenderState camera,
        double x,double y,double z,PoseStack stack,net.minecraft.client.renderer.SubmitNodeCollector nodes,CallbackInfo ci){
        if(StaffRenderScale.get(state)==0)ci.cancel();
    }

    @Inject(method="submit",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V",ordinal=0,shift=At.Shift.AFTER))
    private void programmable_staff$scale(EntityRenderState state, net.minecraft.client.renderer.state.CameraRenderState camera,
        double x,double y,double z,PoseStack stack,net.minecraft.client.renderer.SubmitNodeCollector nodes,CallbackInfo ci){
        float scale=StaffRenderScale.get(state);
        if(scale<1){stack.pushPose();stack.scale(scale,scale,scale);}
    }

    @Inject(method="submit",at=@At(value="FIELD",target="Lnet/minecraft/client/renderer/entity/state/EntityRenderState;shadowPieces:Ljava/util/List;",ordinal=0))
    private void programmable_staff$restore(EntityRenderState state, net.minecraft.client.renderer.state.CameraRenderState camera,
        double x,double y,double z,PoseStack stack,net.minecraft.client.renderer.SubmitNodeCollector nodes,CallbackInfo ci){
        if(StaffRenderScale.get(state)<1)stack.popPose();
    }
}
