package com.hkin.programmable_staff.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import static com.hkin.programmable_staff.alchemy.OpusItems.*;
import static com.hkin.programmable_staff.alchemy.MagnumOpus.*;

final class Conjunction {
    private static final Map<MinecraftServer,List<Pulse>> PULSES = new WeakHashMap<>();
    private static final Map<ServerLevel,List<Motion>> FLIGHTS = new WeakHashMap<>();
    private static final String FUSION = "programmable_staff_fusion";
    private record Pulse(long tick, Vec3 point, UUID moon, UUID caster) {
        boolean hot() { return moon == null; }
        double error(Pulse other) {
            Vec3 upper = hot()?other.point:point, lower = hot()?point:other.point;
            double dx = upper.x/8-lower.x, dz = upper.z/8-lower.z;
            return Math.abs(upper.y-lower.y)<=1 ? dx*dx+dz*dz : Double.POSITIVE_INFINITY;
        }
        ItemEntity material(ServerLevel overworld) {
            return !hot() && overworld.getEntity(moon) instanceof ItemEntity i && i.isAlive()
                    && i.getItem().is(MOON.get()) && i.position().distanceToSqr(point)<.25 ? i : null;
        }
    }
    static void cold(ServerLevel l, ItemEntity moon, UUID caster) {
        if (l.dimension()==Level.OVERWORLD && moon.level()==l && moon.getItem().is(MOON.get()))
            strike(l,new Pulse(l.getServer().getTickCount(),moon.position(),moon.getUUID(),caster));
    }
    static void hot(ServerLevel l, Vec3 point, UUID caster) {
        if (l.dimension()==Level.NETHER) strike(l,new Pulse(l.getServer().getTickCount(),point,null,caster));
    }
    private static void strike(ServerLevel l, Pulse pulse) {
        var world = l.getServer().overworld();
        var list = PULSES.computeIfAbsent(l.getServer(),k->new ArrayList<>());
        list.removeIf(p -> pulse.tick-p.tick>10 || !p.hot() && (p.moon.equals(pulse.moon) || p.material(world)==null));
        var mate = list.stream().filter(p -> p.hot()!=pulse.hot() && p.error(pulse)<=1)
                .min(Comparator.comparingDouble((Pulse p)->p.error(pulse)).thenComparingLong(p->-p.tick)).orElse(null);
        sound(l,pulse.point,SoundEvents.BELL_BLOCK,pulse.hot()?.88f:1.12f);
        if (mate==null) {
            list.add(pulse);
            return;
        }
        var moon = (pulse.hot()?mate:pulse).material(world);
        if (moon==null) return;
        list.remove(mate);
        moon.setItem(SUN.toStack());
        OpusStep.CITRINITAS.award(l,pulse.caster);
        if (!pulse.caster.equals(mate.caster)) OpusStep.CITRINITAS.award(l,mate.caster);
        burst(world,moon.position(),ParticleTypes.TOTEM_OF_UNDYING,50);
        sound(world,moon.position(),SoundEvents.BEACON_ACTIVATE,1.6f);
    }

    record Motion(ItemEntity item, Vec3 start, Vec3 delta) {
        Vec3 at(double t) { return start.add(delta.scale(t)); }
    }
    static void tick(ServerLevel l,ItemEntity item) {
        var tag = item.getPersistentData();
        if (tag.contains(FUSION)) {
            if (l.getGameTime()>=tag.getLong(FUSION)) {
                tag.remove(FUSION);
                item.setNoGravity(false);
                item.setNoPickUpDelay();
            } else {
                item.setDeltaMovement(Vec3.ZERO);
                double remaining=tag.getLong(FUSION)-l.getGameTime();
                double angle=remaining*.46, r=remaining*.075;
                Vec3 mid=item.position().add(0,.15,0);
                Vec3 v=new Vec3(Math.cos(angle)*r,Math.sin(angle)*r*.6,Math.sin(angle)*r);
                burst(l,mid,ParticleTypes.CRIMSON_SPORE,4);
                for (int sign:new int[]{-1,1}) {
                    var tip=mid.add(v.scale(sign));
                    l.sendParticles(sign<0?ParticleTypes.END_ROD:ParticleTypes.FLAME,
                            tip.x,tip.y,tip.z,3,.025,.025,.025,.005);
                }
            }
            return;
        }
        if (l.dimension()!=Level.END || item.getItem().is(STONE.get())) return;
        Vec3 a = new Vec3(item.xOld,item.yOld,item.zOld), v = item.position().subtract(a);
        if (v.lengthSqr()<.64-1e-8 || new AABB(a,item.position()).distanceToSqr(new Vec3(0,a.y,0))>16) return;
        FLIGHTS.computeIfAbsent(l,k->new ArrayList<>()).add(new Motion(item,a,v));
    }

