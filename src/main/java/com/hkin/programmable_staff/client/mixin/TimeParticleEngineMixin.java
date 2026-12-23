package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.TimeStopRenderer;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class TimeParticleEngineMixin {
    // Suppress new emitters' particles before counting them. A lit campfire must not queue
    // thirty seconds of new smoke in the same spot. Old particles resume at their paused age.
    @Inject(method = {"add(Lnet/minecraft/client/particle/Particle;)V", "tickParticle"},
            at = @At("HEAD"), cancellable = true)
    private void programmable_staff$pauseParticle(Particle particle, CallbackInfo ci) {
        if (particle instanceof TimeStopRenderer.HeldParticle held && held.programmable_staff$holdParticle())
            ci.cancel();
    }
}
