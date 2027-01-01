package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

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

    private Set<UUID> crossing;

    // Keep one impact per continuous crossing, even with overlapping mobs. Once
    // clear of the vanilla hit margin the same target can be acquired again.
    public void pierce(Entity target) {
        if (crossing == null) crossing = new HashSet<>();
        crossing.add(target.getUUID());
    }

    public boolean crossingTarget() {
        if (crossing == null || !(level() instanceof ServerLevel server)) return false;
        crossing.removeIf(id -> {
            Entity target = server.getEntity(id);
            return target == null || !target.isAlive() || !target.getBoundingBox().inflate(.3F).contains(position());
        });
        if (crossing.isEmpty()) crossing = null;
        return crossing != null;
    }

    public boolean usesDirectContact() { return true; }

    @Override
    public void tick() {
        if (crossing != null) crossingTarget();
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && (crossing == null || !crossing.contains(target.getUUID()));
    }

    @Override
    protected void onHit(HitResult result) {
        // Piercing living targets, phasing, attachment and ricochet already cancel
        // their impact event. All remaining impacts end the carrier, including walls.
        if (!level().isClientSide() && !isRemoved() && getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE)) {
            StaffCasting.releaseStoredSpell(this, false, result.getLocation());
        }
        super.onHit(result);
        if (!level().isClientSide() && !isRemoved()) discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        data.putInt("SpellAge", tickCount);
        if (crossing != null) {
            ListTag contacts = new ListTag();
            for (UUID id : crossing) contacts.add(NbtUtils.createUUID(id));
            data.put("SpellContacts", contacts);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        // Read 0.30.2 ice and well saves as well as the shared format.
        String age = data.contains("SpellAge") ? "SpellAge" : data.contains("IceAge") ? "IceAge" : "WellAge";
        tickCount = Math.max(0, data.getInt(age));
        String contacts = data.contains("SpellContacts") ? "SpellContacts" : "IceContacts";
        crossing = null;
        if (data.contains(contacts)) {
            crossing = new HashSet<>();
            for (Tag id : data.getList(contacts, Tag.TAG_INT_ARRAY)) crossing.add(NbtUtils.loadUUID(id));
        }
    }
}
