package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.ModEffects;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class SunSightOverlay {
    @SubscribeEvent
    public static void onOverlay(RenderBlockScreenEffectEvent event) {
        if (event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.FIRE
                && event.getPlayer().hasEffect(ModEffects.SUN_SIGHT)) {
            event.setCanceled(true);
        }
    }
}
