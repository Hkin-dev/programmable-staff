package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
import static com.hkin.programmable_staff.spell.ModifierRule.Directive.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** One cast, independent of held item state once the projectiles have left the staff. */
record RuneProgram(List<ResourceLocation> runes, List<ResourceLocation> remainingSlots, List<Integer> sources) {
    private record Use(int position, int slot) {}

    // Nested digits must resume both the position and direction of the interrupted read.
    private record Reader(int cursor, int step) {}

    // Copies share a physical slot with the original even when two slots have the same ID.
    static List<ResourceLocation> expand(List<ResourceLocation> slots, RandomSource shuffle) {
        return expand(slots, shuffle, null, null, null, ItemStack.EMPTY);
    }

    // A preview needs the physical source of each read, including repeated reads by digits.
    static List<ResourceLocation> orderedReads(List<ResourceLocation> slots, int limit, List<Integer> sources) {
        var expanded = expand(slots, null, null, sources, null, ItemStack.EMPTY);
        return expanded.subList(0, end(expanded, 0, limit));
    }

    private static List<ResourceLocation> expand(List<ResourceLocation> slots, RandomSource shuffle,
                                                  List<Use> uses, List<Integer> sources,
                                                  Player player, ItemStack held) {
        var settings = TrueNames.edits(held);
        int size = slots.size();
        int[] order = new int[size];
        for (int i = 0; i < size; i++) order[i] = i;
        if (shuffle != null) {
            for (int i = size - 1; i > 0; i--) {
                int j = shuffle.nextInt(i + 1);
                int swap = order[i];
                order[i] = order[j];
                order[j] = swap;
            }
        }
        // A digit or Greek letter gets one expansion per physical slot across all nested reads.
        boolean[] expanded = new boolean[size];
        var resume = new ArrayDeque<Reader>();
        var result = new ArrayList<ResourceLocation>(size);
        GreekCopies.Output copies = (id, source) -> {
            // Only normal reads below spend consumables, even when a copy points at that same slot.
            if (sources != null) sources.add(source);
            result.add(id);
        };
        int cursor = 0, step = 1;
        while (true) {
            if (cursor < 0 || cursor >= size) {
                if (resume.isEmpty()) break;
                var reader = resume.pop();
                cursor = reader.cursor();
                step = reader.step();
                continue;
            }
            // Only the outer reader is shuffled. Digits always address physical slots.
            int slot = resume.isEmpty() ? order[cursor] : cursor;
            cursor += step;
            var name = TrueNames.at(settings,slot);
            if (!TrueNames.enabled(name)) continue;
            var rune = slots.get(slot);
            if (expanded[slot] || StaffData.isEmptySlot(rune)) continue;
            var item = RuneItem.find(rune);
            if (item == null || !item.available() || item instanceof ToolRuneItem) continue;
            var rule = item instanceof ModifierRuneItem modifier ? modifier.rule() : null;
            if (rule != null && (rule.directive() == AUTO || rule.directive() == INACTIVE)) continue;
            if (rule != null && (rule.directive() == DIGIT || rule.directive() == REVERSE_DIGIT)) {
                expanded[slot] = true;
                resume.push(new Reader(cursor, step));
                step = TrueNames.get(name,"reverseRead",rule.directive() == DIGIT ? 0 : 1) == 0 ? 1 : -1;
                int index = TrueNames.get(name,"digit",rule.value());
                cursor = step == 1 ? index - 1 : size - index;
                continue;
            }
            if (rule != null && rule.directive().greek()) {
                expanded[slot] = true;
                GreekCopies.expand(rule.directive(), slot, slots, player, held, copies);
                continue;
            }
            if (uses != null && item instanceof SpellRuneItem spell && spell.isConsumable() && TrueNames.get(name,"consume",1)!=0) {
                uses.add(new Use(result.size(), slot));
            }
            if (sources != null) sources.add(slot);
            result.add(rune);
        }
        return List.copyOf(result);
    }

    // One sequence per layer. A second rune extends an unfinished pair by one spell.
    // Split pellets and free copies do not consume spell positions.
    static final class Pairing {
        private ModifierRuneItem rune;
        private int remaining;
        private boolean rear;

        void extend(ModifierRuneItem modifier) {
            if (remaining == 0) {
                remaining = 1;
                rear = false;
            }
            rune = modifier;
            remaining++;
        }

        ModifierRuneItem current() { return remaining > 0 ? rune : null; }

        boolean advance() {
            if (remaining == 0) return false;
            remaining--;
            boolean backwards = rear;
            rear = !rear;
            return backwards;
        }
    }

    // Count pending spells across this subtree. Each nested trigger consumes one
    // position and opens one, so only a non-trigger spell reduces the total.
    static int end(List<ResourceLocation> runes, int start, int count) {
        return end(runes, start, count, null);
    }

    static int end(List<ResourceLocation> runes, int start, int count, net.minecraft.nbt.CompoundTag settings) {
        int cursor = start;
        long pending = count;
        boolean periodic = false;
        while (cursor < runes.size() && pending > 0) {
            var rune = runes.get(cursor++);
            if (GreekCopies.isCopy(rune)) continue;
            var item = RuneItem.find(rune);
            if (item instanceof ModifierRuneItem modifier) {
                var rule = modifier.rule();
                var name = TrueNames.at(settings,cursor-1);
                if (rule.directive() == EXHAUST) {
                    int cap = TrueNames.get(name,"readLimit",0);
                    if (cap == 0) return runes.size();
                    pending = cap;
                }
                if (rule.directive() == MORE) pending += TrueNames.get(name,"more",rule.value());
                if (rule.directive() == FRONT_BACK) pending++;
                if (rule.directive() == PERIODIC) periodic = true;
            } else if (item instanceof SpellRuneItem spell && spell.available()) {
                if (!spell.isTrigger() && !(periodic && spell.definition().periodic())) pending--;
                periodic = false;
            }
        }
        return cursor;
    }

    static RuneProgram root(List<ResourceLocation> slots, int limit, RandomSource shuffle) {
        return root(slots, limit, shuffle, null, ItemStack.EMPTY);
    }

    static RuneProgram root(List<ResourceLocation> slots, int limit, RandomSource shuffle, Player player, ItemStack held) {
        var uses = new ArrayList<Use>();
        List<Integer> sources = new ArrayList<>();
        var expanded = expand(slots, shuffle, uses, sources, player, held);
        var edits = TrueNames.active(held) ? TrueNames.expand(held,sources) : null;
        var selected = expanded.subList(0, end(expanded, 0, limit, edits));
        // Pay for packed payloads at launch. Repeated reads clear the same physical slot.
        if (uses.isEmpty() || uses.getFirst().position() >= selected.size()) {
            return new RuneProgram(selected, slots, sources);
        }
        var remaining = new ArrayList<>(slots);
        var roll = Exploration.of(held);
        for (var use : uses) {
            if (use.position() >= selected.size()) break;
            if (!roll.fixed(use.slot())) remaining.set(use.slot(), StaffData.EMPTY_SLOT);
        }
        return new RuneProgram(selected, List.copyOf(remaining), sources);
    }
}
