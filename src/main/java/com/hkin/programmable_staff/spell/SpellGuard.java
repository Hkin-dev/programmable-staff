package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.UUID;

import static com.hkin.programmable_staff.spell.StaffCasting.*;

/** Protection belongs to the spell, never to the player's currently held staff. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SpellGuard {
    private SpellGuard() {}

    public static boolean isolated(Entity source) {
        return source.getTags().contains(TAG_SELF_ISOLATION);
    }

    public static UUID protectedCaster(Entity source) {
        if (source == null || !(isolated(source) || source.getTags().contains(TAG_SELF_PROTECTION))) return null;
        return casterUuid(source).orElse(null);
    }

    static void mark(Entity entity, UUID caster, boolean isolation) {
        if (caster == null) return;
        entity.addTag(TAG_CASTER_UUID_PREFIX + caster);
        entity.addTag(isolation ? TAG_SELF_ISOLATION : TAG_SELF_PROTECTION);
    }

    private static boolean blocks(Entity source, Entity target, boolean harmful) {
        if (source == null || target == null) return false;
        if (!isolated(source) && !(harmful && source.getTags().contains(TAG_SELF_PROTECTION))) return false;
        return source.getTags().contains(TAG_CASTER_UUID_PREFIX + target.getUUID());
    }

    public static boolean blocksHarm(Entity source, Entity target) {
        return blocks(source, target, true);
    }

    // Native arrows, fireballs, TNT and summoned creatures can deal damage outside
    // the staff impact handler. Check the actual source, including a mob's projectile.
    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        var victim = event.getEntity();
        if (!(victim instanceof Player)) return;
        var source = event.getSource();
        if (blocksHarm(source.getDirectEntity(), victim) || blocksHarm(source.getEntity(), victim))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        var blast = event.getExplosion();
        UUID caster = protectedCaster(blast.getDirectSourceEntity());
        if (caster == null) caster = protectedCaster(blast.getIndirectSourceEntity());
        if (caster == null) return;
        UUID excluded = caster;
        // Exclude before the impulse and player knockback packet are calculated.
        event.getAffectedEntities().removeIf(e -> excluded.equals(e.getUUID()));
    }

    @SubscribeEvent
    public static void lightning(EntityStruckByLightningEvent event) {
        if (blocksHarm(event.getLightning(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void targeting(LivingChangeTargetEvent event) {
        if (blocksHarm(event.getEntity(), event.getNewAboutToBeSetTarget())) event.setNewAboutToBeSetTarget(null);
    }

    @SubscribeEvent
    public static void effect(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Entity source = event.getEffectSource();
        boolean harmful = event.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
        if (blocks(source, victim, harmful) || source instanceof TraceableEntity trace && blocks(trace.getOwner(), victim, harmful))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
}