    static void finish(ServerLevel l) {
        var list = PULSES.get(l.getServer());
        if (list!=null && (l.dimension()==Level.OVERWORLD || l.dimension()==Level.NETHER)) {
            long now = l.getServer().getTickCount();
            list.removeIf(p -> now-p.tick>10);
            for (var p:list) {
                if (p.hot()!=(l.dimension()==Level.NETHER) || !p.hot() && p.material(l)==null) continue;
                for (int k=0;k<8;k++) {
                    double a = k*Math.PI/4 + .22*(now-p.tick);
                    l.sendParticles(p.hot()?ParticleTypes.FLAME:ParticleTypes.SNOWFLAKE,
                            p.point.x+.52*Math.cos(a),p.point.y+.1,p.point.z+.52*Math.sin(a),1,0,0,0,0);
                }
            }
        }
        var paths = FLIGHTS.remove(l);
        if (paths==null) return;
        var used = new HashSet<ItemEntity>();
        for (var sun:paths) if (sun.item.getItem().is(SUN.get()) && sun.item.isAlive()) {
            for (var moon:paths) if (!used.contains(moon.item) && moon.item.getItem().is(MOON.get()) && moon.item.isAlive()
                    && collide(l,sun,moon)) {
                used.add(moon.item);
                break;
            }
        }
    }

    static boolean beam(ServerLevel l, Vec3 p) {
        if (l.dimension()!=Level.END || p.horizontalDistanceSqr()>9) return false;
        var col = BlockPos.containing(p);
        if (!l.hasChunkAt(col)) return false;
        for (var block:l.getChunkAt(col).getBlockEntities().values()) {
            if (!(block instanceof BeaconBlockEntity beacon) || beacon.isRemoved()) continue;
            var pos = beacon.getBlockPos();
            if (pos.getX()==col.getX() && pos.getZ()==col.getZ() && pos.getY()<col.getY()
                    && !beacon.getBeamSections().isEmpty()) return true;
        }
        return false;
    }

    // Use simultaneous closest approach, even if the two drops swap sides in one tick.
    static boolean collide(ServerLevel l, Motion sun, Motion moon) {
        if (sun.delta.lengthSqr()<.64-1e-8 || moon.delta.lengthSqr()<.64-1e-8) return false;
        var d = sun.delta.subtract(moon.delta);
        var r = sun.start.subtract(moon.start);
        double t = d.lengthSqr()<1e-12?0:Math.clamp(-r.dot(d)/d.lengthSqr(),0,1);
        var a = sun.at(t);
        var b = moon.at(t);
        if (a.distanceToSqr(b)>1) return false;
        var mid = a.lerp(b,.5);
        if (!beam(l,mid)) return false;
        if (sun.delta.add(moon.delta).lengthSqr()>.0625) {
            Vec3 axis = d.lengthSqr()<1e-10 ? new Vec3(1,0,0) : d.normalize();
            sun.item.setDeltaMovement(axis.scale(-1.5));
            moon.item.setDeltaMovement(axis.scale(1.5));
            sun.item.hasImpulse = moon.item.hasImpulse = true;
            for (var e:l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(mid,mid).inflate(6), e-> e.isPushable() && !e.isSpectator())) {
                var out = e.position().subtract(mid);
                if (out.length()<6) {
                    var v = out.normalize().scale(2*(1-out.length()/6));
                    e.push(v.x,Math.max(.3,v.y),v.z);
                    e.hurtMarked=true;
                }
            }
            burst(l,mid,ParticleTypes.GUST,10);
            sound(l,mid,SoundEvents.GENERIC_EXPLODE.value(),1.35f);
        } else {
            // Reuse the surviving drop so a save during the visual pause has exactly one result.
            var moonOwner = moon.item.getOwner();
            moon.item.discard();
            var stone = sun.item;
            stone.setItem(STONE.toStack());
            OpusStep.fused(stone,stone.getOwner(),moonOwner);
            stone.setPos(mid); stone.setDeltaMovement(Vec3.ZERO); stone.hasImpulse=true;
            stone.setNoGravity(true); stone.setPickUpDelay(12);
            stone.getPersistentData().putLong(FUSION,l.getGameTime()+12);
            burst(l,mid,ParticleTypes.FLASH,1);
            burst(l,mid,ParticleTypes.ENCHANT,60);
            sound(l,mid,SoundEvents.BEACON_POWER_SELECT,.68f);
        }
        return true;
    }
}
