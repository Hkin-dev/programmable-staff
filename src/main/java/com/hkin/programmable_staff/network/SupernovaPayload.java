package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Everything needed to replay the singularity at the current world time, including for late arrivals. */
public record SupernovaPayload(ResourceLocation dimension, Vec3 base, long start, float yaw)
        implements CustomPacketPayload {
    public static final Type<SupernovaPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "supernova"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SupernovaPayload> CODEC = StreamCodec.of(
            (buf, star) -> {
                buf.writeResourceLocation(star.dimension);
                buf.writeVec3(star.base);
                buf.writeLong(star.start);
                buf.writeFloat(star.yaw);
            }, buf -> new SupernovaPayload(buf.readResourceLocation(), buf.readVec3(), buf.readLong(), buf.readFloat()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
