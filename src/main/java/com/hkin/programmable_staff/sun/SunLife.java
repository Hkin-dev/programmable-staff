package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.spell.SurvivalSummons;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.*;

final class SunLife {
    private SunLife() {}

    static boolean exposed(ServerLevel level, ServerPlayer owner, LivingEntity target) {
        if (!target.isAlive() || target.isSpectator() || target.getType() == EntityType.ARMOR_STAND
                || SurvivalSummons.isProjection(target) || TimeStop.frozen(target)) return false;
        return !(target instanceof Player p) || !p.isCreative() && owner != null
                && (p == owner || level.getServer().isPvpAllowed() && owner.canHarmPlayer(p));
    }

    /** Run before ordinary heat so dropped hearts are never treated as fuel or pushed away. */
    private static void feed(ServerLevel level, SunLedger data, CultivatedStar s) {
        var region = new AABB(s.center, s.center).inflate(s.radius() + 12);
        for (var item : level.getEntitiesOfClass(ItemEntity.class, region, Entity::isAlive)) {
            if (s.phase != CHILD) break;
            SunItems heart = SunItems.heart(item.getItem());
            if (heart == null || s.has(heart) || TimeStop.frozen(item)) continue;
            if (item.getBoundingBox().distanceToSqr(s.center) > s.radius()*s.radius()) {
                tug(item, s.center.subtract(item.position()), .35);
                continue;
            }
            s.join(SunAlchemy.maker(level, item));
            s.elements |= heart.bit;
            s.lastHeart = heart.bit;
            if (item.getItem().getCount() == 1) item.discard();
            else {
                var remainder = item.getItem().copy();
                remainder.shrink(1);
                item.setItem(remainder);
            }
            if ((s.elements & 15) == 15) {
                boolean dark = s.has(SunItems.CORRUPT);
                s.phase = dark ? DARK : SUN;
                s.age = 0;
                data.award(s, dark ? SunStep.DARK : SunStep.SUN);
            }
            SunSignals.birth(level, s);
            data.changed();
        }
    }

    static void tug(Entity entity, Vec3 diff, double amount) {
        Vec3 move = entity.getDeltaMovement().scale(.82).add(diff.normalize().scale(amount));
        entity.setDeltaMovement(move);
        entity.fallDistance = 0;
        entity.hasImpulse = true;
        if (entity instanceof Player) entity.hurtMarked = true;
    }

    // For a moving sphere take the closest point on its swept path rather than sampling just the end.
    static Vec3 closest(Vec3 from, Vec3 to, Vec3 at) {
        var travel = to.subtract(from);
        double d2 = travel.lengthSqr();
        return d2 < 1e-9 ? to : from.add(travel.scale(Math.clamp(at.subtract(from).dot(travel)/d2, 0, 1)));
    }

    static void advance(ServerLevel level, SunLedger data, CultivatedStar s) {
        var owner = SunLedger.builder(level, s);
        if (s.phase == CHILD) feed(level, data, s);
        if (s.chilled == 0) SunTerrain.sweep(level, s, owner, data.activeTerrainStars);
        if (s.phase == DARK && !s.stable && s.wither && s.lava >= CultivatedStar.LAVA
                && s.inSea && level.dimension() == Level.NETHER && s.center.y <= SunTerrain.lavaCeiling(level)
                && s.velocity.lengthSqr() < .0001) {
            s.stable = true;
            s.velocity = Vec3.ZERO;
            data.award(s, SunStep.INFERNO);
            data.checkBalance();
            SunSignals.birth(level, s);
            data.changed();
        }

        boolean pulse = s.age % 5 == 0;
        double r = s.radius();
        double pull = s.stable ? r : s.phase == EGG ? 12 + .12*s.kills :
                s.phase == DARK ? 96 : s.has(SunItems.EARTH) ? 72 : 40;
        double heat = s.stable ? r : s.phase == EGG ? 8 : r + (s.has(SunItems.FIRE) ? 18 : 8);
        boolean active = s.chilled == 0 && !s.stable;
        boolean gust = active && s.has(SunItems.WATER) && s.age % 120 == 0;
        if (gust) SunSignals.ring(level, s.center, r + 5);
        var region = new AABB(s.previous, s.center).inflate(pulse && active ? pull : r + 2);
        if (pulse || s.center.distanceToSqr(s.previous) > .01) {
            for (var e : level.getEntities((Entity)null, region, e -> e.isAlive() && !e.isSpectator())) {
                if (e instanceof LivingEntity living) {
                    if (!exposed(level, owner, living)) continue;
                    var here = closest(s.previous, s.center, e.getBoundingBox().getCenter());
                    double d2 = e.getBoundingBox().distanceToSqr(here);
                    boolean touching = d2 <= r*r;
                    if (touching && s.phase == SUN && e instanceof ServerPlayer p) s.inside.add(p.getUUID());
                    if (active && pulse && d2 <= pull*pull) {
                        var diff = s.center.subtract(e.getBoundingBox().getCenter());
                        double force = (s.phase == DARK ? .48 : .28) * (1 - Math.sqrt(d2) / pull);
                        if (e instanceof Player) force *= .2;
                        tug(e, diff, gust && !touching ? -.88 : force);
                    }
                    if (s.chilled == 0 && (touching || active && pulse && d2 <= heat*heat))
                        burn(level, data, s, living, touching);
                } else if (e instanceof ItemEntity drop && active && pulse && SunItems.heart(drop.getItem()) == null) {
                    if (drop.distanceToSqr(s.center) < pull*pull) tug(drop, s.center.subtract(drop.position()), .16);
                } else if (e instanceof Projectile projectile && active && !TimeStop.frozen(projectile)
                        && projectile.distanceToSqr(s.center) <= pull*pull
                        && StaffCasting.casterUuid(projectile).isEmpty()) {
                    var diff = s.center.subtract(e.position());
                    if (s.phase == DARK && diff.lengthSqr() < r*r) e.discard();
                    else if (s.phase == DARK || s.has(SunItems.AIR))
                        tug(e, diff, s.phase == DARK ? .34 : -.21);
                }
            }
        }
        if (!s.inside.isEmpty()) {
            s.inside.removeIf(id -> {
                var p = level.getPlayerByUUID(id);
                if (p == null || !p.isAlive() || p.isSpectator() || p.isCreative()) return true;
                if (p.getBoundingBox().distanceToSqr(s.center) <= r*r) return false;
                data.award(id, SunStep.WALK);
                return true;
            });
        }
        if (active && owner != null) eject(level, s, owner);
    }

