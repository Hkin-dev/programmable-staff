package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.PriorityQueue;

import static com.hkin.programmable_staff.spell.StaffCasting.*;

/** A straight segment between launch and the first interaction. The prepared
 * carrier is not inserted, tracked, ticked or sent to clients during transit. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class VirtualFlight {
    private static final String ARRIVED = "ps_virtual_arrival";
    private static final int DISTANCE_SCALE = 100, CLOCK_SCALE = 10;
    private static final int MAX_LOADING = 4, PREFETCH = 20;
    private static final TicketType<ChunkPos> TICKET = TicketType.create(
            "programmable_staff_virtual", Comparator.comparingLong(ChunkPos::toLong));
    private static final Map<ServerLevel, VirtualFlight> LEVELS = new IdentityHashMap<>();
    private record Trip(Entity shot, LivingEntity caster, Vec3 entry, int age, long due) {}
    private final PriorityQueue<Trip> pending = new PriorityQueue<>(Comparator.comparingLong(Trip::due));
    private final Map<ChunkPos, ArrayList<Trip>> loading = new LinkedHashMap<>();

    static long estimate(ProjectileDef def, CastState state, boolean repeat) {
        if (state.orbit || state.flight.contains(FlightRune.STATIONARY) || state.flight.contains(FlightRune.STORED_FORCE)
                || def.field() != null || def.kind().equals("lightsaber")
                || (def.kind().equals("spark") && def.mode() == TriggerMode.NONE && !repeat)) return 0;
        int life = adjustedLifetime(def, state);
        if (def.kind().equals("tnt") && !state.eternal) life = def.option("fuse",0)>0 ? def.option("fuse",0) : Math.clamp(life, 20, Short.MAX_VALUE);
        int first = repeat ? firstPulse(life,state.periodSettings)
                : def.mode()==TriggerMode.TIMER ? Math.min(life,timer(def,state)) : travelTime(def.mode(),life);
        return Math.round(getProjectileSpeed(def.speed(), state) * first * DISTANCE_SCALE);
    }

    private static int firstPulse(int life, net.minecraft.nbt.CompoundTag options) {
        int start = TrueNames.get(options,"pulseStart",0);
        return Math.min(life,start>0 ? start : TrueNames.get(options,"period",10));
    }

    private static int travelTime(TriggerMode mode, int lifetime) {
        return switch (mode) {
            case TIMER -> Math.min(lifetime, Math.max(20, lifetime / 2));
            case PERIODIC -> Math.min(lifetime, 10);
            default -> lifetime;
        };
    }

    static boolean send(ServerLevel level, Entity shot, LivingEntity caster, TriggerMode mode, int lifetime) {
        int first = travelTime(mode, lifetime);
        if (shot instanceof PrimedTnt tnt && !shot.getTags().contains(TAG_ETERNAL))
            first = mode == TriggerMode.TIMER ? Math.min(tnt.getFuse(), Math.max(20, lifetime / 2)) : travelTime(mode, tnt.getFuse());
        int limit = shot instanceof PrimedTnt tnt && !shot.getTags().contains(TAG_ETERNAL) ? tnt.getFuse() : lifetime;
        if (mode==TriggerMode.TIMER) first = Math.min(limit,intTagValue(shot,TAG_TIMER_PREFIX,first));
        if (mode==TriggerMode.PERIODIC) first = firstPulse(limit,TrueNames.snapshot(shot));
        // Leave the event itself to the normal projectile handlers. Impact shots
        // also get a short approach in which they can home and collide.
        int tail = (mode == TriggerMode.NONE || mode == TriggerMode.COLLISION)
                && !shot.getTags().contains(TAG_TELEPORT) ? Math.min(6, first) : 1;
        Vec3 velocity = shot.getDeltaMovement();
        Vec3 entry = shot.position().add(velocity.scale((double)first * DISTANCE_SCALE - tail));
        if (shot.getTags().contains(TAG_TELEPORT) && level.isOutsideBuildHeight(BlockPos.containing(entry))) {
            entry = new Vec3(entry.x, level.getMaxBuildHeight() - 4, entry.z);
        }
        if (!Double.isFinite(entry.lengthSqr()) || !level.getWorldBorder().isWithinBounds(entry.x, entry.z)
                || !level.isInWorldBounds(BlockPos.containing(entry))) {
            if (caster instanceof ServerPlayer player)
                player.displayClientMessage(Component.translatable("message.programmable_staff.virtual_bounds"), true);
            return false;
        }
        int age = first - tail;
        long due = level.getGameTime() + (age + CLOCK_SCALE - 1) / CLOCK_SCALE;
        LEVELS.computeIfAbsent(level, k -> new VirtualFlight()).pending.add(new Trip(shot, caster, entry, age, due));
        return true;
    }

    private static boolean valid(ServerLevel level, Trip trip) {
        return !trip.shot.isRemoved() && trip.caster.level() == level && !trip.caster.isRemoved()
                && level.getWorldBorder().isWithinBounds(trip.entry.x, trip.entry.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        VirtualFlight flights = LEVELS.get(level);
        if (flights == null) return;
        flights.update(level);
        if (flights.pending.isEmpty() && flights.loading.isEmpty()) LEVELS.remove(level);
        else level.resetEmptyTime();
    }

    private void update(ServerLevel level) {
        long now = level.getGameTime();
        var chunks = level.getChunkSource();
        while (!pending.isEmpty() && pending.peek().due <= now + PREFETCH) {
            Trip trip = pending.peek();
            if (!valid(level, trip)) {
                pending.remove();
                continue;
            }
            ChunkPos key = new ChunkPos(BlockPos.containing(trip.entry));
            if (!loading.containsKey(key) && loading.size() >= MAX_LOADING) break;
            pending.remove();
            loading.computeIfAbsent(key, pos -> {
                chunks.addRegionTicket(TICKET, pos, 2, pos);
                return new ArrayList<>();
            }).add(trip);
        }
        // Schedule only endpoint tickets. A slow chunk stalls its own arrivals,
        // never a synchronous terrain request on the server tick.
        var it = loading.entrySet().iterator();
        while (it.hasNext()) {
            var group = it.next();
            var pos = group.getKey();
            boolean ready = chunks.getChunkNow(pos.x, pos.z) != null && level.isPositionEntityTicking(pos.getMiddleBlockPosition(0));
            group.getValue().removeIf(trip -> {
                if (!valid(level, trip)) return true;
                if (!ready || now < trip.due) return false;
                var shot = trip.shot;
                shot.moveTo(trip.entry, shot.getYRot(), shot.getXRot());
                shot.tickCount = trip.age;
                if (shot instanceof PrimedTnt tnt && !shot.getTags().contains(TAG_ETERNAL))
                    tnt.setFuse(Math.max(1, tnt.getFuse() - trip.age));
                shot.addTag(ARRIVED);
                level.addFreshEntity(shot);
                return true;
            });
            if (group.getValue().isEmpty()) {
                chunks.removeRegionTicket(TICKET, pos, 2, pos);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var flights = LEVELS.remove(level);
        if (flights != null) for (var pos : flights.loading.keySet())
            level.getChunkSource().removeRegionTicket(TICKET, pos, 2, pos);
    }

    public static void teleport(Entity shot, LivingEntity owner) {
        if (SpellGuard.isolated(shot)) return;
        if (!shot.getTags().contains(ARRIVED) && TrueNames.param(shot,"landing",0)==0) {
            Vec3 from=owner.position();
            owner.teleportTo(shot.getX(), shot.getY(), shot.getZ());
            StaffProgress.teleport(owner,from);
            return;
        }
        if (!(shot.level() instanceof ServerLevel level) || owner.level() != level || !owner.isAlive()) return;
        BlockPos at = shot.blockPosition();
        if (!level.getWorldBorder().isWithinBounds(at) || !level.hasChunkAt(at)) return;
        // Prefer the requested floor, including underground. In open air find
        // a walkable surface instead of dropping the player from flight altitude.
        if (land(level, owner, at)) return;
        int radius = TrueNames.param(shot,"landRadius",3);
        for (var column : BlockPos.withinManhattan(at, radius, 0, radius)) {
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            if (land(level, owner, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column))) return;
        }
        if (owner instanceof ServerPlayer player)
            player.displayClientMessage(Component.translatable("message.programmable_staff.no_landing"), true);
    }

    private static boolean land(ServerLevel level, LivingEntity owner, BlockPos feet) {
        if (level.isOutsideBuildHeight(feet.above()) || level.isOutsideBuildHeight(feet.below())
                || (level.dimensionType().hasCeiling() && feet.getY() >= level.getMinBuildHeight() + level.dimensionType().logicalHeight()))
            return false;
        var floor = level.getBlockState(feet.below());
        if (!floor.isCollisionShapeFullBlock(level, feet.below()) || floor.is(Blocks.MAGMA_BLOCK)
                || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())) return false;
        Vec3 from=owner.position();
        owner.teleportTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
        StaffProgress.teleport(owner,from);
        owner.fallDistance = 0;
        return true;
    }
}
