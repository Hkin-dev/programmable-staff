package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.TimeStopRenderer;
import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Particle.class)
abstract class TimeParticleMixin implements TimeStopRenderer.HeldParticle {
    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x, y, z, xo, yo, zo;
    @Shadow protected float roll, oRoll;

    @Override
    public boolean programmable_staff$holdParticle() {
        if (TimeStop.delay(level, x, y, z) <= 0) return false;
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        return true;
    }
}
