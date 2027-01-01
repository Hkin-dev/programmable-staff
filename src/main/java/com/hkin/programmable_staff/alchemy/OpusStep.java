package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import java.util.Locale;
import java.util.UUID;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public enum OpusStep {
    NIGREDO, ALBEDO, CITRINITAS, RUBEDO, SOCKET, TRUE_NAME;

    private static final String UNCLAIMED = "programmable_staff_unclaimed_rubedo";
    private final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,
            "opus/" + name().toLowerCase(Locale.ROOT));

    public void award(Entity actor) {
        if (!(actor instanceof ServerPlayer player)) return;
        var entry = player.server.getAdvancements().get(id);
        if (entry != null) player.getAdvancements().award(entry, "found");
    }

    void award(ServerLevel level, UUID caster) {
        award(level.getServer().getPlayerList().getPlayer(caster));
    }

    // Credit both throwers. An ownerless apparatus can leave one claim on the
    // surviving drop. Never put it on the stack, where it could be traded again.
    static void fused(ItemEntity stone, Entity sunOwner, Entity moonOwner) {
        RUBEDO.award(sunOwner);
        if (moonOwner != sunOwner) RUBEDO.award(moonOwner);
        if (!(sunOwner instanceof ServerPlayer) && !(moonOwner instanceof ServerPlayer))
            stone.getPersistentData().putBoolean(UNCLAIMED, true);
    }

    @SubscribeEvent public static void pickedUp(ItemEntityPickupEvent.Post event) {
        var item = event.getItemEntity();
        if (item.getPersistentData().getBoolean(UNCLAIMED) && event.getOriginalStack().is(OpusItems.STONE.get())) {
            item.getPersistentData().remove(UNCLAIMED);
            RUBEDO.award(event.getPlayer());
        }
    }
}
