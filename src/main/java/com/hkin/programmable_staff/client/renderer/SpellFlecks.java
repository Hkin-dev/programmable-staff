package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.entity.SawBladeProjectile;
import com.hkin.programmable_staff.spell.SpellFlight;
import com.hkin.programmable_staff.spell.SpellVfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Sample where the client has already seen the shot. Server positions can be ahead by several blocks. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class SpellFlecks {
    private static final SpellParticles.Style FROST = new SpellParticles.Style(
            SpellParticles.Shape.SCATTER, 0x78dcff, 7, .28F, .027F, .17F, .86F, false);
    private static final SpellParticles.Style SPLINTER = new SpellParticles.Style(
            SpellParticles.Shape.SCATTER, 0x86ecff, 10, .68F, .041F, .63F, .95F, true);
    private static final SpellParticles.Style SPARK = new SpellParticles.Style(
            SpellParticles.Shape.SCATTER, 0xffae27, 5, .19F, .034F, -.05F, .91F, false);
    private static final SpellParticles.Style STEEL = new SpellParticles.Style(
            SpellParticles.Shape.SCATTER, 0xd9bcff, 6, .17F, .031F, .25F, .89F, false);
    private static int remaining;

    private SpellFlecks() {}

    @SubscribeEvent
    public static void budget(ClientTickEvent.Pre event) {
        ParticleStatus setting = Minecraft.getInstance().options.particles().get();
        remaining = setting == ParticleStatus.MINIMAL ? 0 : setting == ParticleStatus.DECREASED ? 48 : 128;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void emit(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (!(e.level() instanceof net.minecraft.client.multiplayer.ClientLevel level) || e.isRemoved()) return;
        if (e.isInvisible()) return;
        if (e instanceof ElementalProjectile el && el.isBlackHole()) {
            if (Minecraft.getInstance().options.particles().get() != ParticleStatus.MINIMAL) SpellParticles.track(el);
            return;
        }
        if (e instanceof ElementalProjectile ice && ice.isShard() && e.tickCount == 1) {
            // Server-spawned shards are proof of a real shatter, even with piercing or phasing.
            SpellParticles.burst(level, new Vec3(e.xOld, e.yOld, e.zOld), e.getDeltaMovement().scale(.63), SPLINTER, 24);
            return;
        }
        if (remaining <= 0 || e.tickCount < 2) return;
        if (e instanceof ElementalProjectile el && (!el.isIce() || el.isShard())) return;
        // A magic bolt carries its own short flame. Lingering dust would obscure the caster's view.
        if (e instanceof MagicBoltProjectile bolt && !bolt.isSparkVariant()) return;
        if (!(e instanceof AbstractSpellProjectile)) {
            if (!(e instanceof LargeFireball || e instanceof PrimedTnt || e instanceof AbstractArrow)) return;
            SpellFlight flight = e.getExistingDataOrNull(SpellFlight.MARK);
            if (flight == null || e instanceof AbstractArrow && !flight.magicArrow()) return;
        }
        Vec3 p = new Vec3(e.xOld, e.yOld, e.zOld);
        Vec3 step = e.position().subtract(p);
        if (step.lengthSqr() < .001 || step.lengthSqr() > 25) return;
        if (e instanceof AbstractSpellProjectile shot) p = p.add(ProjectileMotion.offset(shot, 0));
        double distance = p.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if (distance < 2.25 || distance > 32 * 32) return;
        if (e instanceof PrimedTnt) {
            fleck(e, SpellVfx.FIRE_CORE, p.add(0, .98, 0), 0, .035, 0);
            return;
        }
        Vec3 side = step.cross(Math.abs(step.y) > step.horizontalDistance() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        double phase = e.tickCount * 1.3 + e.getId();
        Vec3 radial = side.scale(Math.cos(phase)).add(step.normalize().cross(side).scale(Math.sin(phase)));
        if (e instanceof ElementalProjectile) {
            // Keep the two-tick rate, but distribute synchronized volleys across both ticks.
            int phaseOffset = (e.getId() * 0x9e3779b9) >>> 31;
            if ((e.tickCount & 1) == phaseOffset && SpellParticles.burst(level, p, radial.scale(.12), FROST, 4)) remaining--;
        } else if (e instanceof MagicBoltProjectile) {
            Vec3 tip = p.add(radial.scale(.085));
            if (SpellParticles.burst(level, tip, radial.scale(.16), SPARK, 5)) remaining--;
            else fleck(e, SpellVfx.SPARK, tip, radial.x * .04, .018, radial.z * .04);
        } else if (e instanceof SawBladeProjectile) {
            if ((e.tickCount & 1) != 0) return;
            Vec3 edge = p.add(radial.scale(.36));
            if (SpellParticles.burst(level, edge, radial.scale(.23), STEEL, 4)) remaining--;
            else fleck(e, ParticleTypes.CRIT, edge, 0, -.03, 0);
        } else if (e instanceof AbstractArrow) {
            fleck(e, SpellVfx.SPARK, p.add(radial.scale(.13)), 0, 0, 0);
            if ((e.tickCount & 1) == 0) fleck(e, ParticleTypes.ENCHANTED_HIT, p.subtract(radial.scale(.13)), 0, 0, 0);
        } else {
            // Vanilla large fireballs already emit smoke.
            fleck(e, ParticleTypes.SMALL_FLAME, p.add(radial.scale(.34)).add(0, .34, 0), 0, .024, 0);
        }
    }

    private static void fleck(Entity e, ParticleOptions type, Vec3 p, double x, double y, double z) {
        if (remaining <= 0) return;
        remaining--;
        e.level().addParticle(type, p.x, p.y, p.z, x, y, z);
    }
}
