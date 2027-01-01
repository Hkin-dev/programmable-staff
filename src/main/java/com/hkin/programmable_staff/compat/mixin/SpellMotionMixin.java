package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.SpellCandidates;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Predicate;

@Mixin(ThrowableProjectile.class)
abstract class SpellMotionMixin {
    @ModifyArg(method = "tick", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitResultOnMoveVector(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Lnet/minecraft/world/phys/HitResult;"))
    private Predicate<Entity> programmable_staff$motion(Predicate<Entity> predicate) {
        return (Object) this instanceof ElementalProjectile && SpellCandidates.enabled()
                ? new SpellCandidates(predicate) : predicate;
    }
}
