package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.HeavenGatePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class HeavenGate {
    public static final int DURATION = 315;
    public static final double HEIGHT = 48, RADIUS = 61.1;
    private static final Map<ServerLevel, Map<UUID, HeavenGate>> ACTIVE = new HashMap<>();
    private final HeavenGatePayload gate;
    private final float bonus;
    private final int mainPower, outerPower;
    private final boolean skyOnly, hostileOnly, ownerSafe;
    private final SpellDamage damage;
    private final boolean harmless;
    private final Set<UUID> outerHits = new HashSet<>(), mainHits = new HashSet<>();

    private HeavenGate(ServerLevel level, Vec3 base, float bonus, SpellDamage damage, boolean harmless, net.minecraft.nbt.CompoundTag edits) {
        gate = new HeavenGatePayload(level.dimension().location(), base, level.getGameTime(),
                TrueNames.get(edits,"gateBeams",12), TrueNames.get(edits,"gateRadius",611)/611.);
        mainPower = TrueNames.get(edits,"power",40);
        outerPower = TrueNames.get(edits,"outerPower",10);
        ownerSafe = TrueNames.get(edits, "ownerSafe", 0) != 0;
        skyOnly = TrueNames.get(edits,"skyOnly",1)!=0;
        hostileOnly = TrueNames.get(edits,"hostileOnly",1)!=0;
        this.bonus = bonus;
        this.damage = damage;
        this.harmless = harmless;
    }

    public static double radius(double seconds) {
        double x = Math.clamp((seconds - 13) / .55, 0, 1);
        return .25 + (RADIUS - .25) * x * x * (3 - 2 * x);
    }

    public static double angle(int index, double seconds) {
        return index * Math.PI / 6 + seconds * .085;
    }

    public static boolean active(ServerLevel level, UUID owner) {
        return ACTIVE.getOrDefault(level, Map.of()).containsKey(owner);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, float bonus, SpellDamage damage, boolean harmless) {
        return open(level,caster,origin,direction,triggered,bonus,damage,harmless,null);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, float bonus, SpellDamage damage, boolean harmless, net.minecraft.nbt.CompoundTag edits) {
        if (active(level, caster.getUUID())) return false;
        Vec3 base = StaffCasting.skyTarget(level, caster, origin, direction, triggered);
        var spell = new HeavenGate(level, base, bonus, damage, harmless,edits);
        ACTIVE.computeIfAbsent(level, k -> new HashMap<>()).put(caster.getUUID(), spell);
        spell.sync(level);
        StaffProgress.give(caster,"gate");
        return true;
    }

    private void sync(ServerLevel level) {
        for (var player : level.players()) {
            if (player.distanceToSqr(gate.base()) <= 256 * 256 && player.connection.hasChannel(gate)) PacketDistributor.sendToPlayer(player, gate);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var spells = ACTIVE.get(level);
        if (spells == null || spells.isEmpty()) return;
        for (var entry : List.copyOf(spells.entrySet())) {
            var spell = entry.getValue();
            long age = level.getGameTime() - spell.gate.start();
            if (age >= DURATION) {
                spells.remove(entry.getKey());
                continue;
            }
            if (age > 0 && age % 20 == 0) spell.sync(level);
            if (age < 222 || age > 286) continue;
            if (age == 222 || age == 260) {
                Vec3 p = spell.gate.base();
                level.playSound(null, p.x, p.y, p.z, age == 222 ? SoundEvents.BEACON_ACTIVATE : SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.PLAYERS, 4f, age == 222 ? 1.3f : .65f);
            }
            if (!spell.harmless && level.getEntity(entry.getKey()) instanceof LivingEntity owner && owner.isAlive())
                spell.strike(level, owner, age / 20.0);
        }
    }

    private void strike(ServerLevel level, LivingEntity owner, double seconds) {
        Vec3 p = gate.base();
        AABB bounds = new AABB(p.x-RADIUS, p.y-1, p.z-RADIUS, p.x+RADIUS, p.y+HEIGHT, p.z+RADIUS);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> (!ownerSafe || e != owner) && (e instanceof Player || (e instanceof Enemy || !hostileOnly) && !owner.isAlliedTo(e))
                        && SpellDamage.eligible(owner, e))) {
            UUID id = target.getUUID();
            double x = (target.getX()-p.x)/gate.scale(), z = (target.getZ()-p.z)/gate.scale();
            boolean main = seconds > 13 && !mainHits.contains(id) && x*x+z*z <= radius(seconds)*radius(seconds);
            if (!main && (outerHits.contains(id) || !outerContact(x, z, seconds))) continue;
            Vec3 eye = target.getEyePosition();
            Vec3 top = new Vec3(eye.x, p.y+HEIGHT, eye.z);
            if (skyOnly && level.clip(new ClipContext(top, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                    .getType() != HitResult.Type.MISS) continue;
            if (damage.hurt(target, level.damageSources().indirectMagic(owner, owner), (main ? mainPower : outerPower) + bonus)) {
                (main ? mainHits : outerHits).add(id);
                if (main) outerHits.add(id);
            }
        }
    }

    private boolean outerContact(double x, double z, double seconds) {
        for (int i=0; i<gate.beams(); i++) {
            double t = seconds - 11.1 - i*1.56/gate.beams();
            if (t <= 0 || t >= 1.8) continue;
            double a = i * Math.TAU/gate.beams() + seconds * .085;
            if (Math.hypot(x-39*Math.cos(a), z-39*Math.sin(a)) <= 1.3*Math.sin(Math.PI*t/1.8)+.3) return true;
        }
        return false;
    }
}
