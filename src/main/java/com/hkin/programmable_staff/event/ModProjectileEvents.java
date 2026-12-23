package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.StaffTargeting;
import com.hkin.programmable_staff.spell.SpellVfx;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Optional;
import java.util.UUID;
import java.util.Comparator;
import java.util.List;

public final class ModProjectileEvents {
    private static final TicketType<UUID> WORLD_HEART_TICKET =
            TicketType.create("programmable_staff_world_heart", Comparator.<UUID>naturalOrder(), 30);

    private ModProjectileEvents() {
    }

    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide() || !(entity instanceof PrimedTnt tnt)) {
            return;
        }
        if (tnt.getFuse() <= 1) {
            if (entity.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                finishProjectile(entity);
            } else if (entity.getTags().contains(StaffCasting.TAG_NO_BLAST)) {
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), 4.0F, false, Level.ExplosionInteraction.NONE);
                finishProjectile(entity);
            }
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        if (!(entity instanceof Projectile) && !(entity instanceof PrimedTnt)) {
            return;
        }

        SpellVfx.trail(entity);
        applyContinuousModifiers(entity);
        applyHoming(entity);
        applyProjectileSpecificBehavior(entity);
        applyWorldHeart(entity);
        applyDelayedTriggers(entity);
    }

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide()) {
            return;
        }

        HitResult result = event.getRayTraceResult();
        if (projectile.getTags().contains(StaffCasting.TAG_PHASING) && result.getType() == HitResult.Type.BLOCK) {
            SpellVfx.phasePass(projectile, result);
            event.setCanceled(true);
            return;
        }

        SpellVfx.impact(projectile, result);

        if (projectile.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)) {
            StaffCasting.releaseStoredSpell(projectile, projectile.getTags().contains(StaffCasting.TAG_PIERCING));
        }

        if (result instanceof EntityHitResult hit) {
            LivingEntity living = StaffCasting.resolveLivingHit(hit.getEntity());
            if (living == null) {
                return;
            }
            if (projectile.getTags().contains(StaffCasting.TAG_REFINE)) {
                living.addTag(StaffCasting.TAG_REFINED_TARGET);
            }
            if (projectile.getTags().contains(StaffCasting.TAG_DELEGATE)) {
                StaffCasting.casterUuid(projectile).ifPresent(uuid -> living.addTag(StaffCasting.TAG_DELEGATE_KILL_PREFIX + uuid));
            }
            if (projectile.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)) {
                living.invulnerableTime = 0;
            }
            boolean protectedByInvulnerableFrame = living.invulnerableTime > 0 && !projectile.getTags().contains(StaffCasting.TAG_TRUE_STRIKE);
            if (!protectedByInvulnerableFrame && !projectile.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                int extraDamage = StaffCasting.intTagValue(projectile, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, 0);
                if (extraDamage > 0) {
                    Entity owner = projectile instanceof TraceableEntity traceable ? traceable.getOwner() : projectile;
                    living.hurt(projectile.level().damageSources().indirectMagic(projectile, owner), extraDamage);
                    if (projectile.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)) {
                        living.invulnerableTime = 0;
                    }
                }
            }
            if (!protectedByInvulnerableFrame) {
                StaffCasting.applyHitEffectsFromTags(projectile, living);
            }
            if (projectile.getTags().contains(StaffCasting.TAG_LIGHTNING_RING) && projectile.level() instanceof ServerLevel serverLevel) {
                StaffCasting.summonLightning(serverLevel, hit.getLocation());
            }
            StaffCasting.spawnTaggedEntitiesFromTags(projectile, hit.getLocation());
            if (projectile.getTags().contains(StaffCasting.TAG_PIERCING)) {
                event.setCanceled(true);
                if (projectile instanceof AbstractArrow arrow) {
                    arrow.setNoPhysics(true);
                }
            }
        }
    }

    private static void applyContinuousModifiers(Entity entity) {
        if (entity.getTags().contains(StaffCasting.TAG_NO_GRAVITY)) {
            entity.setNoGravity(true);
        }
        if (entity.getTags().contains(StaffCasting.TAG_GRAVITY)) {
            entity.setNoGravity(false);
            entity.setDeltaMovement(entity.getDeltaMovement().add(0.0D, -0.02D, 0.0D));
        }
        if (entity.getTags().contains(StaffCasting.TAG_PHASING)) {
            entity.noPhysics = entity instanceof PrimedTnt;
        }
        if (entity.getTags().contains(StaffCasting.TAG_HOVER) && entity.onGround()) {
            entity.setNoGravity(true);
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.85D, 0.0D, 0.85D).add(0.0D, 0.03D, 0.0D));
        }
        if (entity instanceof PrimedTnt tnt && tnt.getFuse() <= 1) {
            if (entity.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                finishProjectile(entity);
            } else if (entity.getTags().contains(StaffCasting.TAG_NO_BLAST)) {
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), 4.0F, false, Level.ExplosionInteraction.NONE);
                finishProjectile(entity);
            }
        }
    }

    private static void applyHoming(Entity entity) {
        boolean homing = entity.getTags().contains(StaffCasting.TAG_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_SHORT_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_ACCELERATE_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_BLINK_HOMING);
        if (!homing) {
            return;
        }

        boolean shortHoming = entity.getTags().contains(StaffCasting.TAG_SHORT_HOMING);
        boolean blinkHoming = entity.getTags().contains(StaffCasting.TAG_BLINK_HOMING);
        double targetRange = shortHoming ? 6.0D : blinkHoming ? 18.0D : 12.0D;
        LivingEntity target = findTarget(entity, targetRange);
        if (target == null) {
            return;
        }

        Vec3 direction = StaffTargeting.targetPoint(target).subtract(entity.position()).normalize();
        double speed = Math.max(0.25D, entity.getDeltaMovement().length());
        if (entity.getTags().contains(StaffCasting.TAG_ACCELERATE_HOMING)) {
            speed = Math.min(speed + 0.04D, 4.0D);
        }

        // Tracking runes now correct the trajectory itself instead of applying
        // a weak sideways pull. This keeps the projectile nose and travel
        // direction visibly aligned with the currently acquired target.
        entity.setDeltaMovement(direction.scale(speed));
        faceMovement(entity, direction);
    }

    private static void faceMovement(Entity entity, Vec3 direction) {
        double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
        float yaw = (float) (Mth.atan2(direction.x, direction.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(direction.y, horizontal) * Mth.RAD_TO_DEG);
        entity.setYRot(yaw);
        entity.setXRot(pitch);
        entity.yRotO = yaw;
        entity.xRotO = pitch;
    }

    private static void applyDelayedTriggers(Entity entity) {
        int lifetime = StaffCasting.intTagValue(entity, StaffCasting.TAG_LIFETIME_PREFIX, 0);
        if (lifetime > 0 && entity.tickCount >= lifetime) {
            if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE)) {
                StaffCasting.releaseStoredSpell(entity);
            }
            finishProjectile(entity);
            return;
        }

        int timer = StaffCasting.intTagValue(entity, StaffCasting.TAG_TIMER_PREFIX, 0);
        if (timer > 0 && entity.tickCount >= timer && entity.getTags().contains(StaffCasting.TAG_TRIGGER_TIMER)) {
            StaffCasting.releaseStoredSpell(entity);
            entity.removeTag(StaffCasting.TAG_TRIGGER_TIMER);
        }
    }

    private static void applyProjectileSpecificBehavior(Entity entity) {
        if (entity.getTags().contains(StaffCasting.TAG_SAW_BLADE)) {
            entity.setYRot(entity.getYRot() + 45.0F);
            entity.setXRot(entity.getXRot() + 45.0F);
            int speedDamage = Math.max(1, (int) Math.round(entity.getDeltaMovement().length() * 2.0D));
            entity.removeTag(StaffCasting.TAG_EXTRA_DAMAGE_PREFIX + StaffCasting.intTagValue(entity, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, 0));
            entity.addTag(StaffCasting.TAG_EXTRA_DAMAGE_PREFIX + speedDamage);
        }
        if (entity.getTags().contains(StaffCasting.TAG_PROXIMITY_EXPLODE)) {
            LivingEntity target = findTarget(entity, 2.5D);
            if (target != null) {
                boolean affectBlocks = !entity.getTags().contains(StaffCasting.TAG_NO_BLAST)
                        && !entity.getTags().contains(StaffCasting.TAG_HARMLESS);
                Level.ExplosionInteraction interaction = affectBlocks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE;
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), 2.0F, false, interaction);
                finishProjectile(entity);
            }
        }
        if (shouldRunExpensiveModifier(entity, 2, 0)) {
            applyDelegate(entity);
        }
        applyCasterDistanceRules(entity);
        if (shouldRunExpensiveModifier(entity, 2, 1)) {
            applyMagicEater(entity);
        }
    }

    private static LivingEntity findTarget(Entity projectile, double range) {
        Entity owner = projectile instanceof TraceableEntity traceable ? traceable.getOwner() : null;
        Vec3 origin = projectile.position();
        List<TargetCandidate> candidates = projectile.level().getEntities(projectile, projectile.getBoundingBox().inflate(range),
                        entity -> entity.isAlive() && !entity.isSpectator())
                .stream()
                .map(StaffCasting::resolveLivingHit)
                .filter(entity -> entity != null && entity != owner)
                .distinct()
                .map(entity -> new TargetCandidate(entity, entity.getX(), entity.getY(), entity.getZ()))
                .toList();
        if (candidates.isEmpty()) {
            return null;
        }
        var stream = candidates.size() >= 24 ? candidates.parallelStream() : candidates.stream();
        return stream.min(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(origin)))
                .map(TargetCandidate::entity)
                .orElse(null);
    }

    public static void onLivingDrops(LivingDropsEvent event) {
        if (SurvivalSummons.isProjection(event.getEntity())) {
            event.getDrops().clear();
            return;
        }
        if (event.getEntity().getTags().contains(StaffCasting.TAG_REFINED_TARGET)) {
            event.getDrops().clear();
            return;
        }
        delegateKillOwner(event.getEntity()).ifPresent(player -> {
            for (ItemEntity drop : event.getDrops()) {
                ItemStack stack = drop.getItem();
                if (!stack.isEmpty() && player.getInventory().add(stack)) {
                    drop.discard();
                }
            }
            event.getDrops().removeIf(drop -> !drop.isAlive());
        });
    }

    public static void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        if (SurvivalSummons.isProjection(event.getEntity())) {
            event.setDroppedExperience(0);
            return;
        }
        if (event.getEntity().getTags().contains(StaffCasting.TAG_REFINED_TARGET)) {
            event.setDroppedExperience(event.getDroppedExperience() * 2);
            return;
        }
        delegateKillOwner(event.getEntity()).ifPresent(player -> {
            player.giveExperiencePoints(event.getDroppedExperience());
            event.setDroppedExperience(0);
        });
    }


    private static void finishProjectile(Entity entity) {
        SpellVfx.finish(entity);
        if (entity.getTags().contains(StaffCasting.TAG_TELEPORT)) {
            owner(entity).ifPresent(owner -> owner.teleportTo(entity.getX(), entity.getY(), entity.getZ()));
        }
        entity.discard();
    }

    private static void applyWorldHeart(Entity entity) {
        if (!entity.getTags().contains(StaffCasting.TAG_WORLD_HEART) || !(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (entity.tickCount > 100 || owner(entity).filter(caster -> caster.distanceToSqr(entity) <= 96.0 * 96.0).isEmpty()) {
            return;
        }
        serverLevel.getChunkSource().addRegionTicket(WORLD_HEART_TICKET, entity.chunkPosition(), 1, entity.getUUID());
    }

    private static void applyDelegate(Entity entity) {
        if (!entity.getTags().contains(StaffCasting.TAG_DELEGATE)) {
            return;
        }
        Optional<Player> owner = owner(entity).filter(Player.class::isInstance).map(Player.class::cast);
        if (owner.isEmpty()) {
            return;
        }
        Player player = owner.get();
        double range = StaffCasting.intTagValue(entity, StaffCasting.TAG_DELEGATE_RANGE_PREFIX, 1);
        for (ItemEntity item : entity.level().getEntitiesOfClass(ItemEntity.class, entity.getBoundingBox().inflate(range),
                item -> item.isAlive() && !item.getItem().isEmpty())) {
            ItemStack stack = item.getItem();
            if (player.getInventory().add(stack)) {
                item.discard();
            }
        }
        for (ExperienceOrb orb : entity.level().getEntitiesOfClass(ExperienceOrb.class, entity.getBoundingBox().inflate(range),
                ExperienceOrb::isAlive)) {
            orb.playerTouch(player);
        }
    }

    private static void applyCasterDistanceRules(Entity entity) {
        Optional<LivingEntity> owner = owner(entity);
        if (owner.isEmpty()) {
            return;
        }
        LivingEntity caster = owner.get();
        Vec3 fromCaster = entity.position().subtract(caster.position());
        double distance = fromCaster.length();
        if (distance < 1.0E-4D) {
            return;
        }
        if (entity.getTags().contains(StaffCasting.TAG_REPEL) && distance < 10.0D) {
            Vec3 push = fromCaster.normalize().scale((10.0D - distance) * 0.08D);
            entity.setDeltaMovement(entity.getDeltaMovement().add(push));
        }
        if (entity.getTags().contains(StaffCasting.TAG_ORBIT)) {
            double orbitRange = Math.max(0.5D, StaffCasting.intTagValue(entity, StaffCasting.TAG_ORBIT_RANGE_PREFIX, 50));
            Vec3 direction = fromCaster.normalize();
            Vec3 boundary = caster.position().add(direction.scale(orbitRange));
            entity.teleportTo(boundary.x, boundary.y, boundary.z);
            Vec3 movement = entity.getDeltaMovement();
            Vec3 tangential = movement.subtract(direction.scale(movement.dot(direction)));
            entity.setDeltaMovement(tangential);
        }
    }

    private static void applyMagicEater(Entity entity) {
        if (!entity.getTags().contains(StaffCasting.TAG_MAGIC_EATER)) {
            return;
        }
        for (Entity other : entity.level().getEntities(entity, entity.getBoundingBox().inflate(4.0D),
                other -> other instanceof Projectile || other instanceof PrimedTnt)) {
            if (!other.isAlive()) {
                continue;
            }
            if (other.getTags().contains(StaffCasting.TAG_MAGIC_EATER) && entity.tickCount > other.tickCount) {
                continue;
            }
            other.discard();
            entity.level().addParticle(ParticleTypes.ELECTRIC_SPARK, other.getX(), other.getY(), other.getZ(), 0.0D, 0.0D, 0.0D);
        }
    }

    private static Optional<LivingEntity> owner(Entity entity) {
        Optional<UUID> casterUuid = StaffCasting.casterUuid(entity);
        if (casterUuid.isPresent() && entity.level() instanceof ServerLevel serverLevel) {
            Entity caster = serverLevel.getEntity(casterUuid.get());
            if (caster instanceof LivingEntity living) {
                return Optional.of(living);
            }
            ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(casterUuid.get());
            if (player != null) {
                return Optional.of(player);
            }
        }
        if (entity instanceof TraceableEntity traceable && traceable.getOwner() instanceof LivingEntity living) {
            return Optional.of(living);
        }
        return Optional.empty();
    }

    private static Optional<Player> delegateKillOwner(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        for (String tag : entity.getTags()) {
            if (!tag.startsWith(StaffCasting.TAG_DELEGATE_KILL_PREFIX)) {
                continue;
            }
            try {
                ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(UUID.fromString(tag.substring(StaffCasting.TAG_DELEGATE_KILL_PREFIX.length())));
                return Optional.ofNullable(player);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return Optional.empty();
    }

    private static boolean shouldRunExpensiveModifier(Entity entity, int interval, int salt) {
        return Math.floorMod(entity.tickCount + entity.getId() + salt, interval) == 0;
    }

    private record TargetCandidate(LivingEntity entity, double x, double y, double z) {
        private double distanceToSqr(Vec3 point) {
            double dx = x - point.x;
            double dy = y - point.y;
            double dz = z - point.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
