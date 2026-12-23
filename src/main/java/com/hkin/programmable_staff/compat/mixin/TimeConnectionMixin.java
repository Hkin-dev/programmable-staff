package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class TimeConnectionMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;
    @Unique private boolean programmable_staff$held;

    @Inject(method = "tick", at = @At("HEAD"))
    private void programmable_staff$holdPosition(CallbackInfo ci) {
        boolean held = TimeStop.frozen(player);
        if (held) {
            clientIsFloating = false;
            clientVehicleIsFloating = false;
            if (!programmable_staff$held) {
                player.stopUsingItem();
                if (!player.isPassenger()) {
                    // Correct the last predicted step but keep the local camera and original momentum.
                    player.connection.teleport(player.getX(), player.getY(), player.getZ(),
                            player.getYRot(), player.getXRot(), java.util.Set.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
                    player.connection.send(new ClientboundSetEntityMotionPacket(player));
                }
            }
        }
        programmable_staff$held = held;
    }

    // Only read the level on the game thread. Keep acknowledgements, menu sync, chat and keep-alives live.
    @Inject(method = {"handleMovePlayer", "handleMoveVehicle", "handlePlayerInput", "handlePlayerAction",
            "handleUseItemOn", "handleUseItem", "handleInteract", "handlePlayerCommand", "handleAnimate"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread("
                    + "Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;"
                    + "Lnet/minecraft/server/level/ServerLevel;)V", shift = At.Shift.AFTER), cancellable = true)
    private void programmable_staff$pauseActions(CallbackInfo ci) {
        if (TimeStop.frozen(player)) ci.cancel();
    }
}
