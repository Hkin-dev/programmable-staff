package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record HeavenGatePayload(ResourceLocation dimension, Vec3 base, long start, int beams, double scale) implements CustomPacketPayload {
    public HeavenGatePayload(ResourceLocation dimension, Vec3 base, long start) {
        this(dimension,base,start,12,1);
    }
    public static final Type<HeavenGatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "heaven_gate"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeavenGatePayload> CODEC = StreamCodec.of(
            (buf, gate) -> {
                buf.writeResourceLocation(gate.dimension);
                buf.writeVec3(gate.base);
                buf.writeLong(gate.start); buf.writeVarInt(gate.beams); buf.writeDouble(gate.scale);
            }, buf -> new HeavenGatePayload(buf.readResourceLocation(), buf.readVec3(), buf.readLong(),buf.readVarInt(),buf.readDouble()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
