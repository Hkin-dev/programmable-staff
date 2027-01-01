package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.UUID;
import java.util.function.Supplier;

/** Vanilla projectiles don't sync command tags, and clients don't know who lit a TNT block.
 * Send a transient visual marker once on tracking, including for restored projectiles. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public record SpellFlight(UUID caster, boolean magicArrow) {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ProgrammableStaff.MODID);
    private static final StreamCodec<RegistryFriendlyByteBuf, SpellFlight> CODEC = StreamCodec.of(
            (buf, flight) -> { buf.writeUUID(flight.caster); buf.writeBoolean(flight.magicArrow); },
            buf -> new SpellFlight(buf.readUUID(), buf.readBoolean()));
    public static final Supplier<AttachmentType<SpellFlight>> MARK = TYPES.register("spell_flight",
            () -> AttachmentType.builder(() -> new SpellFlight(new UUID(0, 0), false)).sync(CODEC).build());

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel().isClientSide() || !(entity instanceof LargeFireball
                || entity instanceof PrimedTnt || entity instanceof AbstractArrow)) return;
        StaffCasting.casterUuid(entity).ifPresent(caster -> entity.setData(MARK,
                new SpellFlight(caster, entity.getTags().contains(StaffCasting.TAG_MAGIC_ARROW))));
    }
}
