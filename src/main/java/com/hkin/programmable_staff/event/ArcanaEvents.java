package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.spell.TrueNames;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.StaffArcana;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ArcanaEvents {
    private static final int MANA_PER_DAMAGE = 10;
    private static final String BOUND = "programmable_staff:bound_staves";

    private ArcanaEvents() {}

    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()
                || event.getNewDamage() <= 0 || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || event.getSource().is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) return;
        float damage = event.getNewDamage();
        int focus = StaffArcana.focus(player);
        if (focus > 0) {
            damage *= (10 - focus) / 10f;
            event.setNewDamage(damage);
        }
        // Charge only one held staff, and only for damage left after focus.
        for (var stack : player.getHandSlots()) {
            if (!(stack.getItem() instanceof StaffItem staff) || StaffItem.isExhausted(stack)) continue;
            int rank = StaffEnchantments.level(stack, StaffArcana.MANA_BARRIER);
            if (rank == 0) continue;
            var data = staff.resolveData(stack, player.level());
            if (TrueNames.active(stack)) {
                event.setNewDamage(damage * (10-rank) / 10f);
                if (focus>0) StaffProgress.give(player,"defense");
                return;
            }
            if (data.mana() <= 0) continue;
            float absorb = Math.min(damage * rank / 10f, data.mana() / (float) MANA_PER_DAMAGE);
            int cost = Math.min(data.mana(), (int) Math.ceil(absorb * MANA_PER_DAMAGE));
            stack.set(ModDataComponents.STAFF_DATA.get(), data.withMana(data.mana() - cost, data.lastRegenTick()));
            event.setNewDamage(damage - absorb);
            if (focus>0 && absorb>0) StaffProgress.give(player,"defense");
            return;
        }
    }

    public static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Player player) {
            int rank = StaffArcana.focus(player);
            if (rank > 0) event.setStrength(event.getStrength() * (5 - rank) / 5f);
        }
    }

    // Move only actual drops, so cancelled deaths and keepInventory need no special restore path.
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        var saved = player.getPersistentData().getList(BOUND, Tag.TAG_COMPOUND);
        var it = event.getDrops().iterator();
        while (it.hasNext()) {
            var stack = it.next().getItem();
            if (stack.getItem() instanceof StaffItem && StaffEnchantments.level(stack, StaffArcana.SOULBOUND) > 0) {
                saved.add(stack.save(player.registryAccess()));
                it.remove();
            }
        }
        if (!saved.isEmpty()) player.getPersistentData().put(BOUND, saved);
    }

    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || event.getEntity().level().isClientSide()) return;
        var old = event.getOriginal().getPersistentData();
        var saved = old.getList(BOUND, Tag.TAG_COMPOUND);
        if (saved.isEmpty()) return;
        var player = event.getEntity();
        var inventory = player.getInventory();
        old.remove(BOUND);
        for (var tag : saved) {
            var stack = ItemStack.parse(player.registryAccess(), tag).orElseThrow();
            if (stack.getTagEnchantments().keySet().stream().anyMatch(e -> e.is(net.minecraft.world.item.enchantment.Enchantments.VANISHING_CURSE)))
                StaffProgress.give(player,"bound");
            if (inventory.getFreeSlot() == -1 && inventory.getItem(40).isEmpty()) inventory.setItem(40, stack);
            else inventory.placeItemBackInInventory(stack, false);
        }
    }
}
