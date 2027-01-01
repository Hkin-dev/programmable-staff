package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.content.ContentRules;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Staff bonuses and rune-dependent eligibility. Vanilla resolves tool enchantment effects. */
public final class StaffEnchantments {
    private static final int MANA_PER_LEVEL = 50;

    private StaffEnchantments() {}

    // Compatibility is stack-specific. Keep vanilla's global enchantment sets intact.
    public static boolean allowsConflicts(ItemStack stack) {
        return stack.getItem() instanceof StaffItem && ContentRules.INSTANCE.allowConflictingStaffEnchantments();
    }

    static int manaBonus(ItemStack stack) {
        var enchantments = stack.getTagEnchantments();
        int levels = 0;
        for (var holder : enchantments.keySet()) {
            if (!StaffArcana.disabled(holder)) levels += enchantments.getLevel(holder);
        }
        return levels * MANA_PER_LEVEL;
    }

    static boolean supports(ItemStack stack, Holder<Enchantment> enchantment) {
        return enchantment.is(Enchantments.UNBREAKING) || enchantment.is(Enchantments.MENDING)
                || enchantment.is(Enchantments.VANISHING_CURSE) || enchantment.is(Enchantments.POWER)
                || enchantment.is(Enchantments.EFFICIENCY) || enchantment.is(Enchantments.INFINITY)
                || enchantment.is(Enchantments.QUICK_CHARGE) || enchantment.is(Enchantments.MULTISHOT)
                || enchantment.is(Enchantments.PIERCING) || enchantment.is(Enchantments.PUNCH)
                || enchantment.is(Enchantments.FLAME)
                || enchantment.is(Enchantments.SMITE) || enchantment.is(Enchantments.BANE_OF_ARTHROPODS)
                || (requiresTool(enchantment) && ToolRuneResolver.supportsEnchantment(stack, enchantment));
    }

    private static boolean requiresTool(Holder<Enchantment> enchantment) {
        return enchantment.is(Enchantments.FORTUNE) || enchantment.is(Enchantments.SILK_TOUCH)
                || enchantment.is(Enchantments.SHARPNESS) || enchantment.is(Enchantments.LOOTING)
                || enchantment.is(Enchantments.SWEEPING_EDGE) || enchantment.is(Enchantments.KNOCKBACK)
                || enchantment.is(Enchantments.FIRE_ASPECT);
    }

    static boolean active(ItemStack stack, Holder<Enchantment> enchantment) {
        if (StaffArcana.disabled(enchantment)) return false;
        // Keep both enchantments stored, but let the bound item reach the death-drop handler.
        if (enchantment.is(Enchantments.VANISHING_CURSE) && level(stack, StaffArcana.SOULBOUND) > 0) return false;
        return !requiresTool(enchantment) || ToolRuneResolver.supportsEnchantment(stack, enchantment);
    }

    // Hide dormant effects from gameplay, never from the stored item or its mana bonus.
    static ItemEnchantments activeEnchantments(ItemStack stack) {
        var stored = stack.getTagEnchantments();
        ItemEnchantments.Mutable filtered = null;
        for (var enchantment : stored.keySet()) {
            if (!active(stack, enchantment)) {
                if (filtered == null) filtered = new ItemEnchantments.Mutable(stored);
                filtered.set(enchantment, 0);
            }
        }
        return filtered == null ? stored : filtered.toImmutable();
    }

    public static int level(ItemStack stack, ResourceKey<Enchantment> key) {
        var enchantments = stack.getTagEnchantments();
        for (var holder : enchantments.keySet()) {
            if (holder.is(key) && !StaffArcana.disabled(holder)) return Math.min(enchantments.getLevel(holder), holder.value().getMaxLevel());
        }
        return 0;
    }

    /** Multishot reads two more spells from the root program, without copying any. */
    public static int castLimit(ItemStack stack, int base) {
        return level(stack, Enchantments.MULTISHOT) > 0 ? base + 2 : base;
    }

    public static boolean preservesRunes(ItemStack stack) {
        return level(stack, Enchantments.INFINITY) > 0;
    }

    private static int reducedTicks(int ticks, int levels) {
        return (ticks * (10 - levels) + 9) / 10;
    }

    static int chantTicks(ItemStack stack, int ticks) {
        return reducedTicks(ticks, level(stack, Enchantments.EFFICIENCY));
    }

    public static int cooldownTicks(ItemStack stack, int baseTicks) {
        return reducedTicks(baseTicks, level(stack, Enchantments.QUICK_CHARGE));
    }

    static int regenTenths(ItemStack stack, int base) {
        return base * (10 + level(stack, Enchantments.EFFICIENCY));
    }
}
