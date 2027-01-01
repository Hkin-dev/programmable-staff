package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.network.SolarSkyPayload;
import com.hkin.programmable_staff.network.SolarSkyPayload.Wave;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** Level-owned volumes, independent of chunk tracking and the world's block build limit. */
public final class SolarBodies {
    private static final Map<ServerLevel, SolarBodies> SKIES = new HashMap<>();
    private final Map<Integer, Body> bodies = new LinkedHashMap<>();
    private final Map<ElementalProjectile, Optional<Body>> locks = new WeakHashMap<>();
    private final Map<LivingEntity, Long> lastContact = new WeakHashMap<>();
    private double minY = Double.POSITIVE_INFINITY;
    private final BitSet slots = new BitSet();
    private int next;
    private boolean dirty;
    private float tilt;

    private record Birth(long start, int lifetime, Vec3 anchor, float tilt, UUID caster, boolean ownerSafe) {}
    static final class Body {
        final Birth birth;
        final int slot;
        final boolean harmless;
        SolarSphere sphere;
        Vec3 velocity = Vec3.ZERO;
        boolean displaced;

        Body(Birth birth, int slot, boolean harmless) {
            this.birth = birth;
            this.slot = slot;
            this.harmless = harmless;
            sphere = SolarSphere.spawn(slot, birth.anchor, birth.tilt);
        }

        void pull(Vec3 point, double force) {
            Vec3 delta = point.subtract(sphere.center());
            velocity = velocity.add(delta.normalize().scale(force * Math.min(1, delta.length()/sphere.radius())));
        }

        Wave pose(int count) {
            return new Wave(birth.start, birth.lifetime, slot, count, displaced ? sphere.center() : birth.anchor,
                    birth.tilt, displaced ? sphere.radius() : 0, velocity);
        }
    }

    static void add(ServerLevel level, UUID caster, Vec3 anchor, int amount, int lifetime, boolean harmless, boolean ownerSafe) {
        var sky = SKIES.computeIfAbsent(level, l -> new SolarBodies());
        if (sky.bodies.isEmpty()) sky.tilt = (float)Math.clamp(-Math.sin(level.getSunAngle(0)), -.61566, .61566);
        var birth = new Birth(level.getGameTime(), lifetime, anchor, sky.tilt, caster, ownerSafe);
        for (int i = 0; i < amount; i++) {
            int slot = sky.slots.nextClearBit(sky.next);
            sky.next = slot+1;
            sky.slots.set(slot);
            Body b = new Body(birth, slot, harmless);
            sky.bodies.put(slot, b);
            sky.minY = Math.min(sky.minY, b.sphere.center().y-b.sphere.radius());
        }
        sky.dirty = true;
    }

    static void clear(ServerLevel level) { SKIES.remove(level); }

    static long count(ServerLevel level) {
        var sky = SKIES.get(level);
        if (sky == null) return 0;
        long now = level.getGameTime();
        return sky.bodies.values().stream().filter(b -> b.birth.start+b.birth.lifetime > now).count();
    }

    public static List<SolarSphere> positions(ServerLevel level) {
        var sky = SKIES.get(level);
        return sky == null ? List.of() : sky.bodies.values().stream().map(b -> b.sphere).toList();
    }

    /** Only physically intersecting spell suns are removed. The ground spell keeps its own clock. */
    public static int absorb(ServerLevel level, SolarSphere sphere) {
        var sky = SKIES.get(level);
        if (sky == null) return 0;
        int count = 0;
        for (var it = sky.bodies.values().iterator(); it.hasNext();) {
            var b = it.next();
            double r = sphere.radius() + b.sphere.radius();
            if (level.getGameTime() >= b.birth.start + b.birth.lifetime ||
                    sphere.center().distanceToSqr(b.sphere.center()) > r*r) continue;
            sky.slots.clear(b.slot);
            sky.next = Math.min(sky.next, b.slot);
            sky.dirty = true;
            it.remove();
            count++;
        }
        return count;
    }

    private void send(ServerLevel level, long now) {
        List<Wave> waves = new ArrayList<>();
        Body first = null;
        int count = 0;
        for (Body b : bodies.values()) {
            if (first == null || b.displaced || first.displaced || first.slot+count != b.slot
                    || !first.birth.equals(b.birth)) {
                if (first != null) waves.add(first.pose(count));
                first = b;
                count = 0;
            }
            count++;
        }
        if (first != null) waves.add(first.pose(count));
        for (int from = 0; ; from += SolarSkyPayload.PAGE) {
            int to = Math.min(waves.size(), from + SolarSkyPayload.PAGE);
            var packet = new SolarSkyPayload(level.dimension().location(), now, from == 0, to == waves.size(),
                    waves.subList(from,to));
            for (var player : level.players())
                if (player.connection.hasChannel(packet)) PacketDistributor.sendToPlayer(player, packet);
            if (to == waves.size()) break;
        }
    }

