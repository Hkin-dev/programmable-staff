package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.network.SaberPathPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.hkin.programmable_staff.spell.FlightRune.*;
import static com.hkin.programmable_staff.spell.StaffCasting.ProjectileDef.SABER_RANGE;

/** A saber travels its entire path in the casting tick. Distance replaces projectile age. */
final class SaberTrace {
    private static final double STEP = .375;
    private static final int MAX_REDIRECTS = 12;
    private static final EnumSet<FlightRune> PATH = EnumSet.of(WAVE, SPIRAL, TURNBACK, RICOCHET,
            WALL_GLIDE, ERRATIC, FOCUS, DIVERGE);
    record Contact(Vec3 point, Vec3 direction) {}
    record Hit(EntityHitResult result, LivingEntity target, Vec3 direction) {}
    record Result(List<Vec3> points, List<Hit> hits, List<BlockPos> blocks, Contact first, Contact end, LivingEntity lock) {}

    static boolean needed(StaffCasting.CastState state) {
        return state.homingRange > 0 || state.enchantments.piercing() > 0
                || state.flight.stream().anyMatch(PATH::contains);
    }

    private final ServerLevel level;
    private final LivingEntity caster;
    private final StaffCasting.CastState state;
    private final EnumSet<FlightRune> runes;
    private final Set<LivingEntity> crossed = new HashSet<>();
    private final List<Hit> hits = new ArrayList<>();
    private final List<Vec3> points = new ArrayList<>();
    private final List<BlockPos> blocks;
    private LivingEntity lock;
    private double lockRange;
    private Contact first;
    private Vec3 focus;
    private final double bend;
    private boolean returned;
    private double nextTurn;
    private List<LivingEntity> nearby = List.of();
    private Vec3 searchCenter;
    private Vec3 collisionCenter;
    private List<Entity> colliders;

    private final double length;
    SaberTrace(ServerLevel level, LivingEntity caster, StaffCasting.CastState state, Vec3 origin) {
        this(level,caster,state,origin,SABER_RANGE);
    }
    SaberTrace(ServerLevel level, LivingEntity caster, StaffCasting.CastState state, Vec3 origin, double length) {
        this.length = length;
        this.level = level;
        this.caster = caster;
        this.state = state;
        runes = state.flight;
        blocks = BlastMining.enabled(state) ? new ArrayList<>() : null;
        focus = state.focus;
        bend = focus == null ? 0 : origin.distanceTo(focus) * state.option("focusDelay",25)/100.;
        if (state.homingRange > 0 && state.targetId != null
                && level.getEntity(state.targetId) instanceof LivingEntity target) {
            lock = target;
            lockRange = Math.max(state.homingRange, state.lockRange);
        }
        if (runes.contains(ERRATIC)) nextTurn = state.option("errMin",3) + level.random.nextInt(1+state.option("errRand",4));
    }

