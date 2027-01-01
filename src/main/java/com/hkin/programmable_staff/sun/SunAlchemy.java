package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.compat.mixin.BeaconLevelAccess;
import com.hkin.programmable_staff.compat.mixin.DragonRitualAccess;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.*;

/** Reactive transmutations. No biome scan, recipes or persistent chunk tickets. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SunAlchemy {
    private static final String SUNLIGHT = "programmable_staff_beam_ticks";
    private static final String OWNER = "programmable_staff_sun_maker";
    private static final int NOON = 6000, CHARGE = 600;
    private static final Map<ItemEntity, Ignition> FUSES = new WeakHashMap<>();
    private SunAlchemy() {}

    static UUID maker(ServerLevel level, ItemEntity item) {
        if (item.getOwner() instanceof ServerPlayer p) return p.getUUID();
        if (item.getPersistentData().hasUUID(OWNER)) return item.getPersistentData().getUUID(OWNER);
        var closest = level.getNearestPlayer(item, 48);
        return closest == null ? null : closest.getUUID();
    }

    private static boolean blank(ItemEntity item) {
        return item.isAlive() && item.getItem().is(ModItems.BLANK_RUNE.get());
    }

    private static boolean molten(ServerLevel level, ItemEntity item) {
        return item.isInLava() || level.getFluidState(item.blockPosition()).is(FluidTags.LAVA);
    }

    // Split stacks explicitly so a stack of 64 does not buy 64 conversions for a single hit.
    static boolean convert(ServerLevel level, ItemEntity item, SunItems result) {
        if (!item.isAlive() || item.getItem().isEmpty()) return false;
        UUID maker = maker(level, item);
        ItemEntity output = item;
        var stack = new ItemStack(result.get());
        if (item.getItem().getCount() == 1) {
            item.setItem(stack);
        } else {
            output = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), stack, 0, 0, 0);
            if (item.getOwner() != null) output.setThrower(item.getOwner());
            if (!level.addFreshEntity(output)) return false;
            var left = item.getItem().copy();
            left.shrink(1);
            item.setItem(left);
        }
        if (maker != null) output.getPersistentData().putUUID(OWNER, maker);
        BlankRuneItem.release(output);
        output.clearFire();
        output.setPickUpDelay(8);
        output.setExtendedLifetime();
        output.setGlowingTag(true);
        output.setDeltaMovement(0, result == SunItems.FIRE ? .6 : .12, 0);
        output.hasImpulse = true;
        SunLedger.get(level.getServer()).award(maker, result.achievement);
        SunSignals.chime(level, output.position(), result == SunItems.CORRUPT);
        return true;
    }

    @SubscribeEvent
    public static void protect(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level)) return;
        var stack = item.getItem();
        if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                && (stack.is(SunItems.STONE.get()) || stack.is(SunItems.SEED.get()) || SunItems.heart(stack) != null)) {
            event.setInvulnerable(true);
        }
        if (blank(item) && event.getSource().is(DamageTypeTags.IS_FIRE) && molten(level, item)) {
            event.setInvulnerable(true);
        }
    }

    @SubscribeEvent
    public static void itemTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level) || !item.isAlive()) return;
        var stack = item.getItem();
        if (stack.is(Items.NETHER_STAR)) {
            beaconTick(level, item);
        } else if (stack.is(ModItems.BLANK_RUNE.get())) {
            BlankRuneItem.fly(level, item, item.getPersistentData().getInt(BlankRuneItem.LIFT));
            if (level.dimension() == Level.END && (item.tickCount & 1) == 0) ritual(level, item);
            if (item.isInLava()) item.clearFire();
        } else if (stack.is(SunItems.SEED.get()) || stack.is(SunItems.STONE.get())) {
            if (item.tickCount % 10 == 0) {
                item.setGlowingTag(true);
                SunTerrain.warm(level, item, stack.is(SunItems.STONE.get()));
            }
        }
    }

    static boolean pyramid(ServerLevel level, BlockPos beacon) {
        var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.DESERT_PYRAMID);
        for (var start : level.structureManager().startsForStructure(new ChunkPos(beacon), structure -> structure == type)) {
            var box = start.getBoundingBox();
            if (box.intersects(beacon.getX(), beacon.getZ(), beacon.getX(), beacon.getZ())
                    && beacon.getY() >= box.maxY()) return true;
        }
        return false;
    }

    private static boolean ready(ServerLevel level, ItemEntity item) {
        if (level.dimension() != Level.OVERWORLD || level.isRaining() || level.isThundering()
                || Math.abs(level.getDayTime() % 24000L - NOON) > 600) return false;
        // Use the actual beam and actual base, not a duplicate iron-block check.
        var col = item.blockPosition();
        if (!level.hasChunkAt(col)) return false;
        var chunk = level.getChunkAt(col);
        for (var be : chunk.getBlockEntities().values()) {
            if (!(be instanceof BeaconBlockEntity beacon)) continue;
            var base = beacon.getBlockPos();
            if (base.getX() != col.getX() || base.getZ() != col.getZ() || col.getY() <= base.getY()) continue;
            if (((BeaconLevelAccess) beacon).programmable_staff$levels() == 4
                    && !beacon.getBeamSections().isEmpty() && pyramid(level, base)) return true;
        }
        return false;
    }

    private static void beaconTick(ServerLevel level, ItemEntity item) {
        var data = item.getPersistentData();
        int t = data.getInt(SUNLIGHT);
        if (t == 0 && item.tickCount % 5 != 0) return;
        if (!ready(level, item)) {
            if (t > 0) {
                data.remove(SUNLIGHT);
                item.setNoGravity(false);
                item.setDefaultPickUpDelay();
            }
            return;
        }
        if (t == 0) {
            var p = item.blockPosition();
            item.setPos(p.getX() + .5, item.getY() + .38, p.getZ() + .5);
            item.setNoGravity(true);
            item.setDeltaMovement(Vec3.ZERO);
            item.setPickUpDelay(CHARGE + 10);
            level.playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2, 1.4f);
        }
        if (t % 4 == 0) SunSignals.beam(level, item.position(), t / (double)CHARGE);
        if (++t < CHARGE) {
            data.putInt(SUNLIGHT, t);
            return;
        }
        data.remove(SUNLIGHT);
        item.setNoGravity(false);
        item.setDefaultPickUpDelay();
        convert(level, item, SunItems.SEED);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void struck(EntityStruckByLightningEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level)) return;
        if (item.getItem().is(SunItems.SEED.get())) {
            if (convert(level, item, SunItems.STONE)) event.setCanceled(true);
        } else if (blank(item) && item.getY() >= 1000) {
            if (event.getLightning().getHitEntities().anyMatch(previous -> previous == item)
                    || convert(level, item, SunItems.AIR)) event.setCanceled(true);
        } else if (item.getItem().is(SunItems.STONE.get()) || SunItems.heart(item.getItem()) != null) {
            event.setCanceled(true);
        }
    }

    /** A loose item has no vanilla projectile hit box. Test only the real flight segment. */
    public static boolean lightningContact(ServerLevel level, Entity shot) {
        if (!shot.getTags().contains(StaffCasting.TAG_LIGHTNING_RING) || shot.isRemoved()
                || shot.getTags().contains(StaffCasting.TAG_HARMLESS)) return false;
        Vec3 a = new Vec3(shot.xo, shot.yo, shot.zo), b = shot.position();
        if (a.distanceToSqr(b) > 128 * 128) return false;
        return lightningTarget(level, a, b, com.hkin.programmable_staff.spell.SpellGuard.protectedCaster(shot)) != null;
    }

    /** Both hitscan and physical lightning spells can address an item instead of a living target. */
    public static Vec3 lightningTarget(ServerLevel level, Vec3 a, Vec3 b, java.util.UUID protectedCaster) {
        Vec3 segment = b.subtract(a);
        double length2 = segment.lengthSqr();
        if (length2 < 1e-10) return null;
        Vec3 target = null;
        double first = Double.MAX_VALUE;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(a, b).inflate(1.25),
                e -> e.isAlive() && (e.getItem().is(SunItems.SEED.get()) || e.getY() >= 1000 && blank(e)))) {
            Vec3 delta = item.position().subtract(a);
            double along = delta.dot(segment);
            if (along < 0 || along > length2 || along >= first || !intersects(item, a, b, 1.25)) continue;
            target = item.position();
            first = along;
        }
        if (target != null) StaffCasting.summonLightning(level, target, protectedCaster);
        return target;
    }

    static boolean intersects(ItemEntity item, Vec3 a, Vec3 b, double pad) {
        var box = item.getBoundingBox().inflate(pad);
        return box.contains(a) || box.contains(b) || box.clip(a, b).isPresent();
    }

    /** Match the active respawn crystals, never the permanently beaming crystals on obsidian towers. */
    private static void ritual(ServerLevel level, ItemEntity item) {
        if (level.getDragonFight() == null) return;
        var fight = (DragonRitualAccess) level.getDragonFight();
        if (fight.programmable_staff$stage() == null || fight.programmable_staff$crystals() == null) return;
        for (var crystal : fight.programmable_staff$crystals()) {
            if (!crystal.isAlive() || crystal.getBeamTarget() == null) continue;
            if (intersects(item, crystal.position().add(0, 1, 0), Vec3.atCenterOf(crystal.getBeamTarget()), .65)) {
                // The same beam persists for many ticks. Convert only one rune from a thrown stack.
                var data = item.getPersistentData();
                String key = "programmable_staff_last_ritual";
                var ritual = fight.programmable_staff$crystals().getFirst().getUUID();
                if ((!data.hasUUID(key) || !data.getUUID(key).equals(ritual))
                        && convert(level, item, SunItems.CORRUPT)) data.putUUID(key, ritual);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void beamAttack(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        Entity attacker = event.getSource().getEntity();
        var victim = event.getEntity();
        if (attacker instanceof Guardian guardian && event.getSource().is(DamageTypes.INDIRECT_MAGIC)
                && event.getSource().getDirectEntity() == guardian) {
            expose(level, guardian.getEyePosition(), victim.getBoundingBox().getCenter(), SunItems.WATER);
        } else if (attacker instanceof Warden warden && event.getSource().is(DamageTypes.SONIC_BOOM)) {
            var chest = warden.position().add(warden.getAttachments().get(EntityAttachment.WARDEN_CHEST, 0, warden.getYRot()));
            var eye = victim.getEyePosition();
            expose(level, chest, eye.add(eye.subtract(chest).normalize().scale(6)), SunItems.EARTH);
        }
    }

    private static void expose(ServerLevel level, Vec3 a, Vec3 b, SunItems element) {
        double width = element == SunItems.WATER ? .45 : .9;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(a, b).inflate(width), SunAlchemy::blank)) {
            if (!intersects(item, a, b, width)) continue;
            var pos = item.blockPosition();
            if (element == SunItems.WATER) {
                if (!level.getFluidState(pos).is(FluidTags.WATER) || !fullConduit(level, pos)) continue;
            } else if (!level.getBlockState(pos.below()).is(Blocks.SCULK_CATALYST)) continue;
            convert(level, item, element);
        }
    }

    // A 42-block frame has a 96-block spherical range. Search only loaded block-entity maps on beam hits.
    static boolean fullConduit(ServerLevel level, BlockPos pos) {
        var chunks = level.getChunkSource();
        for (int x = (pos.getX() - 96) >> 4; x <= (pos.getX() + 96) >> 4; ++x)
            for (int z = (pos.getZ() - 96) >> 4; z <= (pos.getZ() + 96) >> 4; ++z) {
                var chunk = chunks.getChunkNow(x, z);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof ConduitBlockEntity c && c.isActive() && c.isHunting()
                            && c.getBlockPos().closerThan(pos, 96)) return true;
                }
            }
        return false;
    }

    // One bucket per tick, independent of how many blasts were emitted that tick.
    static final class Ignition {
        private final int[] counts = new int[20];
        private final double[] power = new double[20];
        private long last = Long.MIN_VALUE;
        private int total;
        private double strength;

        boolean record(long now, double radius) {
            if (radius <= 0 || !Double.isFinite(radius)) return false;
            if (last == Long.MIN_VALUE || now < last || now - last >= 20) {
                Arrays.fill(counts, 0);
                Arrays.fill(power, 0);
                total = 0;
                strength = 0;
            } else {
                for (long t = last + 1; t <= now; ++t) {
                    int slot = Math.floorMod(t, 20);
                    total -= counts[slot];
                    strength -= power[slot];
                    counts[slot] = 0;
                    power[slot] = 0;
                }
            }
            last = now;
            int slot = Math.floorMod(now, 20);
            counts[slot]++;
            power[slot] += radius;
            total++;
            strength += radius;
            return total >= 100 && strength >= 400;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void blast(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var blast = event.getExplosion();
        var at = blast.center();
        if (blast.radius() <= 0) return;
        var data = SunLedger.get(level.getServer());
        SunMotion.blast(level, data, at, blast.radius());
        // Small bursts also count inside the full 8-block fuse radius. Exclude the
        // reagents from vanilla knockback until the burst has finished resolving.
        // AABB.intersects is strict. Include touching boxes in the broad phase, then use exact distance.
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(8.01))) {
            if (item.distanceToSqr(at) > 64 || !item.isAlive()) continue;
            var stack = item.getItem();
            if (stack.is(SunItems.STONE.get())) {
                event.getAffectedEntities().remove(item);
                var window = FUSES.computeIfAbsent(item, key -> new Ignition());
                if (window.record(level.getGameTime(), blast.radius())) {
                    FUSES.remove(item);
                    var star = new CultivatedStar(level.dimension(), item.position());
                    star.join(maker(level, item));
                    if (blast.getIndirectSourceEntity() instanceof ServerPlayer p) star.join(p.getUUID());
                    data.stars.add(star);
                    data.award(star, SunStep.IGNITION);
                    data.changed();
                    item.discard();
                    SunSignals.birth(level, star);
                } else if (window.total % 10 == 0 || window.total == 1) {
                    if (item.getOwner() instanceof ServerPlayer p)
                        p.displayClientMessage(Component.translatable("sun.programmable_staff.charge", window.total,
                                (int)(window.strength / 4)), true);
                }
            } else if (blank(item) && molten(level, item)) {
                event.getAffectedEntities().remove(item);
                // A direct hit from a ghast is a small-radius but valid ignition source.
                boolean ghast = blast.getDirectSourceEntity() instanceof net.minecraft.world.entity.projectile.LargeFireball;
                if ((blast.radius() >= 2 || ghast) && item.distanceToSqr(at) <= 4 * blast.radius() * blast.radius())
                    convert(level, item, SunItems.FIRE);
            }
        }
    }
}
