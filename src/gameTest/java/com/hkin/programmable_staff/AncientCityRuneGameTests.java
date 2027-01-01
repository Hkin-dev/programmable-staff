package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.RuneItem;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class AncientCityRuneGameTests {
    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void ancientCityRuneChests(GameTestHelper h) {
        var expected = new HashSet<>(List.of("rune_true_strike", "rune_magic_eater",
                "rune_alpha", "rune_gamma", "rune_tau", "rune_omega", "rune_mu", "rune_phi", "rune_zeta"));
        for (int n = 1; n <= 10; n++) {
            expected.add("rune_digit_" + n);
            expected.add("rune_digit_reverse_" + n);
        }
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = h.getBlockEntity(pos);
        for (var key : List.of(BuiltInLootTables.ANCIENT_CITY, BuiltInLootTables.ANCIENT_CITY_ICE_BOX,
                BuiltInLootTables.STRONGHOLD_LIBRARY)) {
            boolean city = key != BuiltInLootTables.STRONGHOLD_LIBRARY;
            var seen = new HashSet<String>();
            int trials = city ? 2048 : 128;
            int hits = 0, both = 0, templates = 0, withRune = 0;
            for (int seed = 1; seed <= trials; seed++) {
                chest.clearContent();
                chest.setLootTable(key, seed * 98791L);
                chest.unpackLootTable(null);
                int slot = -1, template = -1;
                boolean staff = false, vanilla = false;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    var stack = chest.getItem(i);
                    if (stack.isEmpty()) continue;
                    var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (id.getNamespace().equals("minecraft")) vanilla = true;
                    if (Exploration.of(stack).count() > 0) staff = true;
                    if (stack.is(ModItems.SLOT_UPGRADE.get())) {
                        h.assertTrue(city && template < 0 && stack.getCount() == 1, "Unexpected template " + key);
                        template = i;
                    }
                    if (!(stack.getItem() instanceof RuneItem rune)) continue;
                    h.assertTrue(slot < 0 && stack.getCount() == 1, "More than one loose rune");
                    h.assertTrue(city && expected.contains(id.getPath()) && stack.is(ModItems.ref(id.getPath()).get())
                            && rune.available() && !rune.recipe().craftable(), "Unexpected rune " + id + " at " + key);
                    seen.add(id.getPath());
                    slot = i;
                }
                if (template >= 0) {
                    templates++;
                    if (slot >= 0) withRune++;
                    h.assertTrue(vanilla, "Template replaced vanilla loot");
                    chest.removeItem(template, 1);
                    chest.unpackLootTable(null);
                    h.assertTrue(chest.getItem(template).isEmpty(), "Template refilled");
                }
                if (slot >= 0) {
                    hits++;
                    if (staff) both++;
                    h.assertTrue(vanilla, "Rune replaced vanilla loot");
                    chest.removeItem(slot, 1);
                    chest.unpackLootTable(null);
                    h.assertTrue(chest.getLootTable() == null && chest.getItem(slot).isEmpty(), "Chest refilled");
                }
            }
            LogUtils.getLogger().info("City rune check {} trials={} hits={} distinct={} withStaff={}",
                    key.location(), trials, hits, seen.size(), both);
            LogUtils.getLogger().info("Slot template {} trials={} hits={} withRune={}", key.location(), trials, templates, withRune);
            if (city) {
                h.assertTrue(templates > trials * .11 && templates < trials * .19 && withRune > 0, "Template odds " + templates);
                h.assertTrue(seen.equals(expected), "Incomplete city rune pool " + key + " " + seen);
                h.assertTrue(hits > trials * 0.25 && hits < trials * 0.35 && both > 0, "City roll " + key + " " + hits);
            }
        }
        chest.clearContent();
        h.succeed();
    }
}
