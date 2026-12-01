package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * Shared carrier for spell projectiles whose visible body is rendered by the mod.
 * Gameplay remains tag-driven so all existing rune modifiers keep working.
 */
public abstract class AbstractSpellProjectile extends ThrowableItemProjectile {
    protected AbstractSpellProjectile(EntityType<? extends AbstractSpellProjectile> type, Level level) {
        super(type, level);
    }

    protected AbstractSpellProjectile(EntityType<? extends AbstractSpellProjectile> type,
                                      LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide() && !getTags().contains(StaffCasting.TAG_PIERCING)) {
            discard();
        }
    }
}
