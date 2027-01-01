package com.hkin.programmable_staff.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import com.hkin.programmable_staff.client.renderer.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class StaffHumanoidPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",at=@At("TAIL"))
    private void programmable_staff$pose(HumanoidRenderState state,CallbackInfo ci){
        var owner=HeldPose.owner(state);
        if(owner!=null)StaffHandVisuals.poseArms((HumanoidModel<?>)(Object)this,owner,
            Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
