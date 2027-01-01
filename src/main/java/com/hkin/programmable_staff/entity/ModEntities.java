package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ProgrammableStaff.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<MagicBoltProjectile>> MAGIC_BOLT =
            ENTITY_TYPES.register("magic_bolt_projectile",
                    () -> EntityType.Builder.<MagicBoltProjectile>of(MagicBoltProjectile::new, MobCategory.MISC)
                            .sized(0.34F, 0.34F)
                            .clientTrackingRange(12)
                            .updateInterval(1)
                            .build("magic_bolt_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<SawBladeProjectile>> SAW_BLADE =
            ENTITY_TYPES.register("saw_blade_projectile",
                    () -> EntityType.Builder.<SawBladeProjectile>of(SawBladeProjectile::new, MobCategory.MISC)
                            .sized(0.58F, 0.16F)
                            .clientTrackingRange(12)
                            .updateInterval(1)
                            .build("saw_blade_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<ElementalProjectile>> MINI_MAGIC_BOLT =
            elemental("mini_magic_bolt_projectile", 0.16F);
    public static final DeferredHolder<EntityType<?>, EntityType<ElementalProjectile>> ICICLE =
            elemental("icicle_projectile", 0.24F);
    public static final DeferredHolder<EntityType<?>, EntityType<ElementalProjectile>> ICE_SHARD =
            elemental("ice_shard_projectile", 0.10F);
    public static final DeferredHolder<EntityType<?>, EntityType<ElementalProjectile>> BLACK_HOLE =
            elemental("black_hole_projectile", 0.48F);

    private static DeferredHolder<EntityType<?>, EntityType<ElementalProjectile>> elemental(String id, float size) {
        return ENTITY_TYPES.register(id, () -> EntityType.Builder.<ElementalProjectile>of(
                ElementalProjectile::new, MobCategory.MISC).sized(size, size)
                .clientTrackingRange(12).updateInterval(1).build(id));
    }

    private ModEntities() {
    }
}
