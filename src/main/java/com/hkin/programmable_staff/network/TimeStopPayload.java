package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Absolute world time keeps late arrivals on the same dial as the caster. */
public record TimeStopPayload(ResourceLocation dimension, UUID owner, Vec3 center, long start, float yaw, float tilt,
                              boolean harmless, boolean pvp, boolean affectsViewer) implements CustomPacketPayload {
    public static final Type<TimeStopPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "time_stop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TimeStopPayload> CODEC = StreamCodec.of(
            (buf, field) -> {
                buf.writeResourceLocation(field.dimension);
                buf.writeUUID(field.owner);
                buf.writeVec3(field.center);
                buf.writeLong(field.start);
                buf.writeFloat(field.yaw);
                buf.writeFloat(field.tilt);
                buf.writeBoolean(field.harmless);
                buf.writeBoolean(field.pvp);
                buf.writeBoolean(field.affectsViewer);
            }, buf -> new TimeStopPayload(buf.readResourceLocation(), buf.readUUID(), buf.readVec3(),
                    buf.readLong(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
