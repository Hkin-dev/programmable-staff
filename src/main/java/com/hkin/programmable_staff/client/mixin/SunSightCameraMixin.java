package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.spell.ModEffects;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class SunSightCameraMixin {
    // Fog colour, range, sky and FOV all consult this camera-only fluid test.
    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void programmable_staff$seeThroughLava(CallbackInfoReturnable<FogType> cir) {
        if (cir.getReturnValue() == FogType.LAVA && ((Camera)(Object)this).getEntity() instanceof LivingEntity viewer
                && viewer.hasEffect(ModEffects.SUN_SIGHT)) {
            cir.setReturnValue(FogType.NONE);
        }
    }
}
