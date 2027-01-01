package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.spell.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class CalmCameraMixin {
    // Both the world and the held item use bobHurt. Preserve the death roll.
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$steadyCamera(CallbackInfo ci) {
        if (Minecraft.getInstance().getCameraEntity() instanceof LivingEntity viewer
                && viewer.hurtTime > 0 && !viewer.isDeadOrDying() && viewer.hasEffect(ModEffects.CALM)) {
            ci.cancel();
        }
    }
}
