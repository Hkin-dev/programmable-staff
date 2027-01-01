package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Row indices are local to a page. Send stable field names and the expected rune instead. */
public record Inscription(int menu, int slot, ResourceLocation rune, String key, int action, int value)
        implements CustomPacketPayload {
    public static final int SET = 5, RESET = 6, UNDO = 7, COPY = 8;
    public static final Type<Inscription> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            ProgrammableStaff.MODID, "inscription"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Inscription> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.menu);
                b.writeVarInt(p.slot);
                b.writeResourceLocation(p.rune);
                b.writeUtf(p.key, 48);
                b.writeByte(p.action);
                b.writeVarInt(p.value);
            }, b -> new Inscription(b.readVarInt(), b.readVarInt(), b.readResourceLocation(),
                    b.readUtf(48), b.readUnsignedByte(), b.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
