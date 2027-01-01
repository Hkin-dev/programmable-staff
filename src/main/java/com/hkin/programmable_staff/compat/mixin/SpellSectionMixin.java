package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.SpellCandidates;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.ClassInstanceMultiMap;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(EntitySection.class)
abstract class SpellSectionMixin<T extends EntityAccess> {
    @Shadow @Final private ClassInstanceMultiMap<T> storage;
    @Unique private List<T> programmable_staff$candidates;

    // Cache membership only. Movement inside a section, death, spectator state and all
    // hit rules are evaluated on the live objects, in the original iteration order.
    @Inject(method = "add", at = @At("HEAD"))
    private void programmable_staff$added(T entity, CallbackInfo ci) {
        if (!(entity instanceof ElementalProjectile)) programmable_staff$candidates = null;
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void programmable_staff$removed(T entity, CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof ElementalProjectile) || storage.size() <= 48) programmable_staff$candidates = null;
    }

    @Inject(method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)Lnet/minecraft/util/AbortableIterationConsumer$Continuation;",
            at = @At("HEAD"), cancellable = true)
    private <U extends T> void programmable_staff$query(EntityTypeTest<T, U> test, AABB bounds,
            AbortableIterationConsumer<? super U> consumer, CallbackInfoReturnable<AbortableIterationConsumer.Continuation> cir) {
        if (test != SpellCandidates.QUERY || storage.size() < 48) return;
        if (programmable_staff$candidates == null) {
            var list = new ArrayList<T>();
            for (T entity : storage) if (!(entity instanceof ElementalProjectile)) list.add(entity);
            programmable_staff$candidates = list;
        }
        for (T entity : programmable_staff$candidates) {
            if (!entity.getBoundingBox().intersects(bounds)) continue;
            U candidate = test.tryCast(entity);
            if (candidate != null && consumer.accept(candidate).shouldAbort()) {
                cir.setReturnValue(AbortableIterationConsumer.Continuation.ABORT);
                return;
            }
        }
        cir.setReturnValue(AbortableIterationConsumer.Continuation.CONTINUE);
    }
}
