package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.CelestialPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

import static com.hkin.programmable_staff.network.CelestialPayload.BLADES;
import static java.lang.Math.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class CelestialSpell {
    public enum Kind {
        SOLAR_DESCENT(320, 64, 5), PERMAFROST(260, 96, 8),
        SKYFALL(215, 40, 48), STAR_BLADES(820, 100, 24);
        public final int duration, radius, damage;
        Kind(int duration, int radius, int damage) {
            this.duration = duration;
            this.radius = radius;
            this.damage = damage;
        }
    }

    public static final int IMPACT = 110;
    private record Pulse(long start, Vec3 base, float bonus, SpellDamage damage, boolean harmless, boolean noBlast, boolean ownerSafe) {}
    private record Key(UUID caster, Kind kind, Pulse pulse) {}
    private static final Map<ServerLevel, Map<Key, CelestialSpell>> ACTIVE = new HashMap<>();
    private final CelestialPayload field;
    private final SpellDamage damage;
    private final float bonus;
    private final boolean harmless, noBlast, ownerSafe;
    private final CelestialTerrain terrain;
    private final Set<UUID> touched = new HashSet<>();

    static StaffCasting.ProjectileDef definition(String id, String name) {
        var kind = Kind.valueOf(name.toUpperCase(Locale.ROOT));
        var field = new StaffCasting.Field(false, name + "_active",
                (level, owner) -> kind != Kind.SOLAR_DESCENT && active(level, owner, kind),
                (level, caster, eye, view, s) -> open(level, caster, kind,
                        StaffCasting.skyTarget(level, caster, eye, view, s.triggered),
                        s.damageBoost + (s.field("power",kind.damage)-kind.damage), s.enchantments.damage().forCast(s.progress),
                        s.harmless || s.field("fieldHarmless",0)!=0, s.noBlast || s.field("terrain",1)==0, s.split,
                        StaffCasting.adjustedLifetime(s.field("sunLife",kind.duration), s),s.field("bladeCount",BLADES), s.guardsCaster()));
        return StaffCasting.ProjectileDef.field(id, kind.damage, 0, kind.duration, 0, 0, 0, field);
    }

    static boolean active(ServerLevel level, UUID owner, Kind kind) {
        return ACTIVE.getOrDefault(level, Map.of()).keySet().stream()
                .anyMatch(key -> key.caster.equals(owner) && key.kind == kind);
    }

    static long sunCount(ServerLevel level) { return SolarBodies.count(level); }

    private CelestialSpell(CelestialPayload field, float bonus, SpellDamage damage, boolean harmless, boolean noBlast, boolean ownerSafe) {
        this.ownerSafe = ownerSafe;
        this.field = field;
        this.bonus = bonus;
        this.damage = damage;
        this.harmless = harmless;
        this.noBlast = noBlast;
        this.terrain = new CelestialTerrain(field);
    }

    public static int bladeTime(int i) { return 64 + i * 3 / 4; }
    public static Vec3 blade(Vec3 center, int i) {
        double angle = i * 2.399963229728653;
        double r = 100 * sqrt(i / (double)BLADES);
        return center.add(r*cos(angle), 0, r*sin(angle));
    }

    static int surface(ServerLevel level, Vec3 p) {
        BlockPos pos = BlockPos.containing(p);
        if (!level.hasChunkAt(pos)) return Integer.MIN_VALUE;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
        return y > level.getMinBuildHeight() ? y : Integer.MIN_VALUE;
    }

    private static boolean open(ServerLevel level, LivingEntity caster, Kind kind, Vec3 base,
                                float bonus, SpellDamage damage, boolean harmless, boolean noBlast, int split, int lifetime, int blades, boolean ownerSafe) {
        boolean solar = kind == Kind.SOLAR_DESCENT;
        long now = level.getGameTime();
        var key = new Key(caster.getUUID(), kind, solar ? new Pulse(now,base,bonus,damage,harmless,noBlast,ownerSafe) : null);
        var spells = ACTIVE.computeIfAbsent(level, k -> new HashMap<>());
        if (solar) SolarBodies.add(level, caster.getUUID(), base, split, lifetime, harmless, ownerSafe);
        // Identical simultaneous heat fronts have identical terrain, immunity ticks and sound.
        // Their suns were already counted individually, including split and duplicate slots.
        if (spells.containsKey(key)) return solar;
        int ground = surface(level, base);
        if (ground != Integer.MIN_VALUE && (kind == Kind.SKYFALL || kind == Kind.PERMAFROST))
            base = new Vec3(base.x, ground, base.z);
        List<Integer> heights = new ArrayList<>();
        if (kind == Kind.STAR_BLADES) {
            for (int i = 0; i < blades; i++) {
                int y = surface(level, blade(base, i));
                heights.add(y == Integer.MIN_VALUE ? (int)floor(base.y) : y);
            }
        }
        var packet = new CelestialPayload(level.dimension().location(), caster.getUUID(), kind,
                base, level.getGameTime(), heights);
        var spell = new CelestialSpell(packet, bonus, damage, harmless, noBlast, ownerSafe);
        spells.put(key, spell);
        spell.sync(level);
        sound(level, base, switch (kind) {
            case SOLAR_DESCENT -> SoundEvents.BEACON_ACTIVATE;
            case PERMAFROST -> SoundEvents.GLASS_BREAK;
            case SKYFALL -> SoundEvents.ENDER_DRAGON_GROWL;
            case STAR_BLADES -> SoundEvents.AMETHYST_BLOCK_CHIME;
        }, 5, .65f);
        return true;
    }

    private void sync(ServerLevel level) {
        for (var p : level.players())
            if (p.distanceToSqr(field.base()) <= 384*384 && p.connection.hasChannel(field))
                PacketDistributor.sendToPlayer(p, field);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel level) {
            ACTIVE.remove(level);
            SolarBodies.clear(level);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        SolarBodies.tick(level);
        var spells = ACTIVE.get(level);
        if (spells == null || spells.isEmpty()) return;
        for (var entry : List.copyOf(spells.entrySet())) {
            var spell = entry.getValue();
            var field = spell.field;
            int age = (int)(level.getGameTime() - field.start());
            if (age >= field.kind().duration) {
                spells.remove(entry.getKey());
                continue;
            }
            if (age <= 0) continue;
            if (age % 40 == 0) spell.sync(level);
            var owner = level.getEntity(field.caster()) instanceof Player player && player.isAlive() ? player : null;
            spell.advance(level, age, owner);
        }
    }

    public static double front(Kind kind, double age) {
        return switch (kind) {
            case SOLAR_DESCENT -> 64 * clamp((age - 60) / 202, 0, 1);
            case PERMAFROST -> 96 * clamp((age - 20) / 215, 0, 1);
            case SKYFALL -> 40 * sqrt(clamp((age - IMPACT + 1) / 80, 0, 1));
            case STAR_BLADES -> 0;
        };
    }

    private static void sound(ServerLevel level, Vec3 p, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, p.x, p.y, p.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private void advance(ServerLevel level, int age, Player owner) {
        var kind = field.kind();
        var base = field.base();
        boolean live = !harmless && owner != null && !owner.isSpectator();
        if (kind == Kind.STAR_BLADES) {
            for (int i = 0; i < field.heights().size(); i++) {
                if (bladeTime(i) != age) continue;
                Vec3 pos = blade(base, i);
                pos = new Vec3(pos.x, field.heights().get(i), pos.z);
                if (!level.hasChunkAt(BlockPos.containing(pos))) continue;
                if (i % 4 == 0) sound(level, pos, SoundEvents.ANVIL_LAND, 2f, 1.1f + i%7*.1f);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y+1, pos.z, 13, .9, .45, .9, .25);
                if (live) strike(level, owner, pos);
            }
            return;
        }
        if (kind == Kind.SKYFALL && age == IMPACT)
            sound(level, base, SoundEvents.GENERIC_EXPLODE.value(), 10, .52f);
        if (kind == Kind.SOLAR_DESCENT && age >= 60 && age <= 280 && age%40 == 0)
            sound(level, base, SoundEvents.FIRECHARGE_USE, 4, .55f);
        if (kind == Kind.PERMAFROST && age%32 == 0)
            sound(level, base, SoundEvents.GLASS_BREAK, 4, .6f + age*.003f);
        if (!live) return;
        double r = front(kind, age);
        if (r <= 0) return;
        boolean change = !noBlast && CelestialTerrain.allowed(level, owner);
        if (change) terrain.sweep(level, owner, r);
        if (kind == Kind.PERMAFROST && age % 4 == 0)
            com.hkin.programmable_staff.sun.SunMotion.chill(level, base, r);
        if (kind == Kind.SOLAR_DESCENT && (age%20 != 0 || age > 300)) return;
        if (kind == Kind.PERMAFROST && (age%4 != 0 || age > 240)) return;
        if (kind == Kind.SKYFALL && age >= IMPACT + 80) return;
        var bounds = new AABB(base, base).inflate(r, kind == Kind.SKYFALL ? 24 : 96, r);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds, t -> (!ownerSafe || t != owner) && SpellDamage.eligible(owner, t))) {
            double dx = target.getX()-base.x, dz = target.getZ()-base.z;
            if (dx*dx + dz*dz > r*r) continue;
            if (kind == Kind.SKYFALL) {
                if (!touched.add(target.getUUID())) continue;
                damage.hurt(target, level.damageSources().indirectMagic(owner, owner), kind.damage + bonus);
                target.push(dx*.08, 1.25, dz*.08);
                target.hurtMarked = true;
            } else if (kind == Kind.SOLAR_DESCENT) {
                if (!level.canSeeSky(BlockPos.containing(target.getEyePosition())) || target.fireImmune()) continue;
                target.igniteForSeconds(4);
                damage.hurt(target, level.damageSources().inFire(), kind.damage + bonus);
            } else {
                if (touched.contains(target.getUUID()) || target.getY() < surface(level,target.position())-3) continue;
                touched.add(target.getUUID());
                target.setTicksFrozen(target.getTicksRequiredToFreeze()+120);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 9));
                damage.hurt(target, level.damageSources().freeze(), kind.damage + bonus);
                if (change && target.isAlive()) CelestialTerrain.encase(level, owner, target);
            }
        }
    }

    private void strike(ServerLevel level, Player owner, Vec3 p) {
        var bounds = new AABB(p, p.add(0, 16, 0)).inflate(4.5, 1, 4.5);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, bounds, t -> (!ownerSafe || t != owner) && SpellDamage.eligible(owner, t))) {
            double d = hypot(target.getX()-p.x, target.getZ()-p.z);
            if (d > (target.getY() > p.y+3 ? 1.5 : 4.5)) continue;
            damage.hurt(target, level.damageSources().indirectMagic(owner, owner), field.kind().damage + bonus);
        }
    }
}
