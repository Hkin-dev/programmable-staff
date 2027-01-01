package com.hkin.programmable_staff.datagen;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.RuneRecipe;
import com.hkin.programmable_staff.item.ToolRuneItem;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.content.StaffCatalog;
import com.hkin.programmable_staff.recipe.StaffUpgradeRecipe;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider implements IConditionBuilder {

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        var rules = ContentRules.INSTANCE;
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.BLANK_RUNE.get())
                .requires(Items.QUARTZ).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_quartz", has(Items.QUARTZ)).save(output);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.MANA_BOTTLE.get())
                .requires(Items.GLASS_BOTTLE).requires(Items.LAPIS_LAZULI).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_lapis", has(Items.LAPIS_LAZULI)).save(output);
        savePattern(output, RecipeCategory.MISC, ModItems.SLOT_UPGRADE.get(), rules.template());
        for (var entry : StaffCatalog.entries()) {
            var staff = ModItems.ref(entry.id());
            if (entry.craft() != null) savePattern(output, RecipeCategory.COMBAT, staff.get(), entry.craft());
            if (entry.upgrade() != null) {
                var recipe = entry.upgrade();
                saveStaffUpgradeRecipe(output, entry.id(), ModItems.ref(recipe.from()), recipe.material(), staff, 0);
            }
        }
        for (var slot : rules.slots()) {
            saveStaffUpgradeRecipe(output, slot.id(), ModItems.ref(slot.staff()), slot.material(), null, slot.requires());
        }
        ModItems.registeredRunes().filter(rune -> rune.recipe().craftable()).forEach(rune -> saveRune(output, rune));
    }

    private void savePattern(RecipeOutput output, RecipeCategory category, Item result, ContentRules.Pattern recipe) {
        var builder = ShapedRecipeBuilder.shaped(category, result);
        recipe.pattern().forEach(builder::pattern);
        recipe.keys().forEach(builder::define);
        builder.unlockedBy(recipe.criterion(), has(recipe.unlock())).save(output);
    }

    private void saveRune(RecipeOutput output, RuneItem rune) {
        var recipe = rune.recipe();
        var items = recipe.ingredients();
        Item base = ModItems.ref(ContentRules.INSTANCE.runeBase()).get();
        if (recipe.shape() == RuneRecipe.Shape.RING) {
            // Corners, sides, optional previous tier in the center and optional top catalyst.
            ItemLike center = items.size() >= 3 ? items.get(2) : base;
            var builder = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, rune, recipe.count())
                    .pattern(items.size() == 4 ? "DSD" : "DXD").pattern("XRX").pattern("DXD")
                    .define('D', items.getFirst()).define('X', items.get(1)).define('R', center);
            if (items.size() == 4) builder.define('S', items.get(3));
            if (rune instanceof ToolRuneItem tool) {
                builder.unlockedBy("has_catalyst", has(tool.referenceStack().getItem()));
            } else {
                builder.unlockedBy("has_rune", has(center));
            }
            builder.save(output);
            return;
        }
        if (recipe.shape() == RuneRecipe.Shape.STATUS) {
            var builder = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, rune)
                    .pattern("DXD").pattern("XRX").pattern("DXD")
                    .define('D', Items.DRAGON_BREATH).define('R', base);
            var catalyst = items.getFirst();
            if (recipe.potion().isPresent()) {
                // Match the brew in both the grid and the unlock criterion. Names do not affect brewing.
                var components = DataComponentPredicate.builder()
                        .expect(DataComponents.POTION_CONTENTS, new PotionContents(recipe.potion().get())).build();
                builder.define('X', DataComponentIngredient.of(false, components, catalyst))
                        .unlockedBy("has_catalyst", inventoryTrigger(ItemPredicate.Builder.item().of(catalyst).hasComponents(components)));
            } else {
                builder.define('X', catalyst).unlockedBy("has_catalyst", has(catalyst));
            }
            builder.save(output);
            return;
        }
        var builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, rune, recipe.count());
        switch (recipe.shape()) {
            case BASE -> builder.requires(base).unlockedBy("has_catalyst", has(items.getLast()));
            case DERIVED -> builder.unlockedBy("has_previous_rune", has(items.getFirst()));
            default -> throw new IllegalArgumentException("Unexpected rune recipe " + recipe);
        }
        items.forEach(builder::requires);
        builder.save(output);
    }

    private void saveStaffUpgradeRecipe(RecipeOutput output, String id, DeferredItem<Item> base,
                                        ItemLike catalyst, DeferredItem<Item> result, int requiredUpgrades) {
        var recipe = new StaffUpgradeRecipe(
                Ingredient.of(ModItems.SLOT_UPGRADE.get()), Ingredient.of(base.get()), Ingredient.of(catalyst),
                Optional.ofNullable(result).map(item -> new ItemStack(item.get())), requiredUpgrades);
        output.accept(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id), recipe, null);
    }
}
