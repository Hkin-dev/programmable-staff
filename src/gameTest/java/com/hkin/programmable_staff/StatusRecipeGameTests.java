package com.hkin.programmable_staff;

import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.RuneRecipe;
import com.hkin.programmable_staff.spell.ContentFixtures;
import com.hkin.programmable_staff.spell.ModEffects;
import com.hkin.programmable_staff.spell.ModPotions;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class StatusRecipeGameTests {
    private static List<RuneItem> statuses() {
        return ModItems.registeredRunes().filter(r -> r instanceof ModifierRuneItem modifier
                && modifier.rule().effectLabel() != null).toList();
    }

    private static ItemStack edge(RuneRecipe recipe) {
        return recipe.potion().map(brew -> PotionContents.createItemStack(Items.POTION, brew))
                .orElseGet(() -> new ItemStack(recipe.ingredients().getFirst()));
    }

    private static CraftingInput grid(ItemStack side, ItemStack top, ItemStack center) {
        var slots = new ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) {
            if (i == 4) slots.add(center);
            else if (i == 1) slots.add(top);
            else if (i % 2 == 0) slots.add(new ItemStack(Items.DRAGON_BREATH));
            else slots.add(side.copy());
        }
        return CraftingInput.of(3, 3, slots);
    }

    @GameTest(template = "survival_qa_room")
    public static void allStatusGrids(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        var recipes = manager.getAllRecipesFor(RecipeType.CRAFTING);
        var runes = statuses();
        h.assertTrue(!runes.isEmpty(), "no status runes");
        for (var rune : runes) {
            var recipe = rune.recipe();
            h.assertTrue(recipe.shape() == RuneRecipe.Shape.STATUS, "status template " + rune);
            var side = edge(recipe);
            var input = grid(side, side.copy(), new ItemStack(ModItems.BLANK_RUNE.get()));
            var hit = manager.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
            var result = hit.assemble(input, level.registryAccess());
            h.assertTrue(result.is(rune) && result.getCount() == 1, "wrong output " + rune);
            h.assertTrue(recipes.stream().filter(r -> r.value().matches(input, level)).count() == 1,
                    "multiple matching recipes " + rune);
            h.assertTrue(recipes.stream().filter(r -> r.value().getResultItem(level.registryAccess()).is(rune)).count() == 1,
                    "extra recipe for " + rune);
            var rest = hit.getRemainingItems(input);
            for (int i : List.of(0, 2, 6, 8)) {
                h.assertTrue(rest.get(i).is(Items.GLASS_BOTTLE) && rest.get(i).getCount() == 1, "dragon bottles " + rune);
            }
            h.assertTrue(rest.get(4).isEmpty(), "consume blank " + rune);
            h.assertTrue(!hit.matches(grid(side, side, new ItemStack(ContentFixtures.SPELL_RUNE.get())), level),
                    "old center " + rune);
            h.assertTrue(!hit.matches(grid(side, ItemStack.EMPTY, new ItemStack(ModItems.BLANK_RUNE.get())), level),
                    "missing material " + rune);
            for (var other : runes) {
                if (other == rune) continue;
                h.assertTrue(!hit.matches(grid(side, edge(other.recipe()), new ItemStack(ModItems.BLANK_RUNE.get())), level),
                        "mixed materials " + rune + " / " + other);
            }
        }
        h.succeed();
    }

    private static void brew(GameTestHelper h, BrewingStandBlockEntity stand, Item reagent, Holder<Potion> expected) {
        var level = h.getLevel();
        var pos = stand.getBlockPos();
        var ingredient = new ItemStack(reagent);
        h.assertTrue(stand.canPlaceItem(3, ingredient), "Stand rejected " + reagent);
        stand.setItem(3, ingredient);
        // Run the actual stand for the start tick and the full 20-second brewing cycle.
        for (int i = 0; i <= 400; i++) {
            BrewingStandBlockEntity.serverTick(level, pos, level.getBlockState(pos), stand);
        }
        h.assertTrue(stand.getItem(3).isEmpty(), "Unused reagent " + reagent);
        for (int i = 0; i < 3; i++) {
            h.assertTrue(stand.getItem(i).get(DataComponents.POTION_CONTENTS).is(expected), "Wrong brew " + expected);
        }
    }

    @GameTest(template = "survival_qa_room", batch = "staff_brewing")
    public static void brewAndCraft(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
        var stand = (BrewingStandBlockEntity) h.getLevel().getBlockEntity(pos);
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        checkBrew(h, stand, "calm", ModEffects.CALM, ModPotions.CALM, ModPotions.LONG_CALM);
        checkBrew(h, stand, "sun_sight", ModEffects.SUN_SIGHT, ModPotions.SUN_SIGHT, ModPotions.LONG_SUN_SIGHT);
        h.assertTrue(stand.getItem(4).isEmpty(), "Fuel not used");
        h.succeed();
    }

    private static void checkBrew(GameTestHelper h, BrewingStandBlockEntity stand, String name, Holder<MobEffect> effect,
                                  Holder<Potion> normal, Holder<Potion> extended) {
        var level = h.getLevel();
        var stock = new ArrayList<ItemStack>();
        for (int batch = 0; batch < 2; batch++) {
            for (int i = 0; i < 3; i++) stand.setItem(i, PotionContents.createItemStack(Items.POTION, Potions.WATER));
            brew(h, stand, Items.NETHER_WART, Potions.AWKWARD);
            if (name.equals("sun_sight")) {
                brew(h, stand, Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE);
                brew(h, stand, Items.SUNFLOWER, normal);
            } else {
                brew(h, stand, Items.CORNFLOWER, normal);
            }
            for (int i = 0; i < 3; i++) stock.add(stand.removeItemNoUpdate(i));
        }
        // Include a bottle reloaded from storage alongside freshly brewed ones.
        var saved = stock.get(0).save(level.registryAccess());
        var loaded = ItemStack.parse(level.registryAccess(), saved).orElseThrow();
        var breath = new ItemStack(Items.DRAGON_BREATH);
        var input = CraftingInput.of(3, 3, List.of(
                breath, loaded, breath.copy(),
                stock.get(1), new ItemStack(ModItems.BLANK_RUNE.get()), stock.get(2),
                breath.copy(), stock.get(3), breath.copy()));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
        var result = recipe.assemble(input, level.registryAccess());
        var rune = ModItems.ref("rune_effect_" + name);
        h.assertTrue(result.is(rune.get()) && result.getCount() == 1, "Wrong rune for " + name);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        StaffCasting.applyHitEffects(new StaffData(100, 0, 0, 0, List.of(rune.getId())), player, 0);
        h.assertTrue(player.hasEffect(effect) && player.getEffect(effect).getDuration() == 1200, "Rune duration");
        player.removeEffect(effect);
        h.assertTrue(stock.get(4).finishUsingItem(level, player).is(Items.GLASS_BOTTLE)
                && player.getEffect(effect).getDuration() == 3600, "Drink " + name);
        var brewing = level.potionBrewing();
        var longer = brewing.mix(new ItemStack(Items.REDSTONE), stock.get(5));
        h.assertTrue(longer.get(DataComponents.POTION_CONTENTS).is(extended)
                && !recipe.matches(grid(longer, longer, new ItemStack(ModItems.BLANK_RUNE.get())), level), "Extended recipe");
        longer.finishUsingItem(level, player);
        h.assertTrue(player.getEffect(effect).getDuration() == 9600, "Extended drink");
        var splash = brewing.mix(new ItemStack(Items.GUNPOWDER), stock.get(5));
        var lingering = brewing.mix(new ItemStack(Items.DRAGON_BREATH), splash);
        h.assertTrue(splash.is(Items.SPLASH_POTION) && splash.get(DataComponents.POTION_CONTENTS).is(normal)
                && lingering.is(Items.LINGERING_POTION) && lingering.get(DataComponents.POTION_CONTENTS).is(normal),
                "Splash and lingering " + name);
        var arrows = new ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) arrows.add(i == 4 ? lingering : new ItemStack(Items.ARROW));
        var arrowGrid = CraftingInput.of(3, 3, arrows);
        var tipped = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, arrowGrid, level)
                .orElseThrow().value().assemble(arrowGrid, level.registryAccess());
        h.assertTrue(tipped.is(Items.TIPPED_ARROW) && tipped.getCount() == 8
                && tipped.get(DataComponents.POTION_CONTENTS).is(normal), "Tipped arrows " + name);
        if (name.equals("sun_sight")) {
            var base = PotionContents.createItemStack(Items.POTION, Potions.LONG_FIRE_RESISTANCE);
            h.assertTrue(brewing.mix(new ItemStack(Items.SUNFLOWER), base).get(DataComponents.POTION_CONTENTS).is(extended),
                    "Extended fire resistance route");
        }
    }

    @GameTest(template = "survival_qa_room")
    public static void potionContentsRequired(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        var blank = new ItemStack(ModItems.BLANK_RUNE.get());
        for (var rune : statuses()) {
            if (rune.recipe().potion().isEmpty()) continue;
            var brew = rune.recipe().potion().orElseThrow();
            var renamed = edge(rune.recipe());
            renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Brew"));
            var input = grid(renamed, renamed, blank);
            var hit = manager.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
            h.assertTrue(hit.assemble(input, level.registryAccess()).is(rune), "renaming should preserve brew");
            var preview = hit.getIngredients().get(1).getItems()[0];
            h.assertTrue(preview.is(Items.POTION) && preview.get(DataComponents.POTION_CONTENTS).is(brew),
                    "wrong recipe book bottle " + rune);
            for (var wrong : List.of(Items.SPLASH_POTION, Items.LINGERING_POTION)) {
                var stack = PotionContents.createItemStack(wrong, brew);
                h.assertTrue(!hit.matches(grid(stack, stack, blank), level), "wrong bottle " + rune);
            }
        }
        for (var wrong : List.of(Potions.WATER, Potions.AWKWARD, Potions.STRONG_SWIFTNESS, Potions.LONG_SWIFTNESS)) {
            var stack = PotionContents.createItemStack(Items.POTION, wrong);
            h.assertTrue(manager.getRecipeFor(RecipeType.CRAFTING, grid(stack, stack, blank), level).isEmpty(), "wrong brew " + wrong);
        }
        h.succeed();
    }
}
