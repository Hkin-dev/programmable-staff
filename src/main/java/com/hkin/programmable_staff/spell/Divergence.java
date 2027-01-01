package com.hkin.programmable_staff.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Sample the previous tick's local swarm once per cell. A thousand coincident shots
 * must not each enumerate the other 999 entities. No world or entity references in cells. */
final class Divergence {
    private static final Map<Level, Divergence> FIELDS = new WeakHashMap<>();
    private Map<Long, Cell> read = new HashMap<>(), write = new HashMap<>();
    private long tick = Long.MIN_VALUE;

    private static class Cell {
        double x, y, z;
        int count;
        void add(Vec3 v) { x += v.x; y += v.y; z += v.z; count++; }
    }

    static Vec3 steer(Entity e, Vec3 v) {
        var field = FIELDS.computeIfAbsent(e.level(), ignored -> new Divergence());
        long now = e.level().getGameTime();
        if (field.tick != now) {
            var swap = field.read;
            field.read = field.write;
            field.write = swap;
            swap.clear();
            if (now != field.tick + 1) field.read.clear();
            field.tick = now;
        }
        Vec3 p = e.position();
        int x = Mth.floor(p.x / 3), y = Mth.floor(p.y / 3), z = Mth.floor(p.z / 3);
        field.write.computeIfAbsent(BlockPos.asLong(x,y,z), ignored -> new Cell()).add(p);
        Vec3 center = Vec3.ZERO;
        int count = 0;
        for (int i = x-1; i <= x+1; i++) for (int j = y-1; j <= y+1; j++) for (int k = z-1; k <= z+1; k++) {
            var cell = field.read.get(BlockPos.asLong(i,j,k));
            if (cell == null) continue;
            count += cell.count;
            center = center.add(cell.x, cell.y, cell.z);
        }
        if (count < 2) return v;
        Vec3 axis = v.normalize();
        Vec3 away = p.subtract(center.scale(1.0 / count));
        away = away.subtract(axis.scale(axis.dot(away)));
        if (away.lengthSqr() < .0001) {
            double phase = e.getId() * 2.399963;
            away = axis.cross(new Vec3(Math.cos(phase), Math.sin(phase), .5));
        }
        double strength = FlightRune.has(e, FlightRune.HEAVY) ? .02 : .08;
        return axis.add(away.normalize().scale(strength*TrueNames.param(e,"divergence",100)/100.)).normalize().scale(v.length());
    }
}
