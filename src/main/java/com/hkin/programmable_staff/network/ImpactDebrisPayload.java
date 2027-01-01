package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A small sample of blocks actually removed in one shock front. No inventory data or entity tracking. */
public record ImpactDebrisPayload(ResourceLocation dimension, Vec3 center, int age,
                                  List<StarFragmentPayload.Piece> pieces) implements CustomPacketPayload {
    public static final int LIMIT = 6;

    public ImpactDebrisPayload {
        if (age<0 || age>600 || pieces.isEmpty() || pieces.size()>LIMIT)
            throw new IllegalArgumentException("Invalid impact debris");
        pieces = List.copyOf(pieces);
    }

    public static final Type<ImpactDebrisPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"impact_debris"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpactDebrisPayload> CODEC = StreamCodec.of(
            (buf,batch) -> {
                buf.writeResourceLocation(batch.dimension);
                buf.writeVec3(batch.center);
                buf.writeVarInt(batch.age);
                buf.writeByte(batch.pieces.size());
                for (var piece : batch.pieces) {
                    buf.writeBlockPos(piece.pos());
                    buf.writeVarInt(piece.stateId());
                }
            }, buf -> {
                var dimension = buf.readResourceLocation();
                var center = buf.readVec3();
                int age = buf.readVarInt(), count = buf.readUnsignedByte();
                if (count<1 || count>LIMIT) throw new IllegalArgumentException("Invalid impact sample size");
                var pieces = new ArrayList<StarFragmentPayload.Piece>(count);
                for (int i=0;i<count;i++) pieces.add(new StarFragmentPayload.Piece(buf.readBlockPos(),buf.readVarInt()));
                return new ImpactDebrisPayload(dimension,center,age,pieces);
            });

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
