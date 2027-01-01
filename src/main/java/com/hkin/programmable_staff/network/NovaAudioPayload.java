package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Reliable per-field state. Only a server FLASH may fire the one-shot, never a timer or a visual resync. */
public record NovaAudioPayload(SupernovaPayload star, Stage stage, float progress) implements CustomPacketPayload {
    public enum Stage { SUSTAIN, CUT, FLASH, CANCEL }

    public static final Type<NovaAudioPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "nova_audio"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NovaAudioPayload> CODEC = StreamCodec.of(
            (buf, value) -> {
                SupernovaPayload.CODEC.encode(buf, value.star);
                buf.writeEnum(value.stage);
                buf.writeFloat(value.progress);
            }, buf -> new NovaAudioPayload(SupernovaPayload.CODEC.decode(buf), buf.readEnum(Stage.class), buf.readFloat()));

    @Override public Type<NovaAudioPayload> type() { return TYPE; }
}
