package com.hkin.programmable_staff;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.tab.ModTabs;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class LocalizationGameTests {
    @GameTest(template = "survival_qa_room")
    public static void registeredNamesAndRuneTextUseClientTranslations(GameTestHelper helper) throws IOException {
        var dictionaries = new ArrayList<JsonObject>();
        String locales = Objects.requireNonNull(System.getProperty("programmable_staff.testLocales"),
                "Missing release_locales in the GameTest launch configuration");
        for (String locale : locales.split(",")) {
            dictionaries.add(readLanguage(locale));
        }
        for (var entry : ModEntities.ENTITY_TYPES.getEntries()) {
            checkTranslation(helper, entry.get().getDescription(), dictionaries);
        }
        for (var entry : ModTabs.CREATIVE_TABS.getEntries()) {
            checkTranslation(helper, entry.get().getDisplayName(), dictionaries);
        }
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            var stack = item.getDefaultInstance();
            checkTranslation(helper, stack.getHoverName(), dictionaries);
            if (!ModItems.isRuneItem(item)) continue;

            var lines = new ArrayList<Component>();
            item.appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
            for (Component line : lines) checkTranslation(helper, line, dictionaries);

            if (item instanceof ModifierRuneItem modifier) {
                var stats = (TranslatableContents) lines.getLast().getContents();
                int ticks = StaffCasting.getModifierChantTicks(modifier.getModifierType());
                String signed = ticks > 0 ? "+" + ticks : Integer.toString(ticks);
                helper.assertTrue(stats.getKey().startsWith("tooltip.programmable_staff.modifier_stat.")
                        && signed.equals(stats.getArgs()[0]), "Wrong chant time for " + entry.getId());
                switch (modifier.getModifierType()) {
                    case "farsight_5" -> helper.assertTrue(List.of(stats.getArgs()).equals(List.of("+6", 72)),
                            "Farsight V lost its range");
                    case "wide_perception_5" -> helper.assertTrue(List.of(stats.getArgs()).equals(List.of("+9", 8, 30)),
                            "Wide Perception V lost its target count or cone angle");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void onlyLargeSpellsShowExperimentalWarnings(GameTestHelper helper) {
        var largeSpells = List.of(ModItems.RUNE_HEAVEN_GATE.get(), ModItems.RUNE_SCARLET_WASTES.get(),
                ModItems.RUNE_SUPERNOVA.get(), ModItems.RUNE_TIME_STOP.get());
        int warnings = 0;
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof SpellRuneItem rune)) continue;
            var lines = new ArrayList<Component>();
            rune.appendHoverText(rune.getDefaultInstance(), Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
            boolean experimental = largeSpells.contains(rune);
            String type = experimental ? "experimental" : "spell";
            helper.assertTrue(lines.size() == (experimental ? 5 : 4)
                    && lines.getFirst().getContents() instanceof TranslatableContents label
                    && label.getKey().equals("tooltip.programmable_staff.rune_type." + type),
                    "Wrong spell label for " + entry.getId());
            if (!experimental) continue;
            helper.assertTrue(lines.get(1).getContents() instanceof TranslatableContents risk
                    && risk.getKey().equals("tooltip.programmable_staff.risk." + rune.getRuneType())
                    && TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(lines.getFirst().getStyle().getColor())
                    && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(lines.get(1).getStyle().getColor()),
                    "Missing experimental warning for " + entry.getId());
            warnings++;
        }
        helper.assertTrue(warnings == largeSpells.size(), "A large spell is missing its warning");
        helper.succeed();
    }

    private static JsonObject readLanguage(String locale) throws IOException {
        String path = "/assets/" + ProgrammableStaff.MODID + "/lang/" + locale + ".json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                LocalizationGameTests.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static void checkTranslation(GameTestHelper helper, Component component, List<JsonObject> dictionaries) {
        helper.assertTrue(component.getContents() instanceof TranslatableContents, "Literal item text: " + component);
        var contents = (TranslatableContents) component.getContents();
        String key = contents.getKey();
        if (key.startsWith("effect.minecraft.")) {
            helper.assertTrue(Language.getInstance().has(key), "Unknown vanilla effect: " + key);
        } else {
            for (var dictionary : dictionaries) helper.assertTrue(dictionary.has(key), "Missing translation: " + key);
        }
        for (Object argument : contents.getArgs()) {
            if (argument instanceof Component child) checkTranslation(helper, child, dictionaries);
        }
    }
}
