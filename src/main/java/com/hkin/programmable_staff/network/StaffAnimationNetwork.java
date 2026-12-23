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
        event.registrar("1").playToClient(TimeStopPayload.TYPE, TimeStopPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        com.hkin.programmable_staff.spell.TimeStop.receive(context.player().level(), payload)));
        event.registrar("4").playToClient(SupernovaPayload.TYPE, SupernovaPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        com.hkin.programmable_staff.client.renderer.SupernovaRenderer.receive(payload)));
        event.registrar("5").playToClient(StarFragmentPayload.TYPE, StarFragmentPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        com.hkin.programmable_staff.client.renderer.SupernovaRenderer.receive(payload)));
        event.registrar("3").playToClient(ScarletBloomPayload.TYPE, ScarletBloomPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        com.hkin.programmable_staff.client.renderer.ScarletBloomRenderer.receive(payload)));
        event.registrar("2").playToClient(HeavenGatePayload.TYPE, HeavenGatePayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        com.hkin.programmable_staff.client.renderer.HeavenGateRenderer.receive(payload)));
        event.registrar("2").playToClient(StaffCastAnimationPayload.TYPE, StaffCastAnimationPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player().level().getEntity(payload.entityId()) instanceof LivingEntity living) {
                        StaffMotionState.released(living, payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                    }
                }));
    }
}
