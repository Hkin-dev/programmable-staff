package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.ScarletBloomRenderer;
import com.hkin.programmable_staff.client.renderer.SupernovaRenderer;
import com.hkin.programmable_staff.client.renderer.TimeStopRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import com.hkin.programmable_staff.client.renderer.SolarSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip just this frame's cloud pass. Player graphics settings stay untouched. */
@Mixin(LevelRenderer.class)
abstract class ScarletCloudMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$clearScarletSky(CallbackInfo ci) {
        if (SolarSky.hideClouds() || ScarletBloomRenderer.hideClouds() || SupernovaRenderer.hideClouds() || TimeStopRenderer.hideClouds()) ci.cancel();
    }
}
