package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.SpellCandidates;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Predicate;

@Mixin(Projectile.class)
abstract class SpellOwnerMixin {
    // Vanilla tests the whole next sweep for launch overlap. A child born away from
    // the shooter or an immediate ricochet may cross the shooter on its first step.
    @WrapOperation(method = "canHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;isPassengerOfSameVehicle(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean programmable_staff$reentry(Entity owner, Entity target, Operation<Boolean> vanilla) {
        if (target == owner) {
            Projectile shot = (Projectile)(Object)this;
            if (!owner.getBoundingBox().inflate(.3F).contains(shot.position())
                    && StaffCasting.casterUuid(shot).filter(owner.getUUID()::equals).isPresent()) return false;
        }
        return vanilla.call(owner, target);
    }

    @WrapOperation(method = "checkLeftOwner", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<Entity> programmable_staff$search(Level level, Entity shot, AABB box,
            Predicate<? super Entity> predicate, Operation<List<Entity>> vanilla) {
        if (shot instanceof ElementalProjectile && SpellCandidates.enabled()) {
            return SpellCandidates.find(level, shot, box, predicate);
        }
        return vanilla.call(level, shot, box, predicate);
    }
}
