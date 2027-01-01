package com.hkin.programmable_staff.client.mixin;
import com.hkin.programmable_staff.client.renderer.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandLayer.class)
abstract class StaffHeldLayerMixin {
    @WrapMethod(method="submitArmWithItem")
    private void programmable_staff$arm(ArmedEntityRenderState state, ItemStackRenderState item,
        HumanoidArm side,PoseStack poses,net.minecraft.client.renderer.SubmitNodeCollector buffers,int light,Operation<Void> next){
        var owner=HeldPose.owner(state);
        Runnable render=()->next.call(state,item,side,poses,buffers,light);
        if(owner==null)render.run();else StaffHeldContext.renderVanillaArm(owner,render);
    }
}
