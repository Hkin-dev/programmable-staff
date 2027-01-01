package com.hkin.programmable_staff.entity;

import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.function.Predicate;

/** Marks only the vanilla motion predicate of an elemental spell. Arbitrary queries are never narrowed. */
public record SpellCandidates(Predicate<Entity> original) implements Predicate<Entity> {
    // The standard typed Level query includes multipart targets as well as normal sections.
    // Without the section fast path it simply runs the original predicate on every entity.
    public static final EntityTypeTest<Entity, Entity> QUERY = EntityTypeTest.forClass(Entity.class);

    @Override
    public boolean test(Entity entity) {
        return original.test(entity);
    }

    public static boolean enabled() {
        // A data pack can make these projectiles deflectable. In that case use vanilla queries.
        return !ModEntities.ICICLE.get().is(EntityTypeTags.REDIRECTABLE_PROJECTILE)
                && !ModEntities.ICE_SHARD.get().is(EntityTypeTags.REDIRECTABLE_PROJECTILE)
                && !ModEntities.MINI_MAGIC_BOLT.get().is(EntityTypeTags.REDIRECTABLE_PROJECTILE)
                && !ModEntities.BLACK_HOLE.get().is(EntityTypeTags.REDIRECTABLE_PROJECTILE);
    }

    public static List<Entity> find(Level level, Entity shot, AABB box, Predicate<? super Entity> predicate) {
        return level.getEntities(QUERY, box, target -> target != shot && predicate.test(target));
    }
}