    static void tick(ServerLevel level) {
        var sky = SKIES.get(level);
        if (sky == null) return;
        long now = level.getGameTime();
        boolean moving = false;
        sky.minY = Double.POSITIVE_INFINITY;
        for (var it = sky.bodies.values().iterator(); it.hasNext();) {
            Body b = it.next();
            if (now >= b.birth.start+b.birth.lifetime) {
                sky.slots.clear(b.slot);
                sky.next = Math.min(sky.next, b.slot);
                it.remove();
                sky.dirty = true;
                continue;
            }
            if (b.velocity != Vec3.ZERO) {
                b.sphere = new SolarSphere(b.sphere.center().add(b.velocity), b.sphere.radius());
                b.velocity = b.velocity.scale(.974);
                if (b.velocity.lengthSqr() < .0001) {
                    b.velocity = Vec3.ZERO;
                    sky.dirty = true;
                }
                sky.dirty |= !b.displaced;
                b.displaced = true;
                moving = true;
            }
            sky.minY = Math.min(sky.minY, b.sphere.center().y-b.sphere.radius());
        }
        if (sky.dirty || now % (moving ? 2 : 20) == 0) sky.send(level, now);
        sky.dirty = false;
        if (sky.bodies.isEmpty()) clear(level);
    }

    public static void contact(ServerLevel level, LivingEntity target) {
        var sky = SKIES.get(level);
        if (sky == null || target.getBoundingBox().maxY < sky.minY || !target.isAlive()
                || target.isSpectator() || TimeStop.frozen(target)) return;
        long now = level.getGameTime();
        if (now < sky.lastContact.getOrDefault(target, -10L)+10) return;
        boolean touched = false;
        var box = target.getBoundingBox();
        for (Body b : sky.bodies.values()) {
            double r = b.sphere.radius();
            if (box.distanceToSqr(b.sphere.center()) > r*r) continue;
            if (b.birth.ownerSafe && b.birth.caster.equals(target.getUUID())) continue;
            if (!touched) {
                touched = true;
                sky.lastContact.put(target, now);
                level.sendParticles(ParticleTypes.FLAME, target.getX(), target.getEyeY(), target.getZ(), 12, 1.8, 1.8, 1.8, .09);
            }
            if (b.harmless) continue;
            if (target instanceof Player player) {
                if (player.isCreative()) return;
                if (!player.getUUID().equals(b.birth.caster) && (!(level.getEntity(b.birth.caster) instanceof Player caster)
                        || !level.getServer().isPvpAllowed() || !caster.canHarmPlayer(player))) continue;
            }
            target.igniteForSeconds(8);
            target.hurt(level.damageSources().onFire(), 12);
            return;
        }
    }

    private record Hit(Body body, double distance) {}
    private Hit trace(Vec3 start, Vec3 unit, double limit) {
        Body closest = null;
        for (Body body : bodies.values()) {
            double d = body.sphere.entry(start, unit);
            if (d <= limit && Double.isFinite(d)) {
                closest = body;
                limit = d;
            }
        }
        return closest == null ? null : new Hit(closest, limit);
    }

    static Body aim(ServerLevel level, Entity source, Vec3 start, Vec3 direction) {
        var sky = SKIES.get(level);
        if (sky == null) return null;
        Vec3 unit = direction.normalize();
        Hit hit = sky.trace(start, unit, Double.POSITIVE_INFINITY);
        if (hit == null) return null;
        // Clip only the local line of sight. Never load a corridor of chunks up to the sun.
        var end = start.add(unit.scale(Math.min(96, hit.distance)));
        return level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source))
                .getType() == HitResult.Type.MISS ? hit.body : null;
    }

    static void attract(ServerLevel level, ElementalProjectile well, boolean collapse) {
        var sky = SKIES.get(level);
        if (sky == null) return;
        Body body = sky.locks.computeIfAbsent(well, shot -> Optional.ofNullable(
                aim(level, shot, shot.position(), shot.getDeltaMovement()))).orElse(null);
        if (body == null) {
            double nearest = 256;
            for (var b : sky.bodies.values()) {
                double gap = b.sphere.center().distanceTo(well.position()) - b.sphere.radius();
                if (gap < nearest) { body = b; nearest = gap; }
            }
        }
        if (body != null && sky.bodies.get(body.slot) == body) body.pull(well.position(), collapse ? 6 : .45);
    }

    static Vec3 strike(ServerLevel level, Vec3 start, Vec3 end, double impulse) {
        var sky = SKIES.get(level);
        if (sky == null || Math.max(start.y, end.y) < sky.minY) return null;
        Vec3 delta = end.subtract(start);
        Vec3 unit = delta.normalize();
        Hit hit = sky.trace(start, unit, delta.length());
        if (hit == null) return null;
        Vec3 impact = start.add(unit.scale(hit.distance));
        hit.body.velocity = hit.body.velocity.add(unit.scale(impulse));
        level.sendParticles(ParticleTypes.FLAME, impact.x, impact.y, impact.z, 32, .65, .65, .65, .21);
        return impact;
    }

    public static boolean collide(ServerLevel level, Entity shot) {
        var sky = SKIES.get(level);
        if (shot.isRemoved() || sky == null && !com.hkin.programmable_staff.sun.SunMotion.active(level)
                || shot.getTags().contains(StaffCasting.TAG_HARMLESS)
                || shot instanceof ElementalProjectile well && well.isBlackHole()
                || StaffCasting.casterUuid(shot).isEmpty()) return false;
        Vec3 start = new Vec3(shot.xo, shot.yo, shot.zo);
        Vec3 impact = com.hkin.programmable_staff.sun.SunMotion.hit(level, shot, start, shot.position(), 8);
        if (impact == null) {
            if (sky == null || Math.max(shot.yo, shot.getY()) < sky.minY) return false;
            impact = strike(level, start, shot.position(), 8);
        }
        if (impact == null) return false;
        shot.setPos(impact);
        if (shot.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)
                || shot.getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE))
            StaffCasting.releaseStoredSpell(shot, false, impact);
        return true;
    }
}
