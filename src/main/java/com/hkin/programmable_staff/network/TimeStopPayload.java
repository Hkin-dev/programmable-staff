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
                              boolean harmless, boolean pvp, boolean affectsViewer, int radius, int hold, boolean exempt) implements CustomPacketPayload {
    public TimeStopPayload(ResourceLocation dim, UUID owner, Vec3 center, long start, float yaw, float tilt,
                           boolean harmless, boolean pvp, boolean affects) {
        this(dim,owner,center,start,yaw,tilt,harmless,pvp,affects,128,600,false);
    }
    public int release() { return com.hkin.programmable_staff.spell.TimeStop.CHARGE + hold; }
    public int duration() { return release() + 36; }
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
                buf.writeVarInt(field.radius);
                buf.writeVarInt(field.hold);
                buf.writeBoolean(field.exempt);
            }, buf -> new TimeStopPayload(buf.readResourceLocation(), buf.readUUID(), buf.readVec3(),
                    buf.readLong(), buf.readFloat(), buf.readFloat(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),buf.readVarInt(),buf.readVarInt(),buf.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
