package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static com.hkin.programmable_staff.spell.ModifierRule.Directive.*;

/** Resolve the reference once before packing. A carried copy never re-reads the player's inventory. */
final class GreekCopies {
    private GreekCopies() {}

    // Internal instruction, never an item. It survives the existing payload codec but does not
    // advance the spell counter, claim a trigger payload or enter the spell-copy history.
    private static final String PREFIX = "cast_copy/";

    static boolean isCopy(ResourceLocation id) {
        return id.getPath().startsWith(PREFIX);
    }

    static SpellRuneItem spell(ResourceLocation id) {
        if (isCopy(id)) id = id.withPath(id.getPath().substring(PREFIX.length()));
        return SpellRuneItem.resolve(id);
    }

    interface Output {
        void add(ResourceLocation id, int source);
    }

    static void expand(ModifierRule.Directive letter, int position, List<ResourceLocation> slots,
                       Player player, ItemStack held, Output out) {
        var settings = TrueNames.edits(held);
        var name = TrueNames.at(settings,position);
        int filter = TrueNames.get(name,"filter",0);
        int skip = TrueNames.get(name,"skip",0);
        if (letter == ZETA) {
            if (player != null) {
                var borrowed = borrow(player, held, filter);
                if (borrowed != null) emit(borrowed, -1, out);
            }
            return;
        }
        int start = switch (letter) {
            case GAMMA -> slots.size() - 1;
            case TAU -> position + 1;
            default -> 0;
        };
        int count = switch (letter) {
            case ALPHA, GAMMA -> 1;
            case TAU -> 2;
            default -> slots.size();
        };
        count = TrueNames.get(name,"copies",count);
        if (count == 0) count = slots.size();
        for (int i = start; i >= 0 && i < slots.size() && count > 0; i += letter == GAMMA ? -1 : 1) {
            var id = slots.get(i);
            var item = RuneItem.find(id);
            if (!eligible(item)) continue;
            if (letter == MU && !(item instanceof ModifierRuneItem)) continue;
            if (letter == PHI && !(item instanceof SpellRuneItem spell && !spell.isExperimental())) continue;
            if (!TrueNames.enabled(TrueNames.at(settings,i)) || !matches(item,filter)) continue;
            if (skip-- > 0) continue;
            emit(id, TrueNames.get(name,"inherit",1) == 0 ? -1 : i, out);
            count--;
        }
    }

    private static void emit(ResourceLocation id, int source, Output out) {
        out.add(SpellRuneItem.resolve(id) == null ? id : id.withPrefix(PREFIX), source);
    }

    // Passives, reader instructions and other copies never become new copy targets.
    private static boolean eligible(RuneItem item) {
        if (item == null || !item.available()) return false;
        if (item instanceof ModifierRuneItem mod) {
            if (mod.rule().target() != null) return false;
            return switch (mod.rule().directive()) {
                case APPLY, HOMING, PERIODIC -> true;
                default -> false;
            };
        }
        return item instanceof SpellRuneItem;
    }

    private static boolean matches(RuneItem item, int filter) {
        return filter == 0 || (filter == 1 ? item instanceof SpellRuneItem : item instanceof ModifierRuneItem);
    }

    private static ResourceLocation borrow(Player player, ItemStack held, int filter) {
        var inventory = player.getInventory();
        ResourceLocation chosen = null;
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var other = inventory.getItem(i);
            if (other == held || !(other.getItem() instanceof StaffItem)) continue;
            var data = other.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
            var settings = TrueNames.edits(other);
            int slot = 0;
            for (var id : data.runes()) {
                if (TrueNames.enabled(TrueNames.at(settings,slot++)) && eligible(RuneItem.find(id)) && matches(RuneItem.find(id),filter) && player.getRandom().nextInt(++count) == 0) chosen = id;
            }
        }
        return chosen;
    }
}
