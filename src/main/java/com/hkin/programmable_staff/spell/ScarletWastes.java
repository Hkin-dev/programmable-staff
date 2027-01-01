package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.ScarletBloomPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Only the source of the petal rain is local. Infected entities carry their own effect. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class ScarletWastes extends SavedData {
    public static final int CHARGE = 6 * 20;
    public static final int BLOOM = CHARGE + 5 * 20;
    public static final int DURATION = BLOOM + 3 * 60 * 60 * 20;
    public static final int FADE = 6 * 20;
    public static final double HEIGHT = 132;
    public static final double RADIUS = 192;
    public static final double RANGE = 448;
    private static final String FILE = ProgrammableStaff.MODID + "_scarlet_wastes";
    private static final Factory<ScarletWastes> FACTORY = new Factory<>(ScarletWastes::new, ScarletWastes::load);
    private final Map<UUID, Bloom> flowers = new HashMap<>();

    private record Bloom(Vec3 base, long start, float yaw, boolean harmless, int radius, int duration, boolean exempt) {
        void sync(ServerLevel level) {
            var packet = new ScarletBloomPayload(level.dimension().location(), base, start, yaw,radius,duration);
            for (var player : level.players()) {
                if (distance(player.position(),base) <= RANGE && player.connection.hasChannel(packet)) {
                    PacketDistributor.sendToPlayer(player, packet);
                }
            }
        }

        void shower(ServerLevel level, UUID owner) {
            var bounds = new AABB(base.x-RADIUS, base.y-48, base.z-RADIUS,
                    base.x+RADIUS, base.y+HEIGHT, base.z+RADIUS);
            for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds, FlowerRot::susceptible)) {
                if ((!exempt || !owner.equals(target.getUUID())) && Math.hypot(target.getX()-base.x,target.getZ()-base.z) <= radius) FlowerRot.infect(level, target, owner, exempt);
            }
        }
    }

    public static double distance(Vec3 observer, Vec3 base) {
        return observer.distanceTo(base.add(0,Math.clamp(observer.y-base.y,0,HEIGHT),0));
    }

    static boolean inDisk(double dx, double dz) {
        return dx*dx + dz*dz <= RADIUS*RADIUS;
    }

    private static ScarletWastes load(CompoundTag root, HolderLookup.Provider lookup) {
        var data = new ScarletWastes();
        for (var entry : root.getList("blooms", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag)entry;
            if (tag.hasUUID("owner")) {
                var base = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
                data.flowers.put(tag.getUUID("owner"), new Bloom(base, tag.getLong("start"),
                        tag.getFloat("yaw"), tag.getBoolean("harmless"), TrueNames.get(tag,"radius",(int)RADIUS),
                        TrueNames.get(tag,"duration",DURATION),tag.getBoolean("exempt")));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        flowers.forEach((owner, bloom) -> {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("owner", owner);
            tag.putDouble("x", bloom.base.x);
            tag.putDouble("y", bloom.base.y);
            tag.putDouble("z", bloom.base.z);
            tag.putLong("start", bloom.start);
            tag.putFloat("yaw", bloom.yaw);
            tag.putBoolean("harmless", bloom.harmless);
            tag.putInt("radius",bloom.radius);
            tag.putInt("duration",bloom.duration);
            tag.putBoolean("exempt",bloom.exempt);
            list.add(tag);
        });
        root.put("blooms", list);
        return root;
    }

    public static boolean active(ServerLevel level, UUID owner) {
        var data = level.getDataStorage().get(FACTORY, FILE);
        if (data == null) return false;
        Bloom bloom = data.flowers.get(owner);
        return bloom != null && level.getGameTime() - bloom.start < bloom.duration;
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, boolean harmless) {
        return open(level,caster,origin,direction,triggered,harmless,null);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, boolean harmless, net.minecraft.nbt.CompoundTag edits) {
        if (active(level, caster.getUUID())) return false;
        var data = level.getDataStorage().computeIfAbsent(FACTORY, FILE);
        Vec3 base = StaffCasting.skyTarget(level, caster, origin, direction, triggered);
        Vec3 away = base.subtract(caster.position());
        float yaw = (float)Math.atan2(away.x, away.z);
        Bloom bloom = new Bloom(base, level.getGameTime(), yaw, harmless,TrueNames.get(edits,"bloomRadius",192),
                BLOOM + 20*TrueNames.get(edits,"bloomTime",10800),TrueNames.get(edits,"ownerSafe",0)!=0);
        data.flowers.put(caster.getUUID(), bloom);
        data.setDirty();
        bloom.sync(level);
        StaffProgress.give(caster,"flowers");
        return true;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var data = level.getDataStorage().get(FACTORY, FILE);
        if (data == null || data.flowers.isEmpty()) return;
        for (var it = data.flowers.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Bloom bloom = entry.getValue();
            long age = level.getGameTime() - bloom.start;
            if (age >= bloom.duration) {
                it.remove();
                data.setDirty();
                continue;
            }
            if (age == 1 || age == CHARGE-22 || age == CHARGE || age == BLOOM || age == bloom.duration - FADE) {
                Vec3 p = bloom.base;
                var sound = age == 1 ? SoundEvents.BEACON_ACTIVATE
                        : age == CHARGE-22 ? SoundEvents.RESPAWN_ANCHOR_CHARGE
                        : age == CHARGE ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.AMETHYST_BLOCK_CHIME;
                level.playSound(null, p.x, p.y+32, p.z, sound, SoundSource.PLAYERS, 12f,
                        age == 1 ? .55f : age == CHARGE-22 ? 1.2f : age == CHARGE ? .78f : age == BLOOM ? .85f : .5f);
            }
            if (age > 0 && age % 40 == 0) bloom.sync(level);
            if (!bloom.harmless && age >= BLOOM && age % 10 == 0) {
                bloom.shower(level, entry.getKey());
            }
        }
    }
}
