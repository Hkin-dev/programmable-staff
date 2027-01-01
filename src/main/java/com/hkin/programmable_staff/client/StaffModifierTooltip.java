package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.spell.ProjectileModifiers;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.mojang.datafixers.util.Either;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Inventory preview of the hovered stack. Mana regeneration does not invalidate the program. */
final class StaffModifierTooltip {
    private static final String TITLE = "tooltip.programmable_staff.active_modifiers";
    private static final int MUTED = 0xA4ACBE;
    private record Key(StaffItem staff, List<ResourceLocation> slots, int limit, int rows, int index) {}
    private static Key current;
    private static List<List<Component>> pages = List.of();
    private static int page;

    static void reset() {
        current = null;
        pages = List.of();
        page = 0;
    }

    static void append(RenderTooltipEvent.GatherComponents event, StaffItem staff) {
        if (!Screen.hasShiftDown() || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)
                || screen.getSlotUnderMouse() == null) {
            reset();
            return;
        }
        var stack = event.getItemStack();
        var slots = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).runes();
        var lines = event.getTooltipElements();
        int room = Math.clamp(event.getScreenHeight() / 10 - lines.size() - 5, 2, 14);
        var key = new Key(staff, staff.physicalSlots(stack, slots),
                StaffEnchantments.castLimit(stack, staff.stats().castLimit()),
                room, screen.getSlotUnderMouse().index);
        if (!key.equals(current)) {
            current = key;
            page = 0;
            pages = build(key);
        }
        if (pages.isEmpty()) return;
        var title = Component.translatable(TITLE).withColor(MUTED);
        if (pages.size() > 1) title.append("  ↕ " + (page + 1) + "/" + pages.size());
        lines.add(Either.left(Component.empty()));
        lines.add(Either.left(title));
        for (var row : pages.get(page)) lines.add(Either.left(row));
    }

    private static List<List<Component>> build(Key key) {
        if (key.slots.stream().noneMatch(id -> ModifierRuneItem.ruleOf(id) != null)) return List.of();
        if (StaffCasting.hasZeta(key.slots)) {
            return List.of(List.of(Component.translatable(TITLE + ".zeta").withColor(0xDFE4EE)));
        }
        if (key.staff.stats().shuffleRunes()) {
            if (key.slots.stream().map(SpellRuneItem::resolve).noneMatch(s -> s != null && !s.isExperimental())) return List.of();
            return List.of(List.of(Component.translatable(TITLE + ".shuffled").withColor(0xDFE4EE)));
        }
        var shots = ProjectileModifiers.forCast(key.slots, key.limit);
        if (shots.stream().allMatch(shot -> shot.modifiers().isEmpty())) return List.of();
        var result = new ArrayList<List<Component>>();
        List<Component> rows = new ArrayList<>();
        int number = 1;
        for (var shot : shots) {
            String range = shot.count() == 1 ? Integer.toString(number) : number + "–" + (number + shot.count() - 1);
            number += shot.count();
            var header = Component.literal(range + ". ").withColor(MUTED)
                    .append(Component.translatable(shot.spell().getDescriptionId()).withColor(0xDFE4EE));
            if (shot.virtualRange() > 0) header.append(Component.literal("  ≈ " + shot.virtualRange() + " m").withColor(0x7BD9F6));
            var counts = new LinkedHashMap<ModifierRuneItem, Integer>();
            for (var mod : shot.modifiers()) counts.merge(mod, 1, Integer::sum);
            // Keep each projectile with its list. Repeat its heading if one list spans pages.
            if (!rows.isEmpty() && rows.size() + 1 + Math.max(1, counts.size()) > key.rows) {
                result.add(rows);
                rows = new ArrayList<>();
            }
            rows.add(header);
            if (counts.isEmpty()) rows.add(Component.literal("   —").withColor(MUTED));
            for (var entry : counts.entrySet()) {
                if (rows.size() >= key.rows) {
                    result.add(rows);
                    rows = new ArrayList<>();
                    rows.add(header);
                }
                var line = Component.literal("   ").append(Component.translatable(entry.getKey().getDescriptionId()))
                        .withColor(0x84DFD4);
                if (entry.getValue() > 1) line.append(" ×" + entry.getValue());
                rows.add(line);
            }
        }
        result.add(rows);
        return result;
    }

    static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        if (pages.size() < 2 || !Screen.hasShiftDown() || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || !screen.getMenu().getCarried().isEmpty()) return;
        var slot = screen.getSlotUnderMouse();
        if (slot == null || slot.index != current.index || !slot.getItem().is(current.staff)) return;
        double delta = event.getScrollDeltaY() != 0 ? event.getScrollDeltaY() : event.getScrollDeltaX();
        if (delta == 0) return;
        page = Math.clamp(page + (delta < 0 ? 1 : -1), 0, pages.size() - 1);
        event.setCanceled(true);
    }
}
