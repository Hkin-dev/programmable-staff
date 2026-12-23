package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Everything needed to replay a bloom at the current world time, including for late arrivals. */
public record ScarletBloomPayload(ResourceLocation dimension, Vec3 base, long start, float yaw)
        implements CustomPacketPayload {
    public static final Type<ScarletBloomPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "scarlet_bloom"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarletBloomPayload> CODEC = StreamCodec.of(
            (buf, bloom) -> {
                buf.writeResourceLocation(bloom.dimension);
                buf.writeVec3(bloom.base);
                buf.writeLong(bloom.start);
                buf.writeFloat(bloom.yaw);
            }, buf -> new ScarletBloomPayload(buf.readResourceLocation(), buf.readVec3(), buf.readLong(), buf.readFloat()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
