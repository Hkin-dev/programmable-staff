package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

public final class StaffArcana {
    public static final ResourceKey<Enchantment> BLOOD_PACT = key("blood_pact");
    public static final ResourceKey<Enchantment> SOULBOUND = key("soulbound");
    public static final ResourceKey<Enchantment> BATTLE_FOCUS = key("battle_focus");
    public static final ResourceKey<Enchantment> MANA_BARRIER = key("mana_barrier");
    public static final List<ResourceKey<Enchantment>> ALL =
            List.of(BLOOD_PACT, SOULBOUND, BATTLE_FOCUS, MANA_BARRIER);

    private StaffArcana() {}

    // An empty direct item set keeps saved enchantments readable without enabling gameplay.
    public static boolean disabled(Holder<Enchantment> holder) {
        return holder.unwrapKey().filter(key -> key.location().getNamespace().equals(ProgrammableStaff.MODID)).isPresent()
                && holder.value().definition().supportedItems() instanceof net.minecraft.core.HolderSet.Direct<?> items
                && items.size() == 0;
    }

    private static ResourceKey<Enchantment> key(String id) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id));
    }

    // Health is measured in half-hearts. Blood pays only a shortfall, never fills the staff.
    public static int bloodReserve(ItemStack stack, LivingEntity caster) {
        int rate = 10 * StaffEnchantments.level(stack, BLOOD_PACT);
        return rate * Math.max(0, (int) caster.getHealth() - 1);
    }

    public static int bloodCost(ItemStack stack, LivingEntity caster, int missing) {
        if (missing <= 0) return 0;
        int rate = 10 * StaffEnchantments.level(stack, BLOOD_PACT);
        if (rate == 0) return -1;
        int health = (missing + rate - 1) / rate;
        return caster.getHealth() - health >= 1 ? health : -1;
    }

    public static int focus(Player player) {
        var stack = player.getUseItem();
        if (!(stack.getItem() instanceof StaffItem staff) || StaffItem.isExhausted(stack)) return 0;
        int level = StaffEnchantments.level(stack, BATTLE_FOCUS);
        if (level == 0) return 0;
        int elapsed = staff.activeChantTicks(player, stack, player.getTicksUsingItem());
        return elapsed > 0 && elapsed <= staff.chantDurationTicks(stack) ? level : 0;
    }
}
