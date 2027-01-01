package com.hkin.programmable_staff.recipe;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.item.StaffItem;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;

import java.util.Optional;

public record StaffUpgradeRecipe(Ingredient template, Ingredient base, Ingredient addition) implements SmithingRecipe {

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!template.test(input.template()) || !base.test(input.base()) || !addition.test(input.addition())
                || !(input.base().getItem() instanceof StaffItem)) {
            return false;
        }
        StaffData data = input.base().getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        return data.upgradeCount() >= 0 && data.upgradeCount() < ContentRules.INSTANCE.maxUpgrades();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        ItemStack original = input.base();
        StaffData data = original.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        ItemStack expanded = original.copyWithCount(1);
        expanded.set(ModDataComponents.STAFF_DATA.get(), data.withUpgradeCount(data.upgradeCount() + 1));
        return expanded;
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return template.test(stack);
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return base.test(stack);
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return addition.test(stack);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.STAFF_UPGRADE_SERIALIZER.get();
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        ItemStack[] inputs = base.getItems();
        if (inputs.length == 0) return ItemStack.EMPTY;
        ItemStack expanded = inputs[0].copy();
        expanded.set(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY.withUpgradeCount(1));
        return expanded;
    }

    public static class Serializer implements RecipeSerializer<StaffUpgradeRecipe> {
        private static final MapCodec<StaffUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Ingredient.CODEC.fieldOf("template").forGetter(StaffUpgradeRecipe::template),
                        Ingredient.CODEC.fieldOf("base").forGetter(StaffUpgradeRecipe::base),
                        Ingredient.CODEC.fieldOf("addition").forGetter(StaffUpgradeRecipe::addition)
                ).apply(instance, StaffUpgradeRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, StaffUpgradeRecipe> STREAM_CODEC =
                StreamCodec.of(Serializer::toNetwork, Serializer::fromNetwork);

        @Override
        public MapCodec<StaffUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StaffUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static StaffUpgradeRecipe fromNetwork(RegistryFriendlyByteBuf buffer) {
            Ingredient template = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
            Ingredient base = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
            Ingredient addition = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
            return new StaffUpgradeRecipe(template, base, addition);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buffer, StaffUpgradeRecipe recipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.template());
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.base());
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.addition());
        }
    }
}
