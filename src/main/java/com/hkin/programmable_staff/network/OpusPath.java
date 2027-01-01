package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public record OpusPath(ResourceLocation dimension, Vec3 a, Vec3 b, boolean abyss) implements CustomPacketPayload {
    public static final Type<OpusPath> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"opus_path"));
    public static final StreamCodec<RegistryFriendlyByteBuf,OpusPath> CODEC = StreamCodec.of(
            (buf,p)->{ buf.writeResourceLocation(p.dimension); buf.writeVec3(p.a); buf.writeVec3(p.b); buf.writeBoolean(p.abyss); },
            buf -> new OpusPath(buf.readResourceLocation(),buf.readVec3(),buf.readVec3(),buf.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void send(ServerLevel l, Vec3 a, Vec3 b, boolean abyss) {
        var packet=new OpusPath(l.dimension().location(),a,b,abyss);
        int range=abyss?144:48;
        for (var player:l.players()) {
            if (player.position().distanceToSqr(a)<=range*range && player.connection.hasChannel(TYPE))
                PacketDistributor.sendToPlayer(player,packet);
        }
    }
}
