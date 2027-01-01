package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.spell.SolarSphere;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** One authoritative body even when its centre is outside build height or crossing dimensions. */
final class CultivatedStar {
    enum Phase { EGG, CHILD, SUN, DARK, MERGER, FLASH }

    static final int SOULS = 100;
    static final int LAVA = 100_000;
    static final int DECAY = 30 * 60 * 20;
    static final int COLLAPSE = 30 * 20;
    static final int ZENITH = 10_000;

    final UUID id;
    final Set<UUID> members = new LinkedHashSet<>();
    ResourceKey<Level> dimension;
    Vec3 center, previous, seaOrigin;
    Vec3 velocity = Vec3.ZERO;
    // From the dark sun to the sun at first contact. Older saves did not store the approach.
    Vec3 impactAxis = new Vec3(0, 1, 0);
    Phase phase = Phase.EGG;
    int age, kills, elements, lastHeart, lava, absorbed, chilled, terrainCursor, heatCursor;
    // Only newly witnessed impacts create a wave. Old in-progress mergers must
    // never retroactively destroy terrain when their world is upgraded.
    ImpactWave wave;
    BlockPos erosionOrigin, seaSurface;
    int erosionCursor, erosionPass;
    boolean wither, stable, crossing, atZenith, inSea;
    // A member may enter the photosphere repeatedly. Award only after they leave alive.
    final Set<UUID> inside = new LinkedHashSet<>();

    CultivatedStar(ResourceKey<Level> dimension, Vec3 center) {
        this(UUID.randomUUID(), dimension, center);
    }
    private CultivatedStar(UUID id, ResourceKey<Level> dimension, Vec3 center) {
        this.id = id;
        this.dimension = dimension;
        this.center = this.previous = center;
    }

    boolean has(SunItems item) { return (elements & item.bit) != 0; }
    boolean mature() { return phase == Phase.SUN || phase == Phase.DARK; }
    boolean merging() { return phase == Phase.MERGER || phase == Phase.FLASH; }

    float radius() {
        return switch (phase) {
            case EGG -> 1;
            case CHILD -> switch (Integer.bitCount(elements & 15)) {
                case 0 -> 4;
                case 1 -> 6;
                case 2 -> 8;
                default -> 12;
            };
            case SUN -> 16;
            case DARK -> 24;
            case MERGER, FLASH -> 32;
        };
    }

    void resetErosion() {
        erosionOrigin = seaSurface = null;
        erosionCursor = erosionPass = 0;
    }

    SolarSphere sphere() { return new SolarSphere(center, radius()); }

    void join(UUID who) {
        if (who != null) members.add(who);
    }

    void impulse(Vec3 amount) {
        if (phase == Phase.EGG || merging() || amount.lengthSqr() < 1.e-9) return;
        velocity = velocity.add(amount);
        if (velocity.lengthSqr() > 48 * 48) velocity = velocity.normalize().scale(48);
        if (velocity.lengthSqr() > .0001) {
            stable = false;
            atZenith = false;
        }
    }

    private static void vec(CompoundTag tag, String name, Vec3 v) {
        tag.putDouble(name + "X", v.x);
        tag.putDouble(name + "Y", v.y);
        tag.putDouble(name + "Z", v.z);
    }
    private static Vec3 vec(CompoundTag tag, String name) {
        return new Vec3(tag.getDouble(name + "X"), tag.getDouble(name + "Y"), tag.getDouble(name + "Z"));
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("Id", id);
        tag.putString("Dimension", dimension.location().toString());
        tag.putString("Phase", phase.name());
        vec(tag, "Pos", center);
        vec(tag, "Motion", velocity);
        if (merging()) vec(tag, "ImpactAxis", impactAxis);
        var people = new ListTag();
        for (UUID member : members) people.add(NbtUtils.createUUID(member));
        tag.put("Members", people);
        tag.putInt("Age", age);
        tag.putInt("Kills", kills);
        tag.putInt("Elements", elements);
        tag.putInt("LastHeart", lastHeart);
        tag.putInt("Lava", lava);
        tag.putInt("Absorbed", absorbed);
        tag.putInt("Chilled", chilled);
        if (wave != null) tag.put("Rupture",wave.save());
        tag.putInt("Terrain", terrainCursor);
        tag.putInt("Heat", heatCursor);
        if (mature() && erosionOrigin != null) {
            tag.putLong("ErosionOrigin", erosionOrigin.asLong());
            tag.putInt("ErosionCursor", erosionCursor);
            tag.putInt("ErosionPass", erosionPass);
            if (seaSurface != null) tag.putLong("SeaSurface", seaSurface.asLong());
        }
        tag.putBoolean("Wither", wither);
        tag.putBoolean("Stable", stable);
        tag.putBoolean("Crossing", crossing);
        tag.putBoolean("Zenith", atZenith);
        tag.putBoolean("Sea", inSea);
        if (seaOrigin != null) vec(tag, "SeaOrigin", seaOrigin);
        return tag;
    }

    static CultivatedStar load(CompoundTag tag) {
        var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("Dimension")));
        var star = new CultivatedStar(tag.getUUID("Id"), key, vec(tag, "Pos"));
        star.phase = Phase.valueOf(tag.getString("Phase"));
        star.velocity = vec(tag, "Motion");
        if (star.merging() && tag.contains("ImpactAxisY")) {
            Vec3 axis = vec(tag, "ImpactAxis");
            if (axis.lengthSqr() > .0001 && Double.isFinite(axis.lengthSqr())) star.impactAxis = axis.normalize();
        }
        for (Tag member : tag.getList("Members", Tag.TAG_INT_ARRAY)) star.join(NbtUtils.loadUUID(member));
        star.age = tag.getInt("Age");
        star.kills = tag.getInt("Kills");
        star.elements = tag.getInt("Elements");
        star.lastHeart = tag.getInt("LastHeart");
        star.lava = tag.getInt("Lava");
        star.absorbed = tag.getInt("Absorbed");
        star.chilled = tag.getInt("Chilled");
        if (star.merging() && tag.contains("Rupture", Tag.TAG_COMPOUND))
            star.wave = ImpactWave.load(tag.getCompound("Rupture"));
        star.terrainCursor = tag.getInt("Terrain");
        star.heatCursor = tag.getInt("Heat");
        if (star.mature() && tag.contains("ErosionOrigin", Tag.TAG_LONG)) {
            star.erosionOrigin = BlockPos.of(tag.getLong("ErosionOrigin"));
            star.erosionCursor = Math.max(0, tag.getInt("ErosionCursor"));
            star.erosionPass = Math.clamp(tag.getInt("ErosionPass"), 0, 2);
            if (tag.contains("SeaSurface", Tag.TAG_LONG)) star.seaSurface = BlockPos.of(tag.getLong("SeaSurface"));
        }
        star.wither = tag.getBoolean("Wither");
        star.stable = tag.getBoolean("Stable");
        star.crossing = tag.getBoolean("Crossing");
        star.atZenith = tag.getBoolean("Zenith");
        star.inSea = tag.getBoolean("Sea");
        if (tag.contains("SeaOriginX")) star.seaOrigin = vec(tag, "SeaOrigin");
        return star;
    }
}
