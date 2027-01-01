package com.hkin.programmable_staff.entity;

import com.hkin.programmable_staff.spell.RuneCatalog;
import com.hkin.programmable_staff.spell.TrueNames;
import static com.hkin.programmable_staff.spell.TrueNames.param;
import com.hkin.programmable_staff.spell.BlackHole;
import com.hkin.programmable_staff.spell.SpellSounds;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** The registered entity type carries the silhouette and intrinsic behavior across saves and the network. */
public final class ElementalProjectile extends AbstractSpellProjectile {
    private UUID shatteredOn;
    private BlackHole.Flight flight;

    @Override
    public boolean usesDirectContact() { return !isBlackHole(); }

    public boolean firstWellContact(Entity target) {
        return flight == null || flight.hit(target);
    }

    @Override
    public void tick() {
        if (!isBlackHole() || !(level() instanceof ServerLevel server)) {
            super.tick();
            return;
        }
        if (flight == null) flight = new BlackHole.Flight();
        Vec3 from = position();
        super.tick();
        if (!isRemoved()) flight.advance(server, this, from);
    }

    public ElementalProjectile(EntityType<? extends ElementalProjectile> type, Level level) {
        super(type, level);
    }

    public boolean isShard() { return getType() == ModEntities.ICE_SHARD.get(); }
    public boolean isIce() { return getType() == ModEntities.ICICLE.get() || isShard(); }
    public boolean isBlackHole() { return getType() == ModEntities.BLACK_HOLE.get(); }

    @Override
    protected double getDefaultGravity() {
        // A level shot can reach its timer before falling the height of the caster's eyes.
        return getType() == ModEntities.ICICLE.get() ? .006D : super.getDefaultGravity();
    }

    @Override
    protected Item getDefaultItem() {
        if (isIce()) return RuneCatalog.projectileIcon("icicle");
        if (isBlackHole()) return RuneCatalog.projectileIcon("black_hole");
        return RuneCatalog.projectileIcon("mini_magic_bolt");
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // Reject unpickable siblings before owner resolution, UUID and contact lookups.
        return super.canHitEntity(target)
                && (shatteredOn == null || !shatteredOn.equals(target.getUUID()))
                && (flight == null || !flight.touching(target));
    }

    @Override
    protected void onHit(HitResult hit) {
        // Only the lifetime handler may collapse a well or release its expiry payload.
        if (isBlackHole()) return;
        if (level() instanceof ServerLevel server && !isRemoved() && getType() == ModEntities.ICICLE.get()) {
            shatter(server, hit);
        }
        super.onHit(hit);
    }

    private void shatter(ServerLevel server, HitResult hit) {
        Vec3 point = hit.getLocation();
        // Carry the fan forward through a target. At a wall, eject it back into free space.
        Vec3 forward = hit instanceof BlockHitResult block && param(this,"wallFan",1)!=0 ? Vec3.atLowerCornerOf(block.getDirection().getNormal())
                : getDeltaMovement().normalize();
        Vec3 across = forward.cross(Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        SpellSounds.burst(server, point, SoundEvents.GLASS_BREAK, .48F, 1.5F);
        int count = param(this,"shards",3);
        double half = param(this,"fan",-1) < 0 ? Math.atan(.45) : Math.toRadians(param(this,"fan",485)/20.);
        for (int i = 0; i < count; ++i) {
            double angle = count == 1 ? 0 : half * (2. * i / (count-1) - 1);
            Vec3 direction = forward.scale(Math.cos(angle)).add(across.scale(Math.sin(angle))).normalize();
            var shard = new ElementalProjectile(ModEntities.ICE_SHARD.get(), server);
            shard.setOwner(getOwner());
            if (hit instanceof EntityHitResult target && param(this,"repeatHit",0)==0) shard.shatteredOn = target.getEntity().getUUID();
            shard.setPos(point.add(direction.scale(param(this,"offsetShard",8)/100.)));
            shard.shoot(direction.x, direction.y, direction.z, param(this,"shardSpeed",112)/100f, 0);
            TrueNames.attach(shard, TrueNames.snapshot(this));
            // A fragment never carries another trigger, split, or infinite lifetime.
            for (String tag : getTags()) {
                if (tag.startsWith(StaffCasting.TAG_CASTER_UUID_PREFIX)
                        || com.hkin.programmable_staff.spell.SpellEnchantments.isImpactTag(tag)
                        || tag.equals(StaffCasting.TAG_SELF_ISOLATION) || tag.equals(StaffCasting.TAG_SELF_PROTECTION)
                        || tag.equals(StaffCasting.TAG_HARMLESS) || tag.equals(StaffCasting.TAG_TRUE_STRIKE)) {
                    shard.addTag(tag);
                }
            }
            if (isInvisible()) shard.setInvisible(true);
            if (!getTags().contains(StaffCasting.TAG_HARMLESS)) shard.addTag(StaffCasting.TAG_EXTRA_DAMAGE_PREFIX + param(this,"shardPower",2));
            shard.addTag(StaffCasting.TAG_LIFETIME_PREFIX + param(this,"shardLife",10));
            server.addFreshEntity(shard);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        if (shatteredOn != null) data.putUUID("ShatteredOn", shatteredOn);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        shatteredOn = data.hasUUID("ShatteredOn") ? data.getUUID("ShatteredOn") : null;
    }
}
