package com.hkin.programmable_staff.content;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;

import java.util.*;

/** Inputs shared by the registration and recipe generators. */
public record ContentRules(String creativeIcon, String runeBase, int triggerMana, float slayerDamagePerLevel,
                           boolean staffPriorWorkPenalty, boolean allowConflictingStaffEnchantments,
                           Item runeUpgradeCorner, List<ItemLike> runeUpgradeSteps,
                           Item collisionIngredient,
                           Item timerIngredient, Pattern template, int maxUpgrades, List<Expansion> slots) {
    public record Expansion(String id, String staff, Item material, int requires) {}
    public record Pattern(List<String> pattern, Map<Character, ItemLike> keys, Item unlock, String criterion) {
        public static Pattern read(Definition row) {
            var lines = row.strings("pattern");
            if (lines.isEmpty() || lines.size() > 3 || lines.getFirst().length() > 3
                    || lines.stream().anyMatch(s -> s.length() != lines.getFirst().length()))
                throw row.error("Invalid crafting grid");
            var symbols = row.child("keys");
            Map<Character, ItemLike> keys = new LinkedHashMap<>();
            for (var symbol : symbols.keys()) {
                if (symbol.length() != 1 || symbol.isBlank()) throw symbols.error("Invalid symbol " + symbol);
                keys.put(symbol.charAt(0), symbols.ingredient(symbols.text(symbol)));
            }
            var used = new HashSet<Character>();
            for (String line : lines) for (char ch : line.toCharArray()) if (ch != ' ') used.add(ch);
            if (!used.equals(keys.keySet())) throw row.error("Crafting grid and keys disagree");
            var result = new Pattern(lines, Map.copyOf(keys), row.vanilla("unlock"), row.text("criterion"));
            row.finish();
            return result;
        }
    }

    public static final ContentRules INSTANCE = read();

    private static ContentRules read() {
        var row = Definition.file("rules");
        var slots = new ArrayList<Expansion>();
        int maxUpgrades = row.positive("maxUpgrades");
        Set<String> ids = new HashSet<>();
        for (var entry : row.list("slots")) {
            var slot = new Expansion(entry.text("id"), entry.text("staff"), entry.vanilla("material"), entry.integer("requires"));
            if (slot.requires() < 0 || slot.requires() >= maxUpgrades || !ids.add(slot.id()))
                throw entry.error("Invalid or duplicate expansion " + slot.id());
            slots.add(slot);
            entry.finish();
        }
        float slayerDamage = (float) row.number("slayerDamagePerLevel");
        if (slayerDamage < 0) throw row.error("Negative slayerDamagePerLevel");
        var rules = new ContentRules(row.text("creativeIcon"), row.text("runeBase"), row.integer("triggerMana"), slayerDamage,
                row.flag("staffPriorWorkPenalty"), row.flag("allowConflictingStaffEnchantments"),
                row.vanilla("runeUpgradeCorner"), row.strings("runeUpgradeSteps").stream().map(row::ingredient).toList(),
                row.vanilla("collisionIngredient"), row.vanilla("timerIngredient"),
                Pattern.read(row.child("template")), maxUpgrades, List.copyOf(slots));
        row.finish();
        return rules;
    }
}
