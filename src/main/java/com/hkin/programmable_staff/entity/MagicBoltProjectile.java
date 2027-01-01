package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.spell.RuneCatalog;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

public final class MagicBoltProjectile extends AbstractSpellProjectile {
    private static final EntityDataAccessor<Boolean> SUMMON_VARIANT =
            SynchedEntityData.defineId(MagicBoltProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPARK_VARIANT =
            SynchedEntityData.defineId(MagicBoltProjectile.class, EntityDataSerializers.BOOLEAN);

    @Override
    protected Item getDefaultItem() {
        return RuneCatalog.projectileIcon("magic_bolt");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPARK_VARIANT, false);
        builder.define(SUMMON_VARIANT, false);
    }

    public boolean isSummonVariant() { return entityData.get(SUMMON_VARIANT); }

    public void setSummonVariant(boolean summon) { entityData.set(SUMMON_VARIANT, summon); }

    public boolean isSparkVariant() { return entityData.get(SPARK_VARIANT); }

    public void setSparkVariant(boolean spark) { entityData.set(SPARK_VARIANT, spark); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SummonVariant", isSummonVariant());
        tag.putBoolean("SparkVariant", isSparkVariant());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSummonVariant(tag.getBoolean("SummonVariant"));
        setSparkVariant(tag.getBoolean("SparkVariant")
                || getTags().contains(com.hkin.programmable_staff.spell.StaffCasting.TAG_SPARK_BOLT));
    }

    public MagicBoltProjectile(EntityType<? extends MagicBoltProjectile> type, Level level) {
        super(type, level);
    }

    public MagicBoltProjectile(LivingEntity owner, Level level) {
        super(ModEntities.MAGIC_BOLT.get(), owner, level);
        setNoGravity(true);
    }
}
