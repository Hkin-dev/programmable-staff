package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import net.minecraft.core.BlockPos;
import static com.hkin.programmable_staff.spell.TrueNames.param;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;

/** A moving well with a single local implosion. It never starts a Supernova or a vanilla explosion. */
public final class BlackHole {
    private static final double PULL_RADIUS = 4;
    static final int DAMAGE_RADIUS = 3;
    // Match the visible rotating disc, not the four-block suction range.
    private static final double CONTACT = .45;

    // Only the dark core hurts. The wider rotating disc is for terrain contact.
    private static final double CORE = .24;
    private static final int CONTACT_INTERVAL = 10;
    private static final WeakHashMap<LivingEntity, Exposure> EXPOSURE = new WeakHashMap<>();

    private static final class Exposure {
        long lastDamage = Long.MIN_VALUE;
        long lastMove = Long.MIN_VALUE;
        int movedBy;
    }

    private BlackHole() {}

    // The vanilla sweep catches a fast pass-through. The pull loop also covers stationary
    // victims and multiple creatures touching the same core. Both share one damage clock.
    public static void contact(ServerLevel level, ElementalProjectile shot, LivingEntity target) {
        if (!shot.getTags().contains(StaffCasting.TAG_HARMLESS) && !SpellGuard.blocksHarm(shot, target) && SpellDamage.eligible(shot.getOwner(), target))
            damageCore(level, shot, target);
    }

