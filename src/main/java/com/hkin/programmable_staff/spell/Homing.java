package com.hkin.programmable_staff.spell;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;

import java.util.UUID;

/** Each split shot owns its lock. Trigger payloads inherit the lock of their carrier. */
public final class Homing {
    private Homing() {}

    private static final String RANGE = "programmable_staff:homing_range";
    private static final String TARGET = "programmable_staff:homing_target";
    private static final String LIMIT = "programmable_staff:homing_limit";

    static void attach(Entity shot, int range, UUID target, double limit) {
        if (range > 0) {
            shot.addTag(StaffCasting.TAG_HOMING);
            shot.getPersistentData().putInt(RANGE, range);
        }
        // A non-homing carrier can still have a homing payload.
        if (target != null) {
            shot.getPersistentData().putUUID(TARGET, target);
            shot.getPersistentData().putDouble(LIMIT, Math.max(range, limit));
        }
    }

    static int range(Entity shot) { return shot.getPersistentData().getInt(RANGE); }
    static double lockRange(Entity shot) { return shot.getPersistentData().getDouble(LIMIT); }
    static UUID target(Entity shot) {
        var data = shot.getPersistentData();
        return data.hasUUID(TARGET) ? data.getUUID(TARGET) : null;
    }

    public static LivingEntity acquire(Entity shot) {
        int radius = range(shot);
        if (radius <= 0 || !(shot.level() instanceof ServerLevel level)) return null;
        var owner = shot instanceof TraceableEntity trace ? trace.getOwner() : null;
        var data = shot.getPersistentData();
        UUID selected = target(shot);
        if (selected != null) {
            if (level.getEntity(selected) instanceof LivingEntity locked && valid(locked, owner)) {
                double distance = shot.position().distanceToSqr(StaffTargeting.targetPoint(locked));
                double limit = lockRange(shot);
                if (distance <= (double) radius * radius) {
                    if (limit != radius) data.putDouble(LIMIT, radius);
                    return locked;
                }
                // Farsight reserves the distant target. Steering only starts in homing range.
                if (distance <= limit * limit) return null;
            }
            data.remove(TARGET);
            data.remove(LIMIT);
        }

        // Only search when unlocked. Use the actual sphere, not the corners of its bounding box.
        LivingEntity closest = null;
        double best = (double) radius * radius;
        for (var candidate : level.getEntitiesOfClass(LivingEntity.class, shot.getBoundingBox().inflate(radius))) {
            if (!valid(candidate, owner)) continue;
            double distance = shot.position().distanceToSqr(StaffTargeting.targetPoint(candidate));
            if (distance > best) continue;
            closest = candidate;
            best = distance;
        }
        if (closest != null) {
            data.putUUID(TARGET, closest.getUUID());
            data.putDouble(LIMIT, radius);
        }
        return closest;
    }

    static boolean valid(LivingEntity candidate, Entity owner) {
        return candidate != owner && candidate.isAlive() && !candidate.isSpectator() && candidate.isPickable()
                && (owner == null || !owner.isAlliedTo(candidate));
    }
}
