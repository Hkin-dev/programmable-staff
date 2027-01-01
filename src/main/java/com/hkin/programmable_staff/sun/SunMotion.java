package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.spell.SolarBodies;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.*;

/** Physical flight uses world-space metres. Only the centre crossing a boundary changes dimensions. */
public final class SunMotion {
    private static final Map<ElementalProjectile, Optional<CultivatedStar>> LOCKS = new WeakHashMap<>();

    private SunMotion() {}

    public static boolean active(ServerLevel level) {
        return !SunLedger.get(level.getServer()).stars.isEmpty();
    }

    static boolean frozen(ServerLevel level, CultivatedStar body) {
        var p = body.center;
        return TimeStop.delay(level, p.x, p.y, p.z) > 0;
    }

    private static CultivatedStar trace(ServerLevel level, SunLedger world, Vec3 start, Vec3 direction, double distance) {
        CultivatedStar hit = null;
        for (var s : world.stars) {
            if (s.dimension != level.dimension() || s.merging()) continue;
            double d = s.sphere().entry(start, direction);
            if (d <= distance && Double.isFinite(d)) {
                distance = d;
                hit = s;
            }
        }
        return hit;
    }

    public static Vec3 hit(ServerLevel level, Entity source, Vec3 from, Vec3 to, double strength) {
        var world = SunLedger.get(level.getServer());
        if (world.stars.isEmpty() || source instanceof PrimedTnt) return null;
        var delta = to.subtract(from);
        var axis = delta.normalize();
        var star = trace(level, world, from, axis, delta.length());
        if (star == null) return null;
        var impact = from.add(axis.scale(star.sphere().entry(from, axis)));
        if (!frozen(level, star)) {
            if (source instanceof ElementalProjectile shot && shot.isIce()) {
                star.chilled = Math.max(star.chilled, 200);
                star.velocity = star.velocity.scale(.15);
            } else {
                star.impulse(axis.scale(strength));
            }
            star.join(source instanceof Player ? source.getUUID() : StaffCasting.casterUuid(source).orElse(null));
            world.changed();
        }
        level.sendParticles(star.phase == DARK ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.FLAME,
                impact.x, impact.y, impact.z, 16, .4, .4, .4, .15);
        return impact;
    }

