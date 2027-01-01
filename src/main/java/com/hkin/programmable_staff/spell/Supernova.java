package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.NovaAudioPayload;
import com.hkin.programmable_staff.network.StarFragmentPayload;
import com.hkin.programmable_staff.network.SupernovaPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

import static java.lang.Math.*;

/** A transient field. No chunks are ticketed and no entity changes gravity or AI mode. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class Supernova {
    public static final int INTAKE = 48, CRUSH = 258, FLASH = 300, FRONT_END = 360, DURATION = 440;
    public static final double HEIGHT = 24, RADIUS = 84, BLAST_RADIUS = 90, VISIBLE = 448;
    public static final int SURFACE_END = 424, SURFACE_RADIUS = 160;
    public static final float DAMAGE = 64;
    private static final Map<ServerLevel, Map<UUID, Supernova>> ACTIVE = new HashMap<>();

    private final SupernovaPayload star;
    private final Vec3 core;
    private SolarBodies.Body sun;
    private final AABB reach;
    private final float bonus;
    private int pullRadius = (int)RADIUS, blastRadius = (int)BLAST_RADIUS, strength = 10, blastDamage = (int)DAMAGE;
    private final SpellDamage damage;
    private final boolean harmless, preserve, ownerSafe;
    private final Set<UUID> struck = new HashSet<>();
    private final StellarCrater crater;

    private Supernova(ServerLevel level, Vec3 base, float yaw, float bonus, SpellDamage damage, boolean harmless, boolean preserve, boolean ownerSafe) {
        this.ownerSafe = ownerSafe;
        this.star = new SupernovaPayload(level.dimension().location(), base, level.getGameTime(), yaw);
        this.core = base.add(0, HEIGHT, 0);
        this.reach = new AABB(core, core).inflate(BLAST_RADIUS);
        this.bonus = bonus;
        this.damage = damage;
        this.harmless = harmless;
        this.preserve = preserve || harmless;
        this.crater = new StellarCrater(base);
    }

    public static boolean active(ServerLevel level, UUID id) {
        return ACTIVE.getOrDefault(level, Map.of()).containsKey(id);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, float bonus, SpellDamage damage, boolean harmless, boolean noBlast) {
        return open(level,caster,origin,direction,triggered,bonus,damage,harmless,noBlast,null);
    }

    static boolean open(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction,
                        boolean triggered, float bonus, SpellDamage damage, boolean harmless, boolean noBlast, net.minecraft.nbt.CompoundTag edits) {
        if (active(level, caster.getUUID())) return false;
        Vec3 base = StaffCasting.skyTarget(level, caster, origin, direction, triggered);
        var spell = new Supernova(level, base, (float) atan2(direction.x, direction.z), bonus, damage, harmless, noBlast, TrueNames.get(edits, "ownerSafe", 0) != 0);
        spell.pullRadius = TrueNames.get(edits,"novaPull",(int)RADIUS);
        spell.blastRadius = TrueNames.get(edits,"novaBlast",(int)BLAST_RADIUS);
        spell.strength = TrueNames.get(edits,"novaForce",10);
        spell.blastDamage = TrueNames.get(edits,"power",(int)DAMAGE);
        if (!harmless) spell.sun = SolarBodies.aim(level, caster, origin, direction);
        ACTIVE.computeIfAbsent(level, k -> new LinkedHashMap<>()).put(caster.getUUID(), spell);
        spell.send(level, spell.star, VISIBLE);
        spell.audio(level, NovaAudioPayload.Stage.SUSTAIN, 0);
        return true;
    }

    // Sound Desk progress landmarks: spin-up, hum onset, collapse, then a four-tick break.
    static final int CUT = FLASH - 4;
    static final int HUM = INTAKE + (CRUSH - INTAKE) * 5 / 7;

    static float audioProgress(int age) {
        if (age < HUM) return .18f * Math.max(0, age) / HUM;
        if (age < CRUSH) return .18f + .45f * (age - HUM) / (CRUSH - HUM);
        return Math.min(1f, .63f + .37f * (age - CRUSH) / (CUT - CRUSH));
    }

    private void audio(ServerLevel level, NovaAudioPayload.Stage stage, float progress) {
        send(level, new NovaAudioPayload(star, stage, progress), 216);
    }

    private void send(ServerLevel level, CustomPacketPayload packet, double distance) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(core) <= distance * distance && player.connection.hasChannel(packet))
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var stars = ACTIVE.get(level);
        if (stars == null) return;
        for (var entry : List.copyOf(stars.entrySet())) {
            Supernova field = entry.getValue();
            long age = level.getGameTime() - field.star.start();
            if (age < 0 || age >= DURATION) {
                field.audio(level, NovaAudioPayload.Stage.CANCEL, 0);
                stars.remove(entry.getKey());
                continue;
            }
            if (age > 0 && age % 20 == 0) field.send(level, field.star, VISIBLE);
            if (age == FLASH) field.audio(level, NovaAudioPayload.Stage.FLASH, 1);
            else if (age == CUT) field.audio(level, NovaAudioPayload.Stage.CUT, 1);
            else if (age > 0 && age < CUT && (age % 4 == 0 || age == CRUSH || age == CUT - 1))
                field.audio(level, NovaAudioPayload.Stage.SUSTAIN, audioProgress((int) age));
            field.step(level, entry.getKey(), (int) age);
        }
        if (stars.isEmpty()) ACTIVE.remove(level);
    }

    public static double smooth(double t) {
        double u = Math.clamp(t, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /** The shader and the server use the same radius and clock. */
    public static double horizon(double ticks) {
        // The first infalling material meets at the seed before its shadow can grow.
        double first = smooth((ticks - INTAKE - 6.) / 45.);
        return (9.8 * first + 4.8 * smooth((ticks - 76) / 182)) * (1 - smooth((ticks - CRUSH) / 36));
    }

    /** A single expanding shell reaches 90 blocks at 18 s and grazes the 160-block rim at 21.2 s. */
    private static double front(double ticks) {
        double t = Math.clamp(ticks - FLASH, 0., SURFACE_END - FLASH);
        double impact = FRONT_END - FLASH, end = SURFACE_END - FLASH;
        double speed = BLAST_RADIUS / impact;
        double curvature = (hypot(SURFACE_RADIUS, HEIGHT) - speed * end) / (end * (end - impact));
        return speed * t + curvature * t * (t - impact);
    }

    public static double shock(double ticks) {
        return min(BLAST_RADIUS, front(ticks));
    }

    /** Project onto the target plane and follow the heightmap from there. */
    public static double surfaceRadius(double ticks) {
        if (ticks >= SURFACE_END) return SURFACE_RADIUS;
        double r = front(ticks);
        return sqrt(max(0., r * r - HEIGHT * HEIGHT));
    }

    private void step(ServerLevel level, UUID owner, int age) {
        if (age < StellarCrater.LIFT || age > SURFACE_END) return;
        // Player permissions still apply after the caster dies. Never use a surrogate OP.
        Player player = level.getPlayerByUUID(owner);
        if (age == FLASH && player != null && player.isAlive()) StaffProgress.give(player,"nova");
        if (age < StellarCrater.START) {
            var lift = crater.lift(level, player, age, preserve);
            if (!lift.isEmpty()) send(level, new StarFragmentPayload(star, age, lift), VISIBLE);
        }
        if (harmless || age < INTAKE) return;
        if (age < FLASH && sun != null) sun.pull(core, .62);
        if (!preserve && age >= FLASH) {
            var debris = crater.sweep(level, player, age);
            if (debris.length > 0) {
                var wave = Arrays.stream(debris).filter(Objects::nonNull).toList();
                if (!wave.isEmpty()) send(level, new StarFragmentPayload(star, age, wave), VISIBLE);
            }
        }
        // Only the ground wave travels past the original combat radius.
        if (age > FRONT_END + 1) return;
        // The last front may produce new drops after the entity query for that tick.
        if (age == FRONT_END + 1) {
            if (!preserve) {
                for (var e : level.getEntities((Entity) null, reach, it -> it instanceof ItemEntity || it instanceof ExperienceOrb))
                    if (!TimeStop.frozen(e) && e.distanceToSqr(core) <= BLAST_RADIUS * BLAST_RADIUS) e.discard();
            }
            return;
        }
        Entity caster = player != null ? player : level.getEntity(owner);
        if (!preserve && age >= StellarCrater.START && age < FLASH) {
            var intake = crater.advance(level, player, age);
            if (!intake.isEmpty()) send(level, new StarFragmentPayload(star, age, intake), VISIBLE);
        }
        double wave = shock(age);
        double throat = horizon(age);
        double range = pullRadius * (.45 + .55 * smooth((age - INTAKE) / 66.));
        double power = strength/10. * smooth((age - INTAKE) / 38.) * (1 + .5 * smooth((age - CRUSH) / 25.));
        for (var e : level.getEntities((Entity)null, reach, Supernova::physical)) {
            if (!e.isAlive() || e.isSpectator() || TimeStop.frozen(e)) continue;
            if (ownerSafe && owner.equals(e.getUUID())) continue;
            if (e instanceof Player victim && (victim.isCreative() || (!victim.getUUID().equals(owner)
                    && (player == null || !level.getServer().isPvpAllowed() || !player.canHarmPlayer(victim))))) continue;
            Vec3 delta = core.subtract(e.getBoundingBox().getCenter());
            double distance = delta.length();
            if (age >= FLASH) {
                if (distance > wave || distance > blastRadius) continue;
                if (e instanceof LivingEntity living) {
                    if (!struck.add(e.getUUID())) continue;
                    hurt(level, caster, living, (float)(blastDamage * (1 - .68 * distance / blastRadius)) + bonus);
                    if (e.isAlive()) move(e, delta.normalize().scale(-2.1).add(0, .78, 0));
                } else if (edible(e)) consume(e);
                continue;
            }
            if (distance > range || !edible(e)) continue;
            if (distance <= max(1.5, throat)) {
                if (!(e instanceof LivingEntity living)) {
                    consume(e);
                    continue;
                }
                if (age % 10 == 0) hurt(level, caster, living, 32f + bonus);
                if (!e.isAlive()) continue;
            }
            if (e.isPassenger()) e.stopRiding();
            double near = 1 - distance / pullRadius;
            Vec3 radial = delta.normalize();
            Vec3 spin = new Vec3(-radial.z, 0, radial.x);
            double inward = (.66 + near * 1.18) * power;
            double tangent = (1.06 + .32 * near) * power * smooth(distance / 13) * (1 - smooth((age - CRUSH) / 29.));
            Vec3 target = radial.scale(inward).add(spin.scale(tangent)).add(0, .25 * power, 0);
            Vec3 result = e.getDeltaMovement().lerp(target, e instanceof Projectile ? .24 : .31);
            move(e, result);
        }
    }

    private static void consume(Entity e) {
        // Minecart and chest boat removal otherwise spills their cargo.
        if (e instanceof VehicleEntity) Clearable.tryClear(e);
        e.discard();
    }

    private boolean edible(Entity e) {
        return !preserve || e instanceof LivingEntity || e instanceof Projectile;
    }

    private static boolean physical(Entity e) {
        return (e instanceof LivingEntity && !(e instanceof ArmorStand stand && stand.isMarker()))
                || e instanceof Projectile || e instanceof ItemEntity || e instanceof ExperienceOrb
                || e instanceof FallingBlockEntity || e instanceof PrimedTnt || e instanceof VehicleEntity;
    }

    private void hurt(ServerLevel level, Entity caster, LivingEntity target, float base) {
        var type = caster == null || caster == target ? level.damageSources().magic()
                : level.damageSources().indirectMagic(caster, caster);
        damage.hurt(target, type, base);
    }

    private static void move(Entity e, Vec3 velocity) {
        e.fallDistance = 0;
        e.setDeltaMovement(velocity);
        // NoAI mobs skip vanilla travel entirely. Still resolve collisions during suction.
        if (e instanceof Mob mob && mob.isNoAi()) e.move(MoverType.SELF, velocity);
        e.hasImpulse = true;
        if (e instanceof ServerPlayer) e.hurtMarked = true;
    }
}
