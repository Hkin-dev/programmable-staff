package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.CelestialSpell.Kind;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** A cast snapshot. Even late observers see the same blade tips after the terrain changes. */
public record CelestialPayload(ResourceLocation dimension, UUID caster, Kind kind, Vec3 base,
                               long start, List<Integer> heights) implements CustomPacketPayload {
    public static final int BLADES = 216;
    public CelestialPayload {
        if (kind == Kind.STAR_BLADES ? heights.isEmpty() || heights.size() > BLADES : !heights.isEmpty())
            throw new IllegalArgumentException("Bad celestial field size");
        heights = List.copyOf(heights);
    }
    public static final Type<CelestialPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "celestial"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CelestialPayload> CODEC = StreamCodec.of(
            (b, f) -> {
                b.writeResourceLocation(f.dimension);
                b.writeUUID(f.caster);
                b.writeEnum(f.kind);
                b.writeVec3(f.base);
                b.writeLong(f.start);
                if (f.kind == Kind.STAR_BLADES) b.writeVarInt(f.heights.size());
                for (int y : f.heights) b.writeShort(y);
            }, b -> {
                var dim = b.readResourceLocation();
                var owner = b.readUUID();
                var kind = b.readEnum(Kind.class);
                var base = b.readVec3();
                long start = b.readLong();
                var heights = new java.util.ArrayList<Integer>();
                if (kind == Kind.STAR_BLADES) {
                    int count = b.readVarInt();
                    if (count < 1 || count > BLADES) throw new IllegalArgumentException("Bad blade count");
                    for (int i = 0; i < count; i++) heights.add((int)b.readShort());
                }
                return new CelestialPayload(dim, owner, kind, base, start, heights);
            });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