    static final String FLARE = "programmable_staff_solar_flare";

    private static void eject(ServerLevel level, CultivatedStar s, ServerPlayer owner) {
        if (s.age <= 0 || s.center.y > level.getMaxBuildHeight()+64) return;
        boolean fire = s.has(SunItems.FIRE) && s.phase != DARK && s.age % 100 == 0;
        boolean lightning = s.has(SunItems.AIR) && s.age % (s.phase == DARK ? 100 : 180) == 0;
        if (!fire && !lightning) return;
        var rng = level.random;
        double angle = rng.nextDouble() * 2*Math.PI;
        var dir = new Vec3(Math.cos(angle), .25 - rng.nextDouble()*.7, Math.sin(angle)).normalize();
        var p = s.center.add(dir.scale(s.radius()+1));
        if (!level.hasChunkAt(BlockPos.containing(p))) return;
        if (fire) {
            var ball = EntityType.SMALL_FIREBALL.create(level);
            if (ball != null) {
                ball.setOwner(owner);
                ball.addTag(FLARE);
                ball.setPos(p);
                ball.setDeltaMovement(dir.scale(.8));
                level.addFreshEntity(ball);
            }
        }
        if (lightning) {
            var bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(p);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
                for (var target : level.getEntitiesOfClass(LivingEntity.class, new AABB(p,p).inflate(3))) {
                    if (exposed(level, owner, target)) target.hurt(level.damageSources().lightningBolt(), 5);
                }
            }
        }
    }

    private static void burn(ServerLevel level, SunLedger world, CultivatedStar star, LivingEntity target, boolean contact) {
        boolean dark = star.phase == DARK;
        // Core damage reaches fire-immune mobs, including the Wither. Solar Sight still shields the mage.
        var source = dark ? level.damageSources().wither()
                : contact && !(target instanceof Player) ? level.damageSources().magic() : level.damageSources().inFire();
        if (dark && target instanceof WitherBoss) source = level.damageSources().magic();
        if (dark && !contact) target.addEffect(new MobEffectInstance(MobEffects.WITHER, 50, 0));
        if (!target.hurt(source, contact ? (star.mature() ? 40 : 20) : 6)
                || !target.isDeadOrDying() || target.getLastDamageSource() != source) return;
        if (star.phase == EGG) {
            ++star.kills;
            level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY()+.5, target.getZ(), 5, .2,.3,.2,.03);
            if (star.kills >= CultivatedStar.SOULS) {
                world.award(star, SunStep.SACRIFICE);
                star.phase = CHILD;
                star.age = 0;
                world.award(star, SunStep.CHILD);
                SunSignals.birth(level, star);
            }
            world.changed();
        } else if (target instanceof WitherBoss) {
            if (star.phase == SUN) world.award(star, SunStep.WARMTH);
            if (dark && level.dimension() == Level.NETHER && contact) star.wither = true;
            world.changed();
        }
    }
}
