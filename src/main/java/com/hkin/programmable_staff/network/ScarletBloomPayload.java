package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Everything needed to replay a bloom at the current world time, including for late arrivals. */
public record ScarletBloomPayload(ResourceLocation dimension, Vec3 base, long start, float yaw, int radius, int duration)
        implements CustomPacketPayload {
    public ScarletBloomPayload(ResourceLocation dimension, Vec3 base, long start, float yaw) {
        this(dimension,base,start,yaw,192,com.hkin.programmable_staff.spell.ScarletWastes.DURATION);
    }
    public static final Type<ScarletBloomPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "scarlet_bloom"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScarletBloomPayload> CODEC = StreamCodec.of(
            (buf, bloom) -> {
                buf.writeResourceLocation(bloom.dimension);
                buf.writeVec3(bloom.base);
                buf.writeLong(bloom.start);
                buf.writeFloat(bloom.yaw); buf.writeVarInt(bloom.radius); buf.writeVarInt(bloom.duration);
            }, buf -> new ScarletBloomPayload(buf.readResourceLocation(), buf.readVec3(), buf.readLong(), buf.readFloat(),buf.readVarInt(),buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
