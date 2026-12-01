package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record StaffCastAnimationPayload(int entityId, boolean offhand) implements CustomPacketPayload {
    public static final Type<StaffCastAnimationPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "staff_cast_animation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StaffCastAnimationPayload> CODEC = StreamCodec.of(
            (buf, value) -> { buf.writeVarInt(value.entityId); buf.writeBoolean(value.offhand); },
            buf -> new StaffCastAnimationPayload(buf.readVarInt(), buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
