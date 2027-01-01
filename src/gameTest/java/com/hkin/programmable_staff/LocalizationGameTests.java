package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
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
            if (!(item instanceof RuneItem rune)) continue;

            var compact = new ArrayList<Component>();
            item.appendHoverText(stack, Item.TooltipContext.of(helper.getLevel()), compact, TooltipFlag.NORMAL);
            var lines = new ArrayList<Component>();
            rune.appendRuneTooltip(lines, true);
            for (Component line : compact) checkTranslation(helper, line, dictionaries);
            for (Component line : lines) checkTranslation(helper, line, dictionaries);
            helper.assertTrue(key(compact.getLast()).equals("tooltip.programmable_staff.details")
                    && !key(lines.getLast()).equals("tooltip.programmable_staff.details")
                    && lines.subList(0, compact.size() - 1).equals(compact.subList(0, compact.size() - 1)),
                    "Shift should keep the summary and replace the hint for " + entry.getId());
            if (rune instanceof ToolRuneItem tool) {
                String toolName = tool.referenceStack().getItem().getDescriptionId();
                var ability = (TranslatableContents) compact.get(1).getContents();
                String abilityKey = switch (tool.toolKind()) {
                    case SWORD -> "melee";
                    case AXE -> "axe";
                    default -> "mining";
                };
                helper.assertTrue(ability.getKey().equals("tooltip.programmable_staff.tool_rune." + abilityKey)
                        && ability.getArgs().length == 1 && ability.getArgs()[0] instanceof Component name
                        && key(name).equals(toolName), "Wrong tool in rune description " + entry.getId());
                boolean utility = switch (tool.toolKind()) {
                    case AXE, HOE, SHOVEL -> true;
                    default -> false;
                };
                helper.assertTrue(lines.size() == (utility ? 5 : 4)
                        && (!utility || key(lines.getLast()).equals("tooltip.programmable_staff.tool_rune.use." + tool.toolKind().id())),
                        "Missing tool attributes " + entry.getId());
                continue;
            }
            int ticks = rune.cost().chantTicks();
            String signed = (ticks > 0 ? "+" : "") + seconds(ticks);
            helper.assertTrue(key(lines.getLast()).equals("tooltip.programmable_staff.cost")
                    && arguments(lines.getLast()).equals(List.of(Integer.toString(rune.cost().mana()), signed)),
                    "Wrong chant time or cost for " + entry.getId());
            if (rune instanceof ModifierRuneItem modifier) {
                helper.assertTrue(rune.cost().mana() == StaffCasting.getManaCost(List.of(entry.getId())),
                        "Incorrect modifier price " + entry.getId());
                switch (modifier.getModifierType()) {
                    case "split_two", "split_three", "split_ten" -> {
                        helper.assertTrue(key(lines.get(2)).endsWith(".split_step") && arguments(lines.get(2)).equals(List.of("5")),
                                "Missing split step " + entry.getId());
                        var angles = lines.stream().filter(c -> key(c).endsWith(".split_variant"))
                                .map(c -> arguments(c).get(1)).toList();
                        helper.assertTrue(angles.containsAll(List.of("3.5", "6.5", "2")), "Missing split angles " + angles);
                    }
                    case "speed_boost", "speed_reduce" -> {
                        String expected = modifier.getModifierType().equals("speed_boost") ? "5" : "4";
                        helper.assertTrue(arguments(lines.get(1)).equals(List.of(expected)), "Speed adjustment in m/s " + entry.getId());
                    }
                    case "cooldown_reduce" -> helper.assertTrue(arguments(lines.get(1)).equals(List.of("1")), "Cooldown seconds");
                    case "farsight_5" -> helper.assertTrue(arguments(lines.get(1)).equals(List.of("72")),
                            "Farsight V lost its range");
                    case "wide_perception_5" -> helper.assertTrue(arguments(lines.get(1)).equals(List.of("8", "30")),
                            "Wide Perception V lost its target count or cone angle");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void triggerPricesAndTooltips(GameTestHelper helper) {
        var ids = new java.util.HashMap<String, net.minecraft.resources.ResourceLocation>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof SpellRuneItem spell) ids.put(spell.getRuneType(), entry.getId());
        }
        int variants = 0;
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof SpellRuneItem spell) || spell.definition().creature() != null) continue;
            var id = entry.getId();
            var slots = List.of(id);
            int mana = StaffCasting.getManaCost(slots);
            int chant = StaffCasting.getChantTicks(slots, 1) - 10;
            String type = spell.getRuneType();
            for (String suffix : List.of("_collision", "_timer", "_expire")) {
                if (!type.endsWith(suffix)) continue;
                var base = List.of(ids.get(type.substring(0, type.length() - suffix.length())));
                helper.assertTrue(mana == StaffCasting.getManaCost(base) + 5
                        && chant == StaffCasting.getChantTicks(base, 1) - 10, "Trigger cost " + id);
                variants++;
            }
            var lines = new ArrayList<Component>();
            spell.appendRuneTooltip(lines, true);
            helper.assertTrue(arguments(lines.getLast()).equals(List.of(Integer.toString(mana), "+" + seconds(chant))),
                    "Spell cost or chant " + id);
            var def = spell.definition();
            if (spell.isExperimental()) {
                helper.assertTrue(key(lines.get(4)).endsWith(".primary") && key(lines.get(5)).endsWith(".secondary"),
                        "Field tooltip " + id);
            } else {
                var args = arguments(lines.get(1));
                helper.assertTrue(Float.parseFloat(args.get(0)) == def.damage()
                        && Math.abs(Double.parseDouble(args.get(1)) - def.speed() * 20) < 1e-8, "Spell damage or initial speed in m/s " + id);
                var expected = switch (def.kind()) {
                    case "lightsaber" -> List.of("5");
                    case "tnt" -> List.of(seconds(def.lifetimeTicks()), String.valueOf(def.radius()));
                    default -> List.of(seconds(def.lifetimeTicks()));
                };
                helper.assertTrue(arguments(lines.get(lines.size() - 2)).equals(expected),
                        "Projectile time in seconds, range or radius " + id);
                if (def.kind().equals("black_hole")) {
                    helper.assertTrue(key(lines.get(2)).endsWith(".terrain_warning")
                            && TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(lines.get(2).getStyle().getColor()),
                            "Missing terrain warning " + id);
                }
            }
        }
        helper.assertTrue(variants >= 33, "All 11 families and three triggers");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void onlyLargeSpellsShowExperimentalWarnings(GameTestHelper helper) {
        var largeSpells = List.of(ContentFixtures.RUNE_HEAVEN_GATE.get(), ContentFixtures.RUNE_SCARLET_WASTES.get(),
                ContentFixtures.RUNE_SUPERNOVA.get(), ContentFixtures.RUNE_TIME_STOP.get(),
                ModItems.ref("rune_solar_descent").get(), ModItems.ref("rune_permafrost").get(),
                ModItems.ref("rune_skyfall").get(), ModItems.ref("rune_star_blades").get());
        int warnings = 0;
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof SpellRuneItem rune)) continue;
            var lines = new ArrayList<Component>();
            rune.appendHoverText(rune.getDefaultInstance(), Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
            boolean consumable = java.util.Set.of("tnt", "black_hole").contains(rune.definition().kind());
            helper.assertTrue(rune.isConsumable() == consumable &&
                    lines.stream().anyMatch(line -> key(line).endsWith(".consumable")) == consumable,
                    "Wrong consumption hint " + entry.getId());
            boolean experimental = largeSpells.contains(rune);
            String type = "spell";
            helper.assertTrue(lines.size() >= (experimental ? 5 : 3)
                    && lines.getFirst().getContents() instanceof TranslatableContents label
                    && label.getKey().equals("tooltip.programmable_staff.rune_type." + type),
                    "Wrong spell label for " + entry.getId());
            if (!experimental) continue;
            helper.assertTrue(lines.get(2).getContents() instanceof TranslatableContents risk
                    && risk.getKey().equals("tooltip.programmable_staff.risk." + rune.getRuneType())
                    && TextColor.fromLegacyFormat(ChatFormatting.GOLD).equals(lines.get(1).getStyle().getColor())
                    && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(lines.get(2).getStyle().getColor()),
                    "Missing experimental warning for " + entry.getId());
            warnings++;
        }
        helper.assertTrue(warnings == largeSpells.size(), "A large spell is missing its warning");
        helper.succeed();
    }

    private static String key(Component line) {
        return ((TranslatableContents) line.getContents()).getKey();
    }

    private static List<String> arguments(Component line) {
        return java.util.Arrays.stream(((TranslatableContents) line.getContents()).getArgs())
                .map(arg -> ((Component) arg).getString()).toList();
    }

    private static String seconds(int ticks) {
        return java.math.BigDecimal.valueOf(ticks).divide(java.math.BigDecimal.valueOf(20)).toPlainString();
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
        if (key.startsWith("effect.minecraft.") || key.startsWith("item.minecraft.")) {
            helper.assertTrue(Language.getInstance().has(key), "Unknown vanilla translation: " + key);
        } else {
            for (var dictionary : dictionaries) helper.assertTrue(dictionary.has(key), "Missing translation: " + key);
        }
        for (Object argument : contents.getArgs()) {
            if (argument instanceof Component child) {
                if (child.getContents() instanceof TranslatableContents) checkTranslation(helper, child, dictionaries);
                else helper.assertTrue(child.getString().equals("[Shift]") || child.getString().matches("[+0-9.-]+"),
                        "Untranslated text argument: " + child);
            }
        }
    }
}
