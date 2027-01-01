package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Consecutive resting bodies share one spawn recipe. Only displaced bodies need full poses. */
public record SolarSkyPayload(ResourceLocation dimension, long tick, boolean first, boolean last,
                              List<Wave> waves) implements CustomPacketPayload {
    public static final int PAGE = 1024;
    public record Wave(long start, int lifetime, int slot, int count, Vec3 origin, float tilt,
                       float radius, Vec3 velocity) {
        public boolean displaced() { return radius > 0; }
        public long end() { return start + lifetime; }
    }
    public SolarSkyPayload { waves = List.copyOf(waves); }
    public long count(long now) {
        long total = 0;
        for (var wave : waves)
            if (now < wave.end()) total += wave.count;
        return total;
    }
    public static final Type<SolarSkyPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "solar_sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SolarSkyPayload> CODEC = StreamCodec.of(
            (buf, sky) -> {
                buf.writeResourceLocation(sky.dimension);
                buf.writeLong(sky.tick);
                buf.writeBoolean(sky.first);
                buf.writeBoolean(sky.last);
                buf.writeVarInt(sky.waves.size());
                for (var w : sky.waves) {
                    buf.writeVarLong(sky.tick - w.start);
                    buf.writeVarInt(w.lifetime);
                    buf.writeVarInt(w.slot);
                    buf.writeVarInt(w.count);
                    buf.writeVec3(w.origin);
                    buf.writeFloat(w.tilt);
                    buf.writeFloat(w.radius);
                    if (w.displaced()) buf.writeVec3(w.velocity);
                }
            }, buf -> {
                var dimension = buf.readResourceLocation();
                long tick = buf.readLong();
                boolean first = buf.readBoolean(), last = buf.readBoolean();
                int size = buf.readVarInt();
                if (size < 0 || size > PAGE) throw new IllegalArgumentException("Invalid solar page");
                var waves = new ArrayList<Wave>(size);
                for (int i = 0; i < size; i++) {
                    long start = tick - buf.readVarLong();
                    int lifetime = buf.readVarInt(), slot = buf.readVarInt(), count = buf.readVarInt();
                    Vec3 origin = buf.readVec3();
                    float tilt = buf.readFloat(), radius = buf.readFloat();
                    Vec3 v = radius > 0 ? buf.readVec3() : Vec3.ZERO;
                    if (slot < 0 || count < 1 || count > Integer.MAX_VALUE-slot || radius > 0 && count != 1)
                        throw new IllegalArgumentException("Invalid solar span");
                    waves.add(new Wave(start, lifetime, slot, count, origin, tilt, radius, v));
                }
                return new SolarSkyPayload(dimension, tick, first, last, waves);
            });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
