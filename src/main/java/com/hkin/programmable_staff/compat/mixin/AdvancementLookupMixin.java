package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.compat.PreviousRelease;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(ServerAdvancementManager.class)
abstract class AdvancementLookupMixin {
    @Shadow private Map<ResourceLocation, AdvancementHolder> advancements;

    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void programmable_staff$readPreviousProgress(ResourceLocation id, CallbackInfoReturnable<AdvancementHolder> cir) {
        if (cir.getReturnValue() == null) {
            ResourceLocation current = PreviousRelease.currentId(id);
            if (!id.equals(current)) cir.setReturnValue(advancements.get(current));
        }
    }
}
