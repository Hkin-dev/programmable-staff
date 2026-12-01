package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shared, server-authoritative staff targeting. Target acquisition is disabled
 * unless the staff contains a farsight or wide-perception rune.
 */
public final class StaffTargeting {
    public static final double BASE_CAST_RANGE = 20.0D;
    public static final double BASE_ASSIST_ANGLE_DEGREES = 8.0D;
    private static final int MAX_RUNE_LEVEL = 5;
    private static final double[] FARSIGHT_RANGES = {0.0D, 32.0D, 40.0D, 48.0D, 60.0D, 72.0D};
    private static final double[] WIDE_ANGLES = {0.0D, 12.0D, 16.0D, 20.0D, 25.0D, 30.0D};
    private static final int[] WIDE_TARGET_COUNTS = {0, 2, 3, 4, 6, 8};

    private StaffTargeting() {
    }

    public static TargetingProfile resolveProfile(StaffData data) {
        return resolveProfile(data.runes());
    }

    public static TargetingProfile resolveProfile(List<ResourceLocation> runes) {
        int farsightLevel = highestLevel(runes, "rune_farsight_");
        int wideLevel = highestLevel(runes, "rune_wide_perception_");
        boolean enabled = farsightLevel > 0 || wideLevel > 0;
        double range = farsightLevel > 0 ? FARSIGHT_RANGES[farsightLevel] : BASE_CAST_RANGE;
        double angle = wideLevel > 0 ? WIDE_ANGLES[wideLevel] : BASE_ASSIST_ANGLE_DEGREES;
        int targetCount = wideLevel > 0 ? WIDE_TARGET_COUNTS[wideLevel] : 1;
        return new TargetingProfile(enabled, range, angle, targetCount, farsightLevel, wideLevel);
    }

    public static TargetSelection selectTargets(LivingEntity caster, StaffData data, Vec3 view) {
        TargetingProfile profile = resolveProfile(data);
        return new TargetSelection(profile, findAssistedTargets(caster, profile, view));
    }

    public static List<LivingEntity> findAssistedTargets(LivingEntity caster, TargetingProfile profile, Vec3 view) {
        if (!profile.enabled() || view.lengthSqr() < 1.0E-6D) {
            return List.of();
        }

        Vec3 origin = caster.getEyePosition(1.0F);
        Vec3 direction = view.normalize();
        Vec3 rayEnd = origin.add(direction.scale(profile.castRange()));
        double coneRadius = Math.tan(Math.toRadians(profile.angleDegrees())) * profile.castRange();
        AABB search = new AABB(origin, rayEnd).inflate(Math.max(2.0D, coneRadius + 2.0D));
        double assistDot = Math.cos(Math.toRadians(profile.angleDegrees()));
        List<TargetCandidate> candidates = new ArrayList<>();

        for (LivingEntity candidate : caster.level().getEntitiesOfClass(
                LivingEntity.class,
                search,
                entity -> entity != caster && entity.isAlive() && !entity.isSpectator() && entity.isPickable())) {
            Vec3 target = targetPoint(candidate);
            Vec3 offset = target.subtract(origin);
            double distance = offset.length();
            if (distance <= 1.0E-4D || distance > profile.castRange()) {
                continue;
            }

            double dot = direction.dot(offset.scale(1.0D / distance));
            boolean directRayHit = candidate.getBoundingBox().inflate(0.15D).clip(origin, rayEnd).isPresent();
            if (!directRayHit && dot < assistDot) {
                continue;
            }
            if (!caster.hasLineOfSight(candidate)) {
                continue;
            }
            candidates.add(new TargetCandidate(candidate, directRayHit, dot, distance));
        }

        candidates.sort(Comparator
                .comparing(TargetCandidate::directRayHit).reversed()
                .thenComparing(Comparator.comparingDouble(TargetCandidate::dot).reversed())
                .thenComparingDouble(TargetCandidate::distance));

        return candidates.stream()
                .limit(profile.maxTargets())
                .map(TargetCandidate::entity)
                .toList();
    }

    public static BlockHitResult findBlockTarget(LivingEntity caster, TargetingProfile profile) {
        Vec3 origin = caster.getEyePosition(1.0F);
        Vec3 end = origin.add(caster.getViewVector(1.0F).scale(profile.castRange()));
        return caster.level().clip(new ClipContext(
                origin,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                caster));
    }

    public static Vec3 targetPoint(LivingEntity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D);
    }

    private static int highestLevel(List<ResourceLocation> runes, String prefix) {
        int highest = 0;
        for (ResourceLocation rune : runes) {
            String path = rune.getPath();
            if (!path.startsWith(prefix)) {
                continue;
            }
            try {
                int level = Integer.parseInt(path.substring(prefix.length()));
                highest = Math.max(highest, Math.min(MAX_RUNE_LEVEL, level));
            } catch (NumberFormatException ignored) {
                // Unknown variants do not silently enable target acquisition.
            }
        }
        return highest;
    }

    public record TargetingProfile(boolean enabled, double castRange, double angleDegrees, int maxTargets,
                                   int farsightLevel, int widePerceptionLevel) {
    }

    public record TargetSelection(TargetingProfile profile, List<LivingEntity> targets) {
        public TargetSelection {
            targets = List.copyOf(targets);
        }

        public List<Vec3> directions(LivingEntity caster) {
            Vec3 origin = caster.getEyePosition(1.0F);
            return targets.stream()
                    .map(target -> targetPoint(target).subtract(origin))
                    .filter(direction -> direction.lengthSqr() >= 1.0E-6D)
                    .map(Vec3::normalize)
                    .toList();
        }
    }

    private record TargetCandidate(LivingEntity entity, boolean directRayHit, double dot, double distance) {
    }
}
