package com.hkin.programmable_staff.content;

import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class StaffCatalog {
    public record Upgrade(String from, Item material) {}
    public record Entry(String id, StaffItem.StaffStats stats, Rarity rarity, StaffItem.Traits traits,
                        ContentRules.Pattern craft, Upgrade upgrade) {
        StaffItem create() {
            return new StaffItem(new Item.Properties().stacksTo(1).durability(stats.durability()).rarity(rarity), stats, traits);
        }
    }

    private static final Map<String, Entry> entries = new LinkedHashMap<>();

    // One-based appearance numbers are persisted on loot. Keep the legacy item ids for saves and mesh paths.
    private static List<String> appearances = List.of();

    public static int appearanceCount() { return appearances.size(); }

    public static String meshId(int appearance, String fallback) {
        return appearance > 0 && appearance <= appearances.size() ? appearances.get(appearance - 1) : fallback;
    }

    private StaffCatalog() {}
    public static Collection<Entry> entries() { return Collections.unmodifiableCollection(entries.values()); }

    public static void register() {
        var root = Definition.file("staffs");
        var numbered = new TreeMap<Integer, String>();
        for (var row : root.list("items")) {
            var id = row.text("id");
            var stats = new StaffItem.StaffStats(row.positive("mana"), row.integer("regen"),
                    row.integer("cooldown"), row.positive("slots"), row.positive("durability"),
                    row.positive("casts"), row.number("speed"), row.flag("shuffle", false),
                    "tooltip.programmable_staff.staff_role." + row.text("role"));
            if (stats.castSpeed() <= 0 || stats.manaRegenPerSecond() < 0 || stats.cooldownSeconds() < 0)
                throw row.error("Invalid staff speed, regeneration or cooldown");
            var thumbnail = row.text("thumbnail", "{id}_thumbnail");
            var traits = new StaffItem.Traits(row.flag("visible", false), row.has("repair") ? row.vanilla("repair") : null,
                    path -> thumbnail.replace("{id}", path));
            var craft = row.has("craft") ? ContentRules.Pattern.read(row.child("craft")) : null;
            Upgrade upgrade = null;
            if (row.has("upgrade")) {
                if (craft != null) throw row.error("Choose one recipe per staff");
                var recipe = row.child("upgrade");
                upgrade = new Upgrade(recipe.text("from"), recipe.vanilla("material"));
                recipe.finish();
            }
            if (row.has("appearance")) {
                if (traits.showInCreative() || craft != null || upgrade != null)
                    throw row.error("Numbered appearances must stay out of progression");
                if (numbered.putIfAbsent(row.positive("appearance"), id) != null)
                    throw row.error("Duplicate appearance number");
            }
            add(new Entry(id, stats, row.rarity(), traits, craft, upgrade));
            row.finish();
        }
        readNumbered(root.list("numbered"), numbered);
        if (numbered.isEmpty() || numbered.firstKey() != 1 || numbered.lastKey() != numbered.size())
            throw root.error("Appearance numbers must be consecutive from 1");
        appearances = List.copyOf(numbered.values());
        root.finish();
        require(ContentRules.INSTANCE.creativeIcon());
        for (var slot : ContentRules.INSTANCE.slots()) require(slot.staff());
        for (var item : entries.values()) {
            Set<String> path = new LinkedHashSet<>();
            for (Entry step = item; step.upgrade() != null; step = require(step.upgrade().from())) {
                if (!path.add(step.id())) throw new IllegalArgumentException("Cyclic staff upgrade " + path);
            }
            ModItems.register(item.id(), item::create);
        }
    }

    private static void add(Entry entry) {
        if (entries.putIfAbsent(entry.id(), entry) != null)
            throw new IllegalArgumentException("Duplicate staff " + entry.id());
    }

    private static Entry require(String key) {
        var entry = entries.get(key);
        if (entry == null) throw new IllegalArgumentException("Unknown staff " + key);
        return entry;
    }

    private static void readNumbered(List<Definition> rows, Map<Integer, String> numbered) {
        var bands = new TreeMap<Integer, Entry>();
        for (var row : rows) {
            int upper = row.integer("through", Integer.MAX_VALUE);
            if (upper < 1 || bands.putIfAbsent(upper, require(row.text("stats"))) != null)
                throw row.error("Invalid or duplicate upper bound");
            row.finish();
        }
        var in = StaffCatalog.class.getResourceAsStream("/programmable_staff/numbered_staffs.txt");
        if (in == null) throw new IllegalStateException("Missing numbered staff index");
        try (var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String id : reader.lines().toList()) {
                int index = Integer.parseInt(id.substring(id.lastIndexOf('_') + 1));
                if (numbered.putIfAbsent(index, id) != null)
                    throw new IllegalArgumentException("Duplicate appearance number for " + id);
                var band = bands.ceilingEntry(index);
                if (band == null) throw new IllegalArgumentException("No stat template for " + id);
                var template = band.getValue();
                add(new Entry(id, template.stats(), template.rarity(), StaffItem.Traits.NUMBERED, null, null));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