    public static boolean attract(ServerLevel level, ElementalProjectile well, boolean collapse) {
        var data = SunLedger.get(level.getServer());
        if (data.stars.isEmpty()) return false;
        var body = LOCKS.computeIfAbsent(well, shot -> {
            Vec3 start = shot.position(), dir = shot.getDeltaMovement().normalize();
            var hit = trace(level, data, start, dir, Double.POSITIVE_INFINITY);
            if (hit == null) return Optional.empty();
            double d = Math.min(96, hit.sphere().entry(start, dir));
            var end = start.add(dir.scale(d));
            // Only test the local sight line, without loading the intervening world.
            if (!level.hasChunksAt(net.minecraft.core.BlockPos.containing(start),
                    net.minecraft.core.BlockPos.containing(end))) return Optional.empty();
            if (level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot))
                    .getType() != HitResult.Type.MISS) return Optional.empty();
            return Optional.of(hit);
        }).orElse(null);
        if (body == null) {
            double gap = 24;
            for (var b : data.stars) {
                if (b.dimension != level.dimension() || b.merging()) continue;
                double d = b.center.distanceTo(well.position()) - b.radius();
                if (d < gap) { body = b; gap = d; }
            }
        }
        if (body == null || body.dimension != level.dimension() || !data.stars.contains(body)) return false;
        if (!frozen(level, body)) {
            Vec3 diff = well.position().subtract(body.center);
            body.impulse(diff.normalize().scale((collapse ? 3.5 : .45) * Math.min(1, diff.length() / body.radius())));
            body.join(StaffCasting.casterUuid(well).orElse(null));
            data.setDirty();
        }
        return true;
    }

    public static void chill(ServerLevel level, Vec3 pos, double range) {
        for (var s : SunLedger.get(level.getServer()).stars) {
            if (s.dimension != level.dimension() || s.merging() || s.center.distanceTo(pos) > range + s.radius()) continue;
            s.chilled = Math.max(s.chilled, 600);
            s.velocity = s.velocity.scale(.35);
        }
    }

    static void blast(ServerLevel level, SunLedger data, Vec3 origin, double radius) {
        for (var s : data.stars) {
            if (s.dimension != level.dimension() || s.phase == EGG || s.merging() || frozen(level, s)) continue;
            var diff = s.center.subtract(origin);
            double gap = Math.max(0, diff.length() - s.radius());
            if (gap < radius * 2) s.impulse(diff.normalize().scale(Math.min(12, radius * 2 - gap)));
        }
    }

    static void advance(ServerLevel level, SunLedger world, CultivatedStar s) {
        s.previous = s.center;
        if (s.merging() || frozen(level, s)) return;
        if (s.chilled > 0) --s.chilled;
        if (s.velocity.lengthSqr() > .0001) {
            Vec3 next = s.center.add(s.velocity);
            if (!level.getWorldBorder().isWithinBounds(next.x, next.z)) {
                s.velocity = Vec3.ZERO;
                world.changed();
                return;
            }
            s.center = next;
            if (s.phase == SUN && level.dimension() == Level.OVERWORLD && s.previous.y < CultivatedStar.ZENITH
                    && next.y >= CultivatedStar.ZENITH) {
                // Arrest the ascent on the orbital plane. Stabilization still requires a real spell sun.
                s.center = next.with(net.minecraft.core.Direction.Axis.Y, CultivatedStar.ZENITH);
                s.velocity = Vec3.ZERO;
                s.atZenith = true;
                world.changed();
            } else {
                s.velocity = s.velocity.scale(s.mature() ? .9985 : .94);
                if (s.velocity.lengthSqr() <= .0001) {
                    s.velocity = Vec3.ZERO;
                    world.changed();
                }
            }
            if (transfer(level, world, s)) return;
            // Do not strand a body beyond a boundary it cannot traverse.
            double low = level.getMinBuildHeight() + .01;
            double high = level.dimension() == Level.NETHER ? level.getLogicalHeight() - .01 : 30000;
            if (s.center.y < low || s.center.y > high) {
                s.center = s.center.with(net.minecraft.core.Direction.Axis.Y, Math.clamp(s.center.y, low, high));
                s.velocity = Vec3.ZERO;
                world.changed();
            }
        }
        if (s.phase == SUN && level.dimension() == Level.OVERWORLD && Math.abs(s.center.y - CultivatedStar.ZENITH) < .001) {
            int count = SolarBodies.absorb(level, s.sphere());
            if (count > 0) {
                int oldCount = s.absorbed;
                s.absorbed += count;
                if (oldCount < 10 && s.absorbed >= 10) world.award(s, SunStep.TEN);
                if (!s.stable) {
                    s.velocity = Vec3.ZERO;
                    s.stable = true;
                    s.atZenith = true;
                    world.award(s, SunStep.ZENITH);
                    world.checkBalance();
                    SunSignals.birth(level, s);
                }
                world.changed();
            }
        }
    }

    static boolean transfer(ServerLevel level, SunLedger data, CultivatedStar star) {
        if (!star.mature()) return false;
        boolean down = level.dimension() == Level.OVERWORLD;
        if (!down && level.dimension() != Level.NETHER) return false;
        double gate = down ? level.getMinBuildHeight() : level.getLogicalHeight();
        if (star.crossing) {
            if (Math.abs(star.center.y - gate) > star.radius()) star.crossing = false;
            return false;
        }
        if (down ? star.previous.y < gate || star.center.y >= gate : star.previous.y > gate || star.center.y <= gate)
            return false;
        var target = level.getServer().getLevel(down ? Level.NETHER : Level.OVERWORLD);
        if (target == null) return false;
        double scale = down ? .125 : 8;
        double y = (down ? target.getLogicalHeight() : target.getMinBuildHeight()) + star.center.y - gate;
        var dest = new Vec3(star.center.x * scale, y, star.center.z * scale);
        if (!target.getWorldBorder().isWithinBounds(dest.x, dest.z)) return false;
        SunSignals.chime(level, star.previous, true);
        star.dimension = target.dimension();
        star.center = star.previous = dest;
        star.stable = star.atZenith = false;
        star.inSea = false;
        star.seaOrigin = null;
        star.resetErosion();
        star.crossing = true;
        star.inside.clear();
        if (down && star.phase == SUN) data.award(star, SunStep.DESCENT);
        if (!down && star.phase == DARK) data.award(star, SunStep.ASCENT);
        data.changed();
        SunSignals.chime(target, dest, false);
        return true;
    }

    /** Segment of relative motion catches fast, simultaneous passages through the 40 m contact sphere. */
    static double contactTime(CultivatedStar a, CultivatedStar b) {
        Vec3 p = a.previous.subtract(b.previous);
        Vec3 delta = a.center.subtract(b.center).subtract(p);
        double r = a.radius() + b.radius(), c = p.lengthSqr() - r*r;
        if (c <= 0) return 0;
        double u = delta.lengthSqr(), v = p.dot(delta);
        double disc = v*v - u*c;
        if (u == 0 || v >= 0 || disc < 0) return -1;
        double t = (-v - Math.sqrt(disc)) / u;
        return t <= 1 ? t : -1;
    }
}