    private static void damageCore(ServerLevel level, ElementalProjectile shot, LivingEntity target) {
        long now = level.getGameTime();
        Exposure e = EXPOSURE.computeIfAbsent(target, ignored -> new Exposure());
        if (now >= e.lastDamage && now < e.lastDamage + param(shot,"interval",CONTACT_INTERVAL)) return;
        int previous = target.invulnerableTime;
        if (previous > 0 && !shot.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)) return;
        e.lastDamage = now;
        // A small contact pulse must not suppress the final implosion or a payload.
        target.invulnerableTime = 0;
        try {
            target.hurt(level.damageSources().indirectMagic(shot, shot.getOwner()), param(shot,"coreHit",2));
        } finally {
            target.invulnerableTime = previous;
        }
    }

    public static void attract(ServerLevel level, ElementalProjectile shot) {
        if (!shot.getTags().contains(StaffCasting.TAG_HARMLESS)) affect(level, shot, shot.position(), false);
    }

    public static void collapse(ServerLevel level, ElementalProjectile shot, Vec3 center) {
        SpellVfx.implosion(level, center);
        SpellSounds.burst(level, center, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), .68F, .78F);
        if (shot.getTags().contains(StaffCasting.TAG_HARMLESS)) return;
        affect(level, shot, center, true);
    }

    private static void affect(ServerLevel level, ElementalProjectile shot, Vec3 center, boolean collapsing) {
        if (!com.hkin.programmable_staff.sun.SunMotion.attract(level, shot, collapsing))
            SolarBodies.attract(level, shot, collapsing);
        Entity caster = shot.getOwner();
        double radius = collapsing ? param(shot,"collapse",DAMAGE_RADIUS) : param(shot,"pull",(int)PULL_RADIUS);
        int damage = collapsing ? StaffCasting.intTagValue(shot, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, 0) : 0;
        boolean trueStrike = shot.getTags().contains(StaffCasting.TAG_TRUE_STRIKE);
        AABB area = new AABB(center, center).inflate(radius);
        pullDrops(level, shot, center, area, radius, collapsing);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            double distance = target.getBoundingBox().distanceToSqr(center);
            if (distance > radius * radius || SpellGuard.blocksHarm(shot, target) || !SpellDamage.eligible(caster, target)) continue;
            if (!collapsing && distance <= Math.pow(param(shot,"core",24)/100.,2)) damageCore(level, shot, target);
            Vec3 inward = center.subtract(target.getBoundingBox().getCenter());
            if (damage > 0 && (trueStrike || target.invulnerableTime <= 0)) {
                if (trueStrike) target.invulnerableTime = 0;
                target.hurt(level.damageSources().indirectMagic(shot, caster), damage);
                if (trueStrike) target.invulnerableTime = 0;
            }
            // Override outward hurt knockback at collapse. Damping bounds sustained attraction.
            double strength = collapsing ? param(shot,"collapseForce",64)/100. : Math.max(0, .17 - .10 * Math.min(inward.length()/radius, 1)) * param(shot,"force",10)/10.;
            target.setDeltaMovement(target.getDeltaMovement().scale(collapsing ? 0 : param(shot,"damping",82)/100.)
                    .add(inward.normalize().scale(strength)));
            // Stationary mobs skip vanilla travel. Resolve collisions while drawing them in.
            if (target instanceof Mob mob && mob.isNoAi()) {
                Exposure e = EXPOSURE.computeIfAbsent(target, ignored -> new Exposure());
                // Several wells can modify velocity, but do not re-run block and entity
                // collisions hundreds of times on one stationary target in a single tick.
                if (e.lastMove != level.getGameTime() || e.movedBy == shot.getId()) {
                    e.lastMove = level.getGameTime();
                    e.movedBy = shot.getId();
                    target.move(MoverType.SELF, target.getDeltaMovement());
                }
            }
            target.fallDistance = 0;
            target.hasImpulse = true;
            if (target instanceof Player) target.hurtMarked = true;
        }
    }

    // Drops are light enough to slide across a floor. Soften the force inside the
    // disc and cap accumulated speed. Vanilla still owns collision, stacking and pickup.
    private static void pullDrops(ServerLevel level, ElementalProjectile shot, Vec3 center,
                                  AABB area, double radius, boolean collapsing) {
        double force = collapsing ? param(shot, "collapseForce", 64) / 100. : param(shot, "force", 10) / 10.;
        if (force <= 0) return;
        double damping = collapsing ? 0 : param(shot, "damping", 82) / 100.;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!drop.isAlive() || TimeStop.frozen(drop)) continue;
            Vec3 inward = center.subtract(drop.getBoundingBox().getCenter());
            double distance = inward.length();
            if (distance > radius) continue;
            double impulse = collapsing ? force : force * (.65 - .20 * distance / radius);
            Vec3 velocity = drop.getDeltaMovement().scale(damping)
                    .add(inward.scale(impulse / Math.max(CONTACT, distance)));
            if (velocity.lengthSqr() > 1.5 * 1.5) velocity = velocity.normalize().scale(1.5);
            drop.setDeltaMovement(velocity);
            drop.hasImpulse = true;
        }
    }

    private record Contact(BlockPos pos, Vec3 point, double distance) {}

    /** Per-well contact history. Only keep exclusions while the same contact persists. */
    public static final class Flight {
        private final Set<BlockPos> rejected = new HashSet<>();
        private final Set<Integer> touching = new HashSet<>();

        public boolean touching(Entity target) {
            return touching.contains(target.getId());
        }

        public boolean hit(Entity target) {
            return touching.add(target.getId());
        }

        public void advance(ServerLevel level, ElementalProjectile shot, Vec3 from) {
            if (!touching.isEmpty()) {
                AABB vicinity = shot.getBoundingBox().inflate(1);
                touching.removeIf(id -> {
                    Entity target = level.getEntity(id);
                    return target == null || !target.getBoundingBox().intersects(vicinity);
                });
            }
            if (shot.getTags().contains(StaffCasting.TAG_PHASING)) return;
            Vec3 to = shot.position();
            // A teleport is not a flight segment. Never mine the space between its endpoints.
            if (from.distanceToSqr(to) > 16 * 16) return;
            double contactRadius = param(shot,"contact",45)/100.;
            if (!rejected.isEmpty()) rejected.removeIf(p -> !new AABB(p).inflate(contactRadius).contains(to));
            Player player = shot.getOwner() instanceof Player p && p.mayBuild() && !p.isSpectator()
                    && !shot.getTags().contains(StaffCasting.TAG_NO_BLAST)
                    && !shot.getTags().contains(StaffCasting.TAG_HARMLESS)
                    && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) ? p : null;

            // Sweep the short path taken this tick. Fast shots can cross several blocks;
            // the bounding prism alone would incorrectly eat the corners of diagonal paths.
            var contacts = new ArrayList<Contact>();
            AABB bounds = new AABB(from, to).inflate(contactRadius);
            var lo = BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ);
            var hi = BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ);
            for (BlockPos cursor : BlockPos.betweenClosed(lo, hi)) {
                if (!level.isInWorldBounds(cursor) || !level.hasChunkAt(cursor) || level.isEmptyBlock(cursor)) continue;
                AABB box = new AABB(cursor).inflate(contactRadius);
                Vec3 point = box.contains(from) ? from : box.clip(from, to).orElse(null);
                if (point != null) contacts.add(new Contact(cursor.immutable(), point, point.distanceToSqr(from)));
            }
            contacts.sort(Comparator.comparingDouble(Contact::distance));
            for (Contact contact : contacts) {
                BlockPos pos = contact.pos;
                var state = level.getBlockState(pos);
                if (state.isAir()) continue;
                boolean solid = !state.getCollisionShape(level, pos).isEmpty();
                if (player != null && !rejected.contains(pos) && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                        && state.getDestroySpeed(level, pos) >= 0 && state.getBlock().getExplosionResistance() < 1200
                        && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos)
                        && state.canEntityDestroy(level, pos, player)) {
                    if (FlightRune.has(shot, FlightRune.BLAST)) {
                        if (BlastMining.impact(shot, pos)) {
                            releaseContact(shot, contact.point);
                            continue;
                        }
                    } else if (!NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                            && level.getBlockState(pos) == state && level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS)) {
                        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(player, state));
                        releaseContact(shot, contact.point);
                        continue;
                    }
                    rejected.add(pos);
                }
                // A protected solid stops travel, never the lifetime or the pull.
                if (solid && level.getBlockState(pos).getCollisionShape(level, pos).clip(from, to, pos) != null) {
                    releaseContact(shot, contact.point);
                    shot.setPos(contact.point);
                    shot.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            }
        }

        private static void releaseContact(ElementalProjectile shot, Vec3 point) {
            if (shot.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)
                    && !shot.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED)) {
                StaffCasting.releaseStoredSpell(shot, false, point);
            }
        }
    }
}
