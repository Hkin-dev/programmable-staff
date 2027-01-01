package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Complete dimension-local snapshots. No server entity tracking is required at Y=10000. */
public record SunQuestPayload(ResourceLocation dimension, long tick, List<Pose> bodies, List<UUID> crowns)
        implements CustomPacketPayload {
    // A merged body is stationary. Its vector slot carries the contact axis instead of
    // motion, preserving the packet layout, including for pre-0.30.60 worlds.
    public record Pose(Vec3 center, Vec3 vector, float radius, int phase, int age, int element, boolean chilled, boolean stable) {
        public Vec3 velocity() { return phase >= MERGER ? Vec3.ZERO : vector; }
        public Vec3 impactAxis() {
            if (phase < MERGER) return Vec3.ZERO;
            return vector.lengthSqr() > .0001 ? vector : new Vec3(0, 1, 0);
        }
    }
    public static final int EGG=0, CHILD=1, SUN=2, DARK=3, MERGER=4, FLASH=5;
    public static final int MAX_BODIES=1024;

    public SunQuestPayload {
        bodies = List.copyOf(bodies);
        crowns = List.copyOf(crowns);
    }

    public static final Type<SunQuestPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "sun_quest"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SunQuestPayload> CODEC = StreamCodec.of(
            (buf, data) -> {
                buf.writeResourceLocation(data.dimension);
                buf.writeLong(data.tick);
                buf.writeVarInt(data.bodies.size());
                for (var body : data.bodies) {
                    buf.writeVec3(body.center);
                    buf.writeVec3(body.vector);
                    buf.writeFloat(body.radius);
                    buf.writeByte(body.phase);
                    buf.writeVarInt(body.age);
                    buf.writeByte(body.element);
                    buf.writeBoolean(body.chilled);
                    buf.writeBoolean(body.stable);
                }
                buf.writeCollection(data.crowns, (b, id) -> b.writeUUID(id));
            }, buf -> {
                var dim = buf.readResourceLocation();
                long tick = buf.readLong();
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_BODIES) throw new IllegalArgumentException("Invalid number of grown stars");
                var bodies = new ArrayList<Pose>(count);
                for (int i=0; i<count; ++i) {
                    bodies.add(new Pose(buf.readVec3(), buf.readVec3(), buf.readFloat(), buf.readUnsignedByte(),
                            buf.readVarInt(), buf.readUnsignedByte(), buf.readBoolean(), buf.readBoolean()));
                }
                return new SunQuestPayload(dim, tick, bodies, buf.readList(b -> b.readUUID()));
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
