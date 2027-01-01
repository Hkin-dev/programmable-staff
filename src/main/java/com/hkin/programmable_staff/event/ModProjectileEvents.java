package com.hkin.programmable_staff.event;

import static com.hkin.programmable_staff.spell.TrueNames.param;
import com.hkin.programmable_staff.alchemy.MagnumOpus;

import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.spell.BlackHole;
import com.hkin.programmable_staff.spell.SolarBodies;
import com.hkin.programmable_staff.spell.BlastMining;
import com.hkin.programmable_staff.spell.FlightRune;
import com.hkin.programmable_staff.spell.Homing;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.SpellProgress;
import com.hkin.programmable_staff.spell.SpellDamage;
import com.hkin.programmable_staff.spell.SpellGuard;
import com.hkin.programmable_staff.spell.StaffTargeting;
import com.hkin.programmable_staff.spell.SpellVfx;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import com.hkin.programmable_staff.spell.VirtualFlight;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
    private ModProjectileEvents() {
    }

    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity instanceof Projectile || entity instanceof PrimedTnt) {
            if (entity.level().isClientSide()) {
                if (FlightRune.hidden(entity)) event.setCanceled(true);
                return;
            }
            if (FlightRune.active(entity)) FlightRune.before(entity);
        }
        if (!(entity instanceof PrimedTnt tnt)) {
            return;
        }
        if (tnt.getFuse() <= 1) {
            if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE)
                    && !entity.getTags().contains(StaffCasting.TAG_ETERNAL)) {
                StaffCasting.releaseStoredSpell(tnt);
            }
            if (entity.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                finishProjectile(entity);
            } else if (entity.getTags().contains(StaffCasting.TAG_NO_BLAST) || param(entity,"blastPower",4)!=4 || param(entity,"ignite",0)!=0) {
                boolean terrain = !entity.getTags().contains(StaffCasting.TAG_NO_BLAST);
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), param(entity,"blastPower",4),
                        terrain && param(entity,"ignite",0)!=0, terrain ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
                finishProjectile(entity);
            }
            if (entity.isRemoved()) event.setCanceled(true);
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity instanceof LivingEntity living && entity.level() instanceof ServerLevel level) {
            SolarBodies.contact(level, living);
            return;
        }
        if (!(entity instanceof Projectile) && !(entity instanceof PrimedTnt)) {
            return;
        }

        SpellProgress.travel(entity,entity.position());
        if (entity.isRemoved() && (entity instanceof AbstractSpellProjectile || FlightRune.active(entity))) return;
        if (entity.level() instanceof ServerLevel level && (
                com.hkin.programmable_staff.sun.SunAlchemy.lightningContact(level, entity)
                || SolarBodies.collide(level, entity))) {
            finishProjectile(entity);
            return;
        }
        if (entity instanceof Projectile && MagnumOpus.trace(entity,new Vec3(entity.xOld,entity.yOld,entity.zOld),entity.position())) return;
        FlightRune.updateLaunchContact(entity);
        // Primed TNT does not emit ProjectileImpactEvent.
        if (entity instanceof PrimedTnt tnt && tnt.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)
                && !tnt.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED)
                && (tnt.horizontalCollision || tnt.verticalCollision || tnt.onGround()
                || !tnt.level().getEntitiesOfClass(LivingEntity.class, tnt.getBoundingBox(),
                        e -> FlightRune.canTrigger(tnt, e) && e.isAlive() && !e.isSpectator()).isEmpty())) {
            StaffCasting.releaseStoredSpell(tnt);
        }
        if (FlightRune.has(entity,FlightRune.INVISIBLE_SHOT) ? param(entity,"visibleTrail",0)!=0 : !entity.isInvisible())
            SpellVfx.trail(entity);
        applyContinuousModifiers(entity);
        com.hkin.programmable_staff.spell.TrueNames.accelerate(entity);
        applyHoming(entity);
        applyProjectileSpecificBehavior(entity);
        if (FlightRune.active(entity) && !entity.isRemoved()) FlightRune.after(entity);
        applyDelayedTriggers(entity);
    }

    // Snapshot on the projectile, so switching hands after firing cannot change damage.
    public static void onSpellDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        Entity direct = event.getSource().getDirectEntity();
        if (!(direct instanceof Projectile || direct instanceof PrimedTnt)) return;
        if (FlightRune.active(direct)) event.setAmount(event.getAmount() * FlightRune.damageScale(direct));
        if (direct.getTags().isEmpty()) return;
        if (direct.getTags().contains(StaffCasting.TAG_HARMLESS)) {
            event.setCanceled(true);
            return;
        }
        var damage = SpellDamage.read(direct);
        float amount = damage.amount(event.getEntity(), event.getAmount());
        if (amount != event.getAmount()) event.setAmount(amount);
    }

    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide()) {
            return;
        }

        HitResult result = event.getRayTraceResult();
        boolean modified = FlightRune.active(projectile);
        if (modified && FlightRune.attached(projectile)) {
            event.setCanceled(true);
            return;
        }
        if (projectile.getTags().contains(StaffCasting.TAG_PHASING) && result.getType() == HitResult.Type.BLOCK) {
            int max = param(projectile,"phaseLimit",0);
            if (max>0 && increment(projectile,"ps_passes")>=max) projectile.removeTag(StaffCasting.TAG_PHASING);
            SpellProgress.phase(projectile);
            SpellVfx.phasePass(projectile, result);
            event.setCanceled(true);
            return;
        }

        if (projectile instanceof ElementalProjectile well && well.isBlackHole()) {
            // The swept volume handles block contact, including a block eaten before
            // the vanilla centre ray ever reaches it. Do not repeat effects on a held mob.
            event.setCanceled(true);
            if (!(result instanceof EntityHitResult hit) || !well.firstWellContact(hit.getEntity())) return;
        }
        if (MagnumOpus.trace(projectile,projectile.position(),result.getLocation())) {
            event.setCanceled(true);
            return;
        }
        MagnumOpus.heat(projectile,result);
        if (modified && result instanceof net.minecraft.world.phys.BlockHitResult block
                && result.getType() == HitResult.Type.BLOCK) BlastMining.impact(projectile, block.getBlockPos());
        SpellProgress.travel(projectile,result.getLocation());
        SpellVfx.impact(projectile, result);
        if (projectile instanceof com.hkin.programmable_staff.entity.MagicBoltProjectile bolt
                && bolt.isSummonVariant() && result.getType() != HitResult.Type.MISS) {
            StaffCasting.summonOnImpact(projectile, result);
        }
        if (modified && FlightRune.impact(projectile, result)) event.setCanceled(true);

        if (projectile.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)
                && param(projectile,result.getType()==HitResult.Type.ENTITY ? "collisionMob" : "collisionWall",1)!=0
                && (param(projectile,"contacts",1)==1 || increment(projectile,"ps_contacts")>=param(projectile,"contacts",1))) {
            boolean repeat = projectile.getTags().contains(StaffCasting.TAG_PIERCING) && param(projectile,"contactLoop",1)!=0;
            if (projectile instanceof ElementalProjectile) {
                StaffCasting.releaseStoredSpell(projectile, repeat, result.getLocation());
            } else {
                StaffCasting.releaseStoredSpell(projectile, repeat);
            }
        }

        if (result instanceof EntityHitResult hit) {
            LivingEntity living = StaffCasting.resolveLivingHit(hit.getEntity());
            if (living == null) {
                return;
            }
            boolean guarded = SpellGuard.blocksHarm(projectile, living);
            SpellProgress.hit(projectile,living);
            if (projectile instanceof ElementalProjectile well && well.isBlackHole()
                    && projectile.level() instanceof ServerLevel level) {
                BlackHole.contact(level, well, living);
            }
            if (!guarded && projectile.getTags().contains(StaffCasting.TAG_REFINE)) {
                StaffCasting.refine(living,param(projectile,"xpRate",2),param(projectile,"keepLoot",0));
            }
            if (!guarded && !SpellGuard.isolated(projectile) && projectile.getTags().contains(StaffCasting.TAG_DELEGATE)) {
                StaffCasting.casterUuid(projectile).ifPresent(uuid -> living.addTag(StaffCasting.TAG_DELEGATE_KILL_PREFIX + uuid));
            }
            if (!guarded && projectile.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)) {
                living.invulnerableTime = 0;
            }
            // Vanilla accepts another full hit in the second half of the hurt timer.
            boolean protectedByInvulnerableFrame = living.invulnerableTime > 10;
            if (!guarded && !protectedByInvulnerableFrame && !projectile.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                int knock = param(projectile,"knockArrow",0);
                if (knock > 0) {
                    Vec3 dir = projectile.getDeltaMovement().normalize();
                    living.knockback(knock * .5, -dir.x, -dir.z);
                }
                if (modified) FlightRune.stickyContact(projectile, living);
                int extraDamage = StaffCasting.intTagValue(projectile, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, 0);
                // The core has its own damage clock. The stored damage belongs to the implosion.
                if (extraDamage > 0 && !(projectile instanceof ElementalProjectile shot && shot.isBlackHole())) {
                    Entity owner = projectile instanceof TraceableEntity traceable ? traceable.getOwner() : projectile;
                    living.hurt(projectile.level().damageSources().indirectMagic(projectile, owner), extraDamage);
                    if (!guarded && projectile.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)) {
                        living.invulnerableTime = 0;
                    }
                }
                if (projectile instanceof ElementalProjectile shot && shot.isIce() && canChill(shot, living)) {
                    int chill = param(shot,"chill",1);
                    if (chill > 0) living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            param(shot,"chillTime",40),chill-1), shot.getOwner());
                }
            }
            if (!protectedByInvulnerableFrame) {
                StaffCasting.applyHitEffectsFromTags(projectile, living);
            }
            if (projectile.getTags().contains(StaffCasting.TAG_LIGHTNING_RING) && projectile.level() instanceof ServerLevel serverLevel
                    && (param(projectile,"boltChance",100)>=100 || serverLevel.random.nextInt(100)<param(projectile,"boltChance",100))) {
                StaffCasting.summonLightning(serverLevel, hit.getLocation(), SpellGuard.protectedCaster(projectile));
            }
            if (projectile.getTags().contains(StaffCasting.TAG_PIERCING)
                    || (projectile instanceof AbstractSpellProjectile spell
                        && com.hkin.programmable_staff.spell.SpellEnchantments.passThrough(spell))) {
                event.setCanceled(true);
                int max = param(projectile,"pierceLimit",0);
                if (max>0 && increment(projectile,"ps_pierces")>=max) projectile.removeTag(StaffCasting.TAG_PIERCING);
                if (projectile instanceof AbstractSpellProjectile spell && spell.usesDirectContact()) spell.pierce(hit.getEntity());
                if (projectile instanceof AbstractArrow arrow) {
                    arrow.setNoPhysics(true);
                }
            }
        }
    }

    private static boolean canChill(ElementalProjectile shot, LivingEntity target) {
        if (!(target instanceof Player victim)) return true;
        if (victim == shot.getOwner()) return true;
        return !(shot.getOwner() instanceof Player owner) || owner.canHarmPlayer(victim);
    }

    private static int increment(Entity shot, String key) {
        var data = shot.getPersistentData();
        int value = data.getInt(key)+1;
        data.putInt(key,value);
        return value;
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
            double keep = param(entity,"hoverDrag",85)/100.;
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(keep,0,keep).add(0,param(entity,"hoverLift",3)/100.,0));
        }
    }

    private static void applyHoming(Entity entity) {
        if (!entity.getTags().contains(StaffCasting.TAG_HOMING)) return;

        if (entity instanceof AbstractSpellProjectile spell && spell.crossingTarget()) {
            // Finish the pass before turning. Restore the homing speed floor on
            // old shots slowed almost to rest by air drag.
            Vec3 velocity = spell.getDeltaMovement();
            if (velocity.lengthSqr() < .25 * .25) {
                Vec3 forward = velocity.lengthSqr() < 1e-8 ? spell.getLookAngle() : velocity.normalize();
                spell.setDeltaMovement(forward.scale(.25));
                spell.hasImpulse = true;
            }
            return;
        }

        LivingEntity target = Homing.acquire(entity);
        if (target == null) {
            return;
        }

        Vec3 direction = StaffTargeting.targetPoint(target).subtract(entity.position()).normalize();
        double speed = Math.max(0.25D, entity.getDeltaMovement().length());
        // Tracking runes now correct the trajectory itself instead of applying
        // a weak sideways pull. This keeps the projectile nose and travel
        // direction visibly aligned with the currently acquired target.
        SpellProgress.turn(entity,target,direction);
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
            if (entity instanceof ElementalProjectile shot && shot.isBlackHole() && entity.level() instanceof ServerLevel server) {
                BlackHole.collapse(server, shot, shot.position());
            }
            if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE)) {
                StaffCasting.releaseStoredSpell(entity);
            }
            if (FlightRune.attached(entity) && entity instanceof net.minecraft.world.entity.projectile.LargeFireball
                    && !entity.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), param(entity,"blastPower",2), false,
                        entity.getTags().contains(StaffCasting.TAG_NO_BLAST) ? Level.ExplosionInteraction.NONE : Level.ExplosionInteraction.MOB);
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
        if (entity instanceof ElementalProjectile shot && shot.isBlackHole() && entity.level() instanceof ServerLevel server) {
            BlackHole.attract(server, shot);
        }
        if (entity.getTags().contains(StaffCasting.TAG_SAW_BLADE)) {
            entity.setYRot(entity.getYRot() + param(entity,"spin",45));
            entity.setXRot(entity.getXRot() + param(entity,"spin",45));
            int speedDamage = Math.max(param(entity,"sawMin",1), (int) Math.round(entity.getDeltaMovement().length() * param(entity,"sawFactor",20)/10.));
            entity.removeTag(StaffCasting.TAG_EXTRA_DAMAGE_PREFIX + StaffCasting.intTagValue(entity, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, 0));
            entity.addTag(StaffCasting.TAG_EXTRA_DAMAGE_PREFIX + speedDamage);
        }
        if (entity.getTags().contains(StaffCasting.TAG_PROXIMITY_EXPLODE) && !FlightRune.has(entity, FlightRune.ADHESIVE)) {
            LivingEntity target = param(entity,"near",25)==0 ? null : findTarget(entity, param(entity,"near",25)/10.);
            if (target != null) {
                if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION) && !entity.isRemoved() && param(entity,"collisionMob",1)!=0) {
                    StaffCasting.releaseStoredSpell(entity);
                }
                if (entity.getTags().contains(StaffCasting.TAG_HARMLESS)) {
                    finishProjectile(entity);
                    return;
                }
                boolean affectBlocks = !entity.getTags().contains(StaffCasting.TAG_NO_BLAST);
                Level.ExplosionInteraction interaction = affectBlocks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE;
                entity.level().explode(entity, entity.getX(), entity.getY(), entity.getZ(), param(entity,"blastPower",2), affectBlocks && param(entity,"ignite",0)!=0, interaction);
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
        Vec3 origin = projectile.position();
        List<TargetCandidate> candidates = projectile.level().getEntities(projectile, projectile.getBoundingBox().inflate(range),
                        entity -> entity.isAlive() && !entity.isSpectator())
                .stream()
                .map(StaffCasting::resolveLivingHit)
                .filter(entity -> entity != null && FlightRune.canTrigger(projectile, entity))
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
            if (!event.getEntity().getPersistentData().getBoolean("ps_keep")) event.getDrops().clear();
            return;
        }
        SurvivalSummons.addRuneDrop(event);
        delegateKillOwner(event.getEntity()).ifPresent(player -> {
            for (ItemEntity drop : event.getDrops()) {
                ItemStack stack = drop.getItem();
                if (!stack.isEmpty() && player.getInventory().add(stack)) {
                    StaffProgress.pickup(player,drop);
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
            var data = event.getEntity().getPersistentData();
            event.setDroppedExperience(event.getDroppedExperience() * (data.contains("ps_xp") ? data.getInt("ps_xp") : 2));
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
            owner(entity).ifPresent(owner -> VirtualFlight.teleport(entity, owner));
        }
        entity.discard();
    }

    private static void applyDelegate(Entity entity) {
        if (SpellGuard.isolated(entity) || !entity.getTags().contains(StaffCasting.TAG_DELEGATE)) {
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
            if (MagnumOpus.retrieve(player,item)) continue;
            ItemStack stack = item.getItem();
            if (player.getInventory().add(stack)) {
                StaffProgress.give(player,"collect");
                StaffProgress.pickup(player,item);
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
        if (entity.getTags().contains(StaffCasting.TAG_REPEL) && distance < param(entity,"repelRadius",10)) {
            Vec3 push = fromCaster.normalize().scale((param(entity,"repelRadius",10) - distance) * param(entity,"repelForce",8)/100.);
            entity.setDeltaMovement(entity.getDeltaMovement().add(push));
        }
        if (entity.getTags().contains(StaffCasting.TAG_ORBIT) && !FlightRune.attached(entity)
                && !FlightRune.has(entity, FlightRune.STATIONARY)) {
            double orbitRange = Math.max(0.5D, StaffCasting.intTagValue(entity, StaffCasting.TAG_ORBIT_RANGE_PREFIX, 50));
            Vec3 direction = fromCaster.normalize();
            Vec3 boundary = caster.position().add(direction.scale(orbitRange));
            entity.teleportTo(boundary.x, boundary.y, boundary.z);
            Vec3 movement = entity.getDeltaMovement();
            Vec3 tangential = movement.subtract(direction.scale(movement.dot(direction)));
            entity.setDeltaMovement(tangential);
            SpellProgress.orbit(entity,caster,tangential);
        }
    }

    private static void applyMagicEater(Entity entity) {
        if (!entity.getTags().contains(StaffCasting.TAG_MAGIC_EATER)) {
            return;
        }
        for (Entity other : entity.level().getEntities(entity, entity.getBoundingBox().inflate(param(entity,"eatRadius",4)),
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