    Result trace(Vec3 origin, Vec3 view) {
        Vec3 pos = origin, axis = view.normalize(), direction = axis;
        points.add(pos);
        double traveled = 0;
        int redirects = 0;
        while (traveled < length - 1e-6 && points.size() < SaberPathPayload.LIMIT) {
            double step = Math.min(STEP, length - traveled);
            if (runes.contains(TURNBACK) && !returned) {
                double untilTurn = length * state.option("turnRatio",50)/100. - traveled;
                if (untilTurn > 1e-6) step = Math.min(step, untilTurn);
                else {
                    axis = axis.reverse();
                    returned = true;
                    focus = null;
                    lock = null;
                }
            }
            if (runes.contains(ERRATIC) && traveled >= nextTurn) {
                axis = FlightRune.scatter(level.random, axis);
                nextTurn = traveled + state.option("errMin",3) + level.random.nextInt(1+state.option("errRand",4));
            }
            if (focus != null && traveled >= bend) {
                Vec3 to = focus.subtract(pos);
                if (to.dot(axis) <= 0) focus = null;
                else axis = to.normalize();
            }
            if (runes.contains(DIVERGE) && traveled < 6 && !returned && redirects == 0) {
                double strength = runes.contains(HEAVY) ? .012 : .048;
                axis = axis.add(state.saberOutward.scale(strength * step * state.option("divergence",100)/100.)).normalize();
            }
            if (state.homingRange > 0) axis = home(pos, axis, step);
            direction = tangent(axis, traveled + step * .5);
            Vec3 next = pos.add(direction.scale(step));
            var block = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            boolean wall = block.getType() == HitResult.Type.BLOCK;
            if (wall) next = block.getLocation();

            // Only test the visible part of this segment. Piercing is per ray, not per step.
            if (collisionCenter == null || pos.distanceToSqr(collisionCenter) > 4) {
                // An instant ray cannot outlive this query. Include the next step and entity bounds.
                collisionCenter = pos;
                colliders = level.getEntities((Entity) null, new AABB(pos, pos).inflate(3), Entity::isPickable);
            }
            EntityHitResult entity;
            while ((entity = StaffCasting.closestLiving(caster, pos, next, crossed, colliders)) != null) {
                var living = StaffCasting.resolveLivingHit(entity.getEntity());
                crossed.add(living);
                hits.add(new Hit(entity, living, direction));
                if (first == null) first = new Contact(entity.getLocation(), direction);
                if (hits.size() > state.enchantments.piercing()) {
                    points.add(entity.getLocation());
                    return finish(entity.getLocation(), direction);
                }
            }
            traveled += pos.distanceTo(next);
            points.add(next);
            pos = next;
            if (!wall) continue;
            // Resolve all reflections against the original terrain before any block changes.
            if (blocks != null && !blocks.contains(block.getBlockPos())) blocks.add(block.getBlockPos());
            if (first == null) first = new Contact(pos, direction);
            if (runes.contains(ADHESIVE) || !(runes.contains(RICOCHET) || runes.contains(WALL_GLIDE))
                    || ++redirects > MAX_REDIRECTS) break;
            Vec3 normal = Vec3.atLowerCornerOf(block.getDirection().getNormal());
            double dot = direction.dot(normal);
            if (dot >= 0) break;
            axis = direction.subtract(normal.scale(dot * (runes.contains(RICOCHET) ? 2 : 1)));
            if (axis.lengthSqr() < 1e-6) axis = normal.y == 0 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            axis = axis.normalize();
            focus = null;
            // Resume just outside the exact face. No extra range for repeated bounces.
            pos = pos.add(normal.scale(1e-5));
            traveled += 1e-5;
        }
        return finish(points.getLast(), direction);
    }

    private Result finish(Vec3 point, Vec3 direction) {
        return new Result(points, hits, blocks == null ? List.of() : blocks, first, new Contact(point, direction), lock);
    }

    private Vec3 tangent(Vec3 axis, double distance) {
        boolean spiral = runes.contains(SPIRAL), wave = runes.contains(WAVE);
        if (!spiral && !wave) return axis;
        Vec3 side = axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 next = axis;
        if (wave) next = next.add(side.scale(.75 * state.option("waveAmp",45)/45. * Math.cos(distance * Math.TAU * 2 / state.option("wavePeriod",16))));
        if (spiral) {
            double phase = distance * Math.TAU * 2 / state.option("spiralPeriod",12);
            double amplitude = .72 * state.option("spiralAmp",38)/38.;
            next = next.add(side.scale(amplitude * Math.cos(phase)))
                    .add(axis.cross(side).scale(amplitude * Math.sin(phase)));
        }
        return next.normalize();
    }

    private Vec3 home(Vec3 pos, Vec3 axis, double step) {
        int radius = state.homingRange;
        if (lock != null && (!Homing.valid(lock, caster) || crossed.contains(lock)
                || pos.distanceToSqr(StaffTargeting.targetPoint(lock)) > lockRange * lockRange)) lock = null;
        if (lock == null) {
            // The extra two blocks cover all probes until the next spatial query.
            if (searchCenter == null || searchCenter.distanceToSqr(pos) > 4) {
                searchCenter = pos;
                nearby = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius + 2),
                        target -> Homing.valid(target, caster));
            }
            double best = radius * radius;
            for (var candidate : nearby) {
                if (crossed.contains(candidate)) continue;
                double d = pos.distanceToSqr(StaffTargeting.targetPoint(candidate));
                if (d <= best) { lock = candidate; best = d; }
            }
        }
        if (lock == null) return axis;
        Vec3 to = StaffTargeting.targetPoint(lock).subtract(pos);
        if (to.lengthSqr() > radius * radius) return axis;
        lockRange = radius;
        if (to.lengthSqr() < 1e-8) return axis;
        double weight = Math.min(1, step * (.28 + 1.6 / to.length()));
        Vec3 desired = to.normalize();
        if (axis.dot(desired) < -.999) return desired;
        return axis.lerp(desired, weight).normalize();
    }
}
