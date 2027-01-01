package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.StaffCasting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.entity.projectile.AbstractArrow;

@Mixin(AbstractArrow.class)
abstract class SpellArrowMixin {
    // Vanilla arrows reject the collision itself before the damage check.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;canHarmPlayer(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean programmable_staff$returningArrow(Player shooter, Player victim, Operation<Boolean> vanilla) {
        if (shooter == victim && StaffCasting.casterUuid((AbstractArrow)(Object)this)
                .filter(shooter.getUUID()::equals).isPresent()) return true;
        return vanilla.call(shooter, victim);
    }
}
