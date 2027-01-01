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
    private StaffTargeting() {
    }

    public static TargetingProfile resolveProfile(StaffData data) {
        return resolveProfile(data.runes());
    }

    public static TargetingProfile resolveProfile(List<ResourceLocation> runes) {
        return resolveProfile(runes,net.minecraft.world.item.ItemStack.EMPTY);
    }

    public static TargetingProfile resolveProfile(List<ResourceLocation> runes, net.minecraft.world.item.ItemStack stack) {
        var settings = TrueNames.edits(stack);
        int slot = 0;
        ModifierRule.Target range = null;
        ModifierRule.Target wide = null;
        for (var id : runes) {
            var name = TrueNames.at(settings,slot++);
            if (!TrueNames.enabled(name)) continue;
            var rule = com.hkin.programmable_staff.item.ModifierRuneItem.ruleOf(id);
            if (rule == null || rule.target() == null) continue;
            var target = rule.target();
            if (name != null) target = new ModifierRule.Target(target.level(),TrueNames.get(name,"targetRange",target.range()),
                    TrueNames.get(name,"cone",target.angle()),TrueNames.get(name,"targets",target.count()));
            if (target.range() > 0 && (range == null || target.level() > range.level())) range = target;
            if (target.count() > 0 && (wide == null || target.level() > wide.level())) wide = target;
        }
        return new TargetingProfile(range != null || wide != null, range == null ? BASE_CAST_RANGE : range.range(),
                wide == null ? BASE_ASSIST_ANGLE_DEGREES : wide.angle(), wide == null ? 1 : wide.count(),
                range == null ? 0 : range.level(), wide == null ? 0 : wide.level());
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

    public record TargetingProfile(boolean enabled, double castRange, double angleDegrees, int maxTargets,
                                   int farsightLevel, int widePerceptionLevel) {
    }

    public record Aim(java.util.UUID target, Vec3 direction) {}

    public record TargetSelection(TargetingProfile profile, List<LivingEntity> targets) {
        public TargetSelection {
            targets = List.copyOf(targets);
        }

        public List<Aim> aims(LivingEntity caster) {
            Vec3 origin = caster.getEyePosition(1.0F);
            return targets.stream()
                    .map(target -> new Aim(target.getUUID(), targetPoint(target).subtract(origin).normalize()))
                    .filter(aim -> aim.direction().lengthSqr() >= 1.0E-6D)
                    .toList();
        }
    }

    private record TargetCandidate(LivingEntity entity, boolean directRayHit, double dot, double distance) {
    }
}
