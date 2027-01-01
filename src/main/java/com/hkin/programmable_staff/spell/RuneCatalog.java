package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.content.Definition;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneRecipe;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.*;

import static com.hkin.programmable_staff.item.RuneRecipe.*;
import static com.hkin.programmable_staff.spell.StaffCasting.*;

/** One declaration binds registration, price, recipe, reader and execution. */
public final class RuneCatalog {
    private RuneCatalog() {}

    private static final Set<String> SPELL_TYPES = new HashSet<>();
    private static final Map<String, ProjectileDef> BASES = new HashMap<>();
    private static final Map<String, Holder<MobEffect>> EFFECTS = new HashMap<>();
    private static final Map<String, DeferredItem<Item>> SUMMONS = new HashMap<>();

    private static final Map<String, DeferredItem<Item>> ICONS = new HashMap<>();

    public static Item projectileIcon(String behavior) {
        var icon = ICONS.get(behavior);
        return icon == null ? net.minecraft.world.item.Items.AIR : icon.get();
    }

    public static void bootstrap() {
        for (var row : Definition.entries("spells")) readSpell(row);
        ModItems.ref(ContentRules.INSTANCE.runeBase());
        Set<String> types = new HashSet<>();
        var modifiers = new LinkedHashMap<String, Definition>();
        for (var row : Definition.entries("modifiers")) {
            String id = row.text("id");
            if (modifiers.putIfAbsent(id, row) != null) throw row.error("Duplicate modifier " + id);
        }
        var recipes = modifierRecipes(modifiers);
        for (var entry : modifiers.entrySet()) {
            String id = entry.getKey();
            var row = entry.getValue();
            String type = row.text("type");
            if (!types.add(type)) throw row.error("Duplicate modifier type " + type);
            var rarity = row.rarity();
            var cost = cost(row);
            String stat = row.text("stat");
            var recipe = recipes.get(id);
            var expected = row.has("status") ? Shape.STATUS : Shape.RING;
            if (recipe.craftable() && (recipe.shape() != expected || recipe.count() != 1))
                throw row.error("Modifier recipes must fill all nine slots and yield one rune using " + expected);
            var rule = ModifierRule.compile(row, EFFECTS);
            row.finish();
            ModItems.register(id, () -> new ModifierRuneItem(props(rarity), type, cost, rule, stat, recipe));
        }
        readSummons(Definition.file("summons"));
        readTools(Definition.file("tools"));
        Definition.checkReferences();
        SPELL_TYPES.clear();
    }

    static ProjectileDef base(String kind) { return BASES.get(kind); }
    static Holder<MobEffect> effect(String key) { return EFFECTS.get(key); }
    private static int dropDenominator;
    public static int summonDropDenominator() { return dropDenominator; }

    static SpellRuneItem summonRune(String key) {
        var item = SUMMONS.get(key);
        return item == null ? null : (SpellRuneItem) item.get();
    }

    private static Item.Properties props(Rarity rarity) {
        return new Item.Properties().stacksTo(16).rarity(rarity);
    }

    private static DeferredItem<Item> spell(String id, Rarity rarity, RuneCost cost, ProjectileDef def,
                                             RuneRecipe recipe, Item expiry, boolean warning, boolean consumable) {
        checkSpellType(def);
        BASES.put(def.kind(), def);
        var base = ModItems.register(id, () -> new SpellRuneItem(props(rarity), cost, def, recipe, warning, consumable));
        if (expiry != null) {
            for (var trigger : TriggerMode.values()) {
                if (!trigger.derived()) continue;
                var variant = def.withMode(trigger);
                checkSpellType(variant);
                var crafting = derive(base, trigger.material(expiry));
                ModItems.register("rune_" + variant.type(), () ->
                        new SpellRuneItem(props(rarity), cost.triggered(), variant, crafting, warning, consumable));
            }
        }
        return base;
    }

    private static void checkSpellType(ProjectileDef def) {
        if (!SPELL_TYPES.add(def.type())) throw new IllegalArgumentException("Duplicate spell type " + def.type());
    }

    private static RuneCost cost(Definition row) {
        return new RuneCost(row.integer("mana"), row.integer("chant"));
    }

    private static void readSpell(Definition row) {
        String id = row.text("id");
        String type = row.text("type");
        var rarity = row.rarity();
        var cost = cost(row);
        var recipe = recipe(row.child("recipe"));
        if (row.has("field")) {
            spell(id, rarity, cost, SpellBehaviors.field(row, type), recipe, null, false, false);
        } else {
            String behavior = row.text("behavior");
            var shot = SpellBehaviors.shot(row, behavior);
            float damage = (float) row.number("damage");
            float impact = row.has("impact") ? (float) row.number("impact") : damage;
            var def = ProjectileDef.shot(type, damage, row.number("speed"),
                    row.positive("lifetime"), row.number("spread"), impact,
                    (float) row.number("radius"), shot, row.flag("periodic"));
            Item expiry = row.has("expiryIngredient") ? row.vanilla("expiryIngredient") : null;
            var base = spell(id, rarity, cost, def, recipe, expiry,
                    row.flag("warning", false), row.flag("consumable", false));
            ICONS.putIfAbsent(behavior, base);
        }
        row.finish();
    }

