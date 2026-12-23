package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** One bounded batch per field per tick. No block entities, inventory data or flight updates. */
public record StarFragmentPayload(SupernovaPayload star, int age, List<Piece> pieces)
        implements CustomPacketPayload {
    public static final int MAX_PIECES = 16;
    public record Piece(BlockPos pos, int stateId) {}

    public StarFragmentPayload {
        if (pieces.isEmpty() || pieces.size() > MAX_PIECES) throw new IllegalArgumentException("Invalid debris count");
        pieces = List.copyOf(pieces);
    }

    public static final Type<StarFragmentPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "star_fragment"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StarFragmentPayload> CODEC = StreamCodec.of(
            (buf, fragment) -> {
                SupernovaPayload.CODEC.encode(buf, fragment.star);
                buf.writeVarInt(fragment.age);
                buf.writeByte(fragment.pieces.size());
                for (var piece : fragment.pieces) {
                    buf.writeBlockPos(piece.pos);
                    buf.writeVarInt(piece.stateId);
                }
            }, buf -> {
                var star = SupernovaPayload.CODEC.decode(buf);
                int age = buf.readVarInt(), size = buf.readUnsignedByte();
                if (size < 1 || size > MAX_PIECES) throw new IllegalArgumentException("Invalid debris count");
                var pieces = new ArrayList<Piece>(size);
                for (int i = 0; i < size; i++) pieces.add(new Piece(buf.readBlockPos(), buf.readVarInt()));
                return new StarFragmentPayload(star, age, pieces);
            });
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
