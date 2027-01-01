package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.TimeStopPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** A local suspension of simulation. No gravity, AI, motion or world tick-rate flags are rewritten. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class TimeStop {
    public static final int RADIUS = 128, CHARGE = 60, HOLD = 600, RELEASE = CHARGE + HOLD,
            DURATION = RELEASE + 36, VISIBLE = 448;
    public static final double FACE_HEIGHT = 36.0;
    // Integrated server and local client have different Level instances and game threads.
    private static final Map<Level, TimeStop> LEVELS = new ConcurrentHashMap<>();
    private final Map<UUID, TimeStopPayload> fields = new LinkedHashMap<>();
    private final Map<LivingEntity, List<Hit>> pending = new IdentityHashMap<>();
    private record Hit(DamageSource source, float amount) {}

    private TimeStop() {}

    public static Collection<TimeStopPayload> fields(Level level) {
        TimeStop state = LEVELS.get(level);
        return state == null ? List.of() : Collections.unmodifiableCollection(state.fields.values());
    }

    public static boolean active(ServerLevel level, UUID id) {
        TimeStop state = LEVELS.get(level);
        return state != null && state.fields.containsKey(id);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, boolean harmless) {
        return open(level,caster,origin,direction,triggered,harmless,null);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, boolean harmless, net.minecraft.nbt.CompoundTag edits) {
        if (active(level, caster.getUUID())) return false;
        Vec3 center = StaffCasting.skyTarget(level, caster, origin, direction, triggered);
        Vec3 offset = center.add(0, FACE_HEIGHT, 0).subtract(caster.getEyePosition());
        float tilt = (float) Math.atan2(offset.y, Math.max(.01, offset.horizontalDistance()));
        TimeStopPayload field = new TimeStopPayload(level.dimension().location(), caster.getUUID(), center,
                level.getGameTime(), (float) Math.atan2(direction.x, direction.z), tilt, harmless,
                level.getServer().isPvpAllowed(), true,TrueNames.get(edits,"freezeRadius",RADIUS),
                TrueNames.get(edits,"freezeTime",HOLD),TrueNames.get(edits,"ownerSafe",0)!=0);
        LEVELS.computeIfAbsent(level, k -> new TimeStop()).fields.put(field.owner(), field);
        sync(level, field);
        return true;
    }

    private static boolean allowed(Level level, TimeStopPayload field, Player player) {
        if (field.owner().equals(player.getUUID())) return !field.exempt();
        if (level.isClientSide && player.isLocalPlayer()) return field.affectsViewer();
        if (level instanceof ServerLevel server ? !server.getServer().isPvpAllowed() : !field.pvp()) return false;
        Player owner = level.getPlayerByUUID(field.owner());
        return owner == null || owner.canHarmPlayer(player);
    }

    private static void sync(ServerLevel level, TimeStopPayload field) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(field.center()) > VISIBLE * VISIBLE || !player.connection.hasChannel(field)) continue;
            TimeStopPayload packet = new TimeStopPayload(field.dimension(), field.owner(), field.center(),
                    field.start(), field.yaw(), field.tilt(), field.harmless(), level.getServer().isPvpAllowed(),
                    allowed(level, field, player),field.radius(),field.hold(),field.exempt());
            PacketDistributor.sendToPlayer(player, packet);
        }
    }

    public static void receive(Level level, TimeStopPayload field) {
        if (!level.isClientSide || !field.dimension().equals(level.dimension().location())
                || level.getGameTime() >= field.start() + field.duration()) return;
        LEVELS.computeIfAbsent(level, k -> new TimeStop()).fields.put(field.owner(), field);
    }

    private static boolean holding(TimeStopPayload field, long now) {
        long age = now - field.start();
        return !field.harmless() && age >= CHARGE && age < field.release();
    }

    /** Used by both sides of the simulation, including the renderer's frozen-entity interpolation. */
    public static boolean frozen(Entity entity) {
        if (LEVELS.isEmpty()) return false;
        Level level = entity.level();
        TimeStop state = LEVELS.get(level);
        if (state == null || entity.isRemoved() || entity.isSpectator()
                || entity instanceof Player player && (player.isCreative() || !player.isAlive())) return false;
        for (TimeStopPayload field : state.fields.values()) {
            if (holding(field, level.getGameTime()) && entity.distanceToSqr(field.center()) <= field.radius() * field.radius()
                    && (!(entity instanceof Player player) || allowed(level, field, player))) return true;
        }
        return false;
    }

    /** Delay a scheduled tick to the last overlapping expiry. No chunk loading or world-wide tick freeze. */
    public static int delay(Level level, BlockPos pos) {
        return delay(level, pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5);
    }

    public static int delay(Level level, double x, double y, double z) {
        if (LEVELS.isEmpty()) return 0;
        TimeStop state = LEVELS.get(level);
        if (state == null) return 0;
        int ticks = 0;
        long now = level.getGameTime();
        for (TimeStopPayload field : state.fields.values()) {
            if (holding(field, now) && field.center().distanceToSqr(x, y, z) <= field.radius() * field.radius())
                ticks = Math.max(ticks, (int)(field.start() + field.release() - now));
        }
        return ticks;
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    /** Intercept before damage containers, difficulty scaling and invulnerability frames are touched. */
    public static boolean defer(LivingEntity victim, DamageSource source, float amount) {
        if (LEVELS.isEmpty() || !(victim.level() instanceof ServerLevel level)
                || !(source.getDirectEntity() instanceof LivingEntity attacker) || source.getEntity() != attacker
                || !(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO) || source.is(DamageTypes.STING))) return false;
        if (!frozen(victim)) return false;
        if (frozen(attacker)) return true;
        if (!(amount > 0) || !Float.isFinite(amount) || !victim.isAlive()
                || victim.isInvulnerableTo(source)) return false;
        if (attacker instanceof Player from && victim instanceof Player to && !from.canHarmPlayer(to)) return true;
        LEVELS.get(level).pending.computeIfAbsent(victim, v -> new ArrayList<>()).add(new Hit(source, amount));
        return true;
    }

    private void releaseHits(ServerLevel level) {
        if (pending.isEmpty()) return;
        for (LivingEntity victim : List.copyOf(pending.keySet())) {
            if (!victim.isAlive() || victim.level() != level) {
                pending.remove(victim);
                continue;
            }
            if (frozen(victim)) continue;
            // Each strike still gets its own armor, effects and death attribution. The first one must
            // not grant invulnerability against all the other strikes delivered on this same tick.
            for (Hit hit : pending.remove(victim)) {
                if (!victim.isAlive() || victim.level() != level) break;
                if (hit.source.getEntity() instanceof Player from && victim instanceof Player to
                        && !from.canHarmPlayer(to)) continue;
                int previous = victim.invulnerableTime;
                victim.invulnerableTime = 0;
                try {
                    victim.hurt(hit.source, hit.amount);
                } finally {
                    victim.invulnerableTime = Math.max(previous, victim.invulnerableTime);
                }
            }
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        Level level = event.getLevel();
        TimeStop state = LEVELS.get(level);
        if (state == null) return;
        long now = level.getGameTime();
        for (var it = state.fields.values().iterator(); it.hasNext();) {
            TimeStopPayload field = it.next();
            long age = now - field.start();
            if (age >= field.duration() || age < -field.duration()) {
                if (age >= field.duration() && level instanceof ServerLevel server)
                    StaffProgress.give(server.getPlayerByUUID(field.owner()),"time");
                it.remove();
            }
            else if (level instanceof ServerLevel server && age > 0 && age % 10 == 0) sync(server, field);
        }
        if (level instanceof ServerLevel server) state.releaseHits(server);
        if (state.fields.isEmpty() && state.pending.isEmpty()) LEVELS.remove(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) LEVELS.remove(level);
    }
}
