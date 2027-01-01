package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.entity.SpellCandidates;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

@Mixin(ProjectileUtil.class)
abstract class SpellHitMixin {
    private static final String ENTITY_HIT = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;";

    // AABB.clip finds an entry face only. Reuse the already filtered candidate
    // and block-clipped segment when a spell starts inside the hit margin.
    // Entity locals are projectile, best hit so far, then current candidate.
    @WrapOperation(method = ENTITY_HIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/AABB;clip(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Ljava/util/Optional;"))
    private static Optional<Vec3> programmable_staff$spellContact(AABB box, Vec3 from, Vec3 to,
            Operation<Optional<Vec3>> vanilla, Level level, Entity shot, @Local(ordinal = 2) Entity candidate) {
        if (!level.isClientSide() && shot instanceof AbstractSpellProjectile spell && spell.usesDirectContact()
                && candidate instanceof LivingEntity && box.contains(from)) {
            AABB body = candidate.getBoundingBox();
            return body.contains(from) ? Optional.of(from) : body.clip(from, to);
        }
        return vanilla.call(box, from, to);
    }

    @WrapOperation(method = ENTITY_HIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private static List<Entity> programmable_staff$search(Level level, Entity shot, AABB box,
            Predicate<? super Entity> predicate, Operation<List<Entity>> vanilla) {
        if (predicate instanceof SpellCandidates) {
            return SpellCandidates.find(level, shot, box, predicate);
        }
        return vanilla.call(level, shot, box, predicate);
    }
}
