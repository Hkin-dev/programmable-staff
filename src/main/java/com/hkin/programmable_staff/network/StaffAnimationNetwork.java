package com.hkin.programmable_staff.network;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.client.renderer.StaffMotionState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class StaffAnimationNetwork {
    private StaffAnimationNetwork() { }
    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(StaffCastAnimationPayload.TYPE, StaffCastAnimationPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player().level().getEntity(payload.entityId()) instanceof LivingEntity living) {
                        StaffMotionState.released(living, payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                    }
                }));
    }
}
