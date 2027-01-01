package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.item.StaffEnchantments;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/** Immutable cast-time levels. Only the victim of each hit determines eligibility. */
public record SpellDamage(int power, int smite, int bane, SpellProgress.Trace trace) {
    public SpellDamage(int power, int smite, int bane) { this(power,smite,bane,null); }

    SpellDamage forCast(SpellProgress.Layer layer) {
        return layer==null ? this : new SpellDamage(power,smite,bane,layer.trace);
    }
    static final SpellDamage NONE = new SpellDamage(0, 0, 0);
    private static final String SMITE = "programmable_staff_smite_";
    private static final String BANE = "programmable_staff_bane_";

    static SpellDamage capture(ItemStack staff) {
        return new SpellDamage(StaffEnchantments.level(staff, Enchantments.POWER),
                StaffEnchantments.level(staff, Enchantments.SMITE),
                StaffEnchantments.level(staff, Enchantments.BANE_OF_ARTHROPODS));
    }

    static boolean isDamageTag(String tag) {
        return tag.startsWith(StaffCasting.TAG_POWER_PREFIX) || tag.startsWith(SMITE) || tag.startsWith(BANE);
    }

    void tag(Entity shot) {
        if (power > 0) shot.addTag(StaffCasting.TAG_POWER_PREFIX + power);
        if (smite > 0) shot.addTag(SMITE + smite);
        if (bane > 0) shot.addTag(BANE + bane);
    }

    public static SpellDamage read(Entity shot) {
        int power = 0, smite = 0, bane = 0;
        for (String tag : shot.getTags()) {
            if (tag.startsWith(StaffCasting.TAG_POWER_PREFIX)) power = level(tag, StaffCasting.TAG_POWER_PREFIX);
            else if (tag.startsWith(SMITE)) smite = level(tag, SMITE);
            else if (tag.startsWith(BANE)) bane = level(tag, BANE);
        }
        return (power | smite | bane) == 0 ? NONE : new SpellDamage(power, smite, bane);
    }

    private static int level(String tag, String prefix) {
        try {
            return Math.clamp(Integer.parseInt(tag, prefix.length(), tag.length(), 10), 0, 5);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public float amount(LivingEntity target, float base) {
        if (base <= 0 || this == NONE) return base;
        int levels = 0;
        if (smite > 0 && target.getType().is(EntityTypeTags.SENSITIVE_TO_SMITE)) levels += smite;
        if (bane > 0 && target.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) levels += bane;
        return base * (1f + power / 10f) + levels * ContentRules.INSTANCE.slayerDamagePerLevel();
    }

    static void afterProjectileHit(Entity shot, LivingEntity target) {
        if (target.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) {
            slow(target, Math.clamp(StaffCasting.intTagValue(shot, BANE, 0), 0, 5));
        }
    }

    private static void slow(LivingEntity target, int level) {
        if (level <= 0 || !target.isAlive()) return;
        int ticks = 30 + target.getRandom().nextInt(10 * (level - 1) + 1);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3));
    }

    // Player versus player rules apply only between distinct players.
    static boolean eligible(Entity caster, LivingEntity target) {
        if (!target.isAlive() || target.isSpectator() || TimeStop.frozen(target)) return false;
        if (!(target instanceof Player victim)) return true;
        return !victim.isCreative() && (victim == caster || caster instanceof Player player
                && victim.getServer().isPvpAllowed() && player.canHarmPlayer(victim));
    }

    // Rays and fields have no projectile for the incoming/post damage handlers.
    boolean hurt(LivingEntity target, DamageSource source, float base) {
        float before = target.getHealth();
        // Like Supernova, use magic for a self-hit. SpellProgress retains the caster trace.
        if (target instanceof Player && source.getEntity() == target && source.getDirectEntity() == target)
            source = target.damageSources().magic();
        boolean hit = SpellProgress.hurt(trace,target,source,amount(target,base));
        if (hit && bane > 0 && target.getHealth() < before
                && target.getType().is(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS)) slow(target, bane);
        return hit;
    }
}