    // Resolve the chain independently of declaration order and of the rune's displayed number.
    private static Map<String, RuneRecipe> modifierRecipes(Map<String, Definition> modifiers) {
        var recipes = new HashMap<String, RuneRecipe>();
        var parents = new HashMap<String, String>();
        modifiers.forEach((id, modifier) -> {
            var row = modifier.child("recipe");
            String shape = row.text("shape");
            if ("upgrade".equals(shape)) {
                parents.put(id, row.text("previous"));
                row.finish();
            } else {
                recipes.put(id, recipe(row, shape));
            }
        });

        var rules = ContentRules.INSTANCE;
        parents.forEach((id, previous) -> {
            var row = modifiers.get(id);
            var visited = new HashSet<String>();
            String root = id;
            while (parents.containsKey(root)) {
                if (!visited.add(root)) throw row.error("Cyclic rune upgrade at " + root);
                root = parents.get(root);
            }
            var first = recipes.get(root);
            if (first == null || !first.craftable()) throw row.error("Missing or uncraftable first tier " + root);
            int step = visited.size();
            if (step > rules.runeUpgradeSteps().size()) throw row.error("No material for upgrade step " + step);
            var center = row.ingredient(com.hkin.programmable_staff.ProgrammableStaff.MODID + ":" + previous);
            recipes.put(id, new RuneRecipe(Shape.RING, 1,
                    List.of(rules.runeUpgradeCorner(), rules.runeUpgradeSteps().get(step - 1), center)));
        });
        return recipes;
    }

    private static RuneRecipe recipe(Definition row) {
        return recipe(row, row.text("shape"));
    }

    private static RuneRecipe recipe(Definition row, String shape) {
        if (shape.equals("none") || shape.equals("withheld")) {
            row.finish();
            return shape.equals("none") ? NONE : WITHHELD;
        }
        var kind = switch (shape) {
            case "craft" -> Shape.BASE;
            case "derive" -> Shape.DERIVED;
            case "ring" -> Shape.RING;
            case "status" -> Shape.STATUS;
            default -> throw row.error("Unknown recipe " + shape);
        };
        var result = recipe(row, kind, row.has("count") ? row.positive("count") : 1);
        row.finish();
        return result;
    }

    private static RuneRecipe recipe(Definition row, Shape shape, int count) {
        if (shape == Shape.STATUS) {
            if (count != 1) throw row.error("A status recipe yields one rune");
            if (row.has("potion")) {
                var id = ResourceLocation.parse(row.text("potion"));
                // The catalog is compiled before our potions have been bound to the registry.
                Holder<Potion> potion = BuiltInRegistries.POTION.getHolder(ResourceKey.create(Registries.POTION, id))
                        .orElse(null);
                if (potion == null) {
                    potion = ModPotions.POTIONS.getEntries().stream().filter(entry -> entry.getId().equals(id))
                            .findFirst().orElseThrow(() -> row.error("Unknown potion " + id));
                }
                return new RuneRecipe(shape, count, List.of(Items.POTION), Optional.of(potion));
            }
        }
        List<ItemLike> ingredients = row.strings("items").stream().map(row::ingredient).toList();
        if (shape == Shape.STATUS && ingredients.contains(Items.POTION))
            throw row.error("Use potion to specify the required brew");
        int limit = switch (shape) {
            case STATUS -> 1;
            case RING -> 4;
            case DERIVED -> 9;
            default -> 8;
        };
        if (ingredients.size() < (shape == Shape.RING ? 2 : 1) || ingredients.size() > limit || count > 16)
            throw row.error("Invalid ingredient or output count");
        return new RuneRecipe(shape, count, ingredients);
    }

    private static void readSummons(Definition root) {
        var cost = cost(root);
        var rarity = root.rarity();
        double speed = root.number("speed");
        int lifetime = root.positive("lifetime");
        dropDenominator = root.positive("dropDenominator");
        for (var row : root.list("creatures")) {
            String name = row.text("entity");
            var recipe = row.flag("available", true) ? MOB_DROP : UNAVAILABLE;
            if (recipe != UNAVAILABLE && !BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.withDefaultNamespace(name)))
                throw row.error("Unknown vanilla entity " + name);
            Ritual ritual = row.has("milestone") ? new Ritual(row.text("milestone")) : null;
            row.finish();
            var def = ProjectileDef.summon(name, ritual, speed, lifetime);
            SUMMONS.put(name, spell("rune_" + def.kind(), rarity, cost, def, recipe, null, false, false));
        }
        root.finish();
    }

    private static void readTools(Definition root) {
        List<ToolRuneItem.ToolTier> tiers = new ArrayList<>();
        for (var row : root.list("tiers")) {
            tiers.add(new ToolRuneItem.ToolTier(row.text("id"), row.text("prefix"),
                    (float) row.number("miningSpeed"), (float) row.number("swordDamage"),
                    row.text("harvest"), row.integer("rank"), row.rarity()));
            row.finish();
        }
        var recipe = root.child("recipe");
        var grid = new ToolRuneItem.Grid(recipe.vanilla("corners"), recipe.vanilla("sides"),
                ModItems.ref(ContentRules.INSTANCE.runeBase()));
        recipe.finish();
        for (String key : root.strings("kinds")) {
            var kind = ToolRuneItem.ToolKind.valueOf(key.toUpperCase(Locale.ROOT));
            for (var tier : tiers) {
                ModItems.register("rune_tool_" + kind.id() + "_" + tier.id(),
                        () -> new ToolRuneItem(props(tier.rarity()), kind, tier, grid));
            }
        }
        root.finish();
    }
}
