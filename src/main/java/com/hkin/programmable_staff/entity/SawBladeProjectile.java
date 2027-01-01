package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.spell.RuneCatalog;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class SawBladeProjectile extends AbstractSpellProjectile {
    @Override
    protected Item getDefaultItem() {
        return RuneCatalog.projectileIcon("saw_blade");
    }

    public SawBladeProjectile(EntityType<? extends SawBladeProjectile> type, Level level) {
        super(type, level);
    }

    public SawBladeProjectile(LivingEntity owner, Level level) {
        super(ModEntities.SAW_BLADE.get(), owner, level);
    }
}
