package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.StaffCasting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;

@Mixin(ServerPlayer.class)
abstract class SpellSelfHitMixin {
    // Preserve the original source, enchantments, armour, immunity frames and death attribution.
    // Only the caster of this particular staff shot can be its own PvP exception.
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;canHarmPlayer(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean programmable_staff$selfHit(ServerPlayer victim, Player attacker, Operation<Boolean> vanilla,
                                               @Local(argsOnly = true) DamageSource source) {
        var shot = source.getDirectEntity();
        if (victim == attacker && (shot instanceof Projectile || shot instanceof PrimedTnt)
                && StaffCasting.casterUuid(shot).filter(victim.getUUID()::equals).isPresent()) return true;
        return vanilla.call(victim, attacker);
    }
}
