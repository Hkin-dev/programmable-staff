package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** One path per beam. Relative offsets cover the 72-block range at 1/384 block resolution. */
public record SaberPathPayload(ResourceLocation dimension, List<Vec3> points) implements CustomPacketPayload {
    public static final Type<SaberPathPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "saber_path"));
    private static final double SCALE = 384;
    public static final int LIMIT = 224;
    public SaberPathPayload {
        if (points.size() < 2 || points.size() > LIMIT) throw new IllegalArgumentException("Bad saber point count");
        points = List.copyOf(points);
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, SaberPathPayload> CODEC = StreamCodec.of(
            (buf, packet) -> {
                buf.writeResourceLocation(packet.dimension);
                buf.writeByte(packet.points.size());
                Vec3 from = packet.points.getFirst();
                buf.writeVec3(from);
                for (int i = 1; i < packet.points.size(); i++) {
                    Vec3 d = packet.points.get(i).subtract(from);
                    buf.writeShort((int)Math.round(d.x * SCALE));
                    buf.writeShort((int)Math.round(d.y * SCALE));
                    buf.writeShort((int)Math.round(d.z * SCALE));
                }
            }, buf -> {
                var dimension = buf.readResourceLocation();
                int count = buf.readUnsignedByte();
                if (count < 2 || count > LIMIT) throw new IllegalArgumentException("Bad saber point count");
                Vec3 from = buf.readVec3();
                List<Vec3> points = new ArrayList<>(count);
                points.add(from);
                for (int i = 1; i < count; i++)
                    points.add(from.add(buf.readShort() / SCALE, buf.readShort() / SCALE, buf.readShort() / SCALE));
                return new SaberPathPayload(dimension, points);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
