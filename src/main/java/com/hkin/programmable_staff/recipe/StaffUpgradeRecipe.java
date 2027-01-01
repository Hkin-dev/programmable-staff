package com.hkin.programmable_staff.recipe;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.item.StaffItem;
import com.mojang.serialization.Codec;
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

public record StaffUpgradeRecipe(Ingredient template, Ingredient base, Ingredient addition,
                                 Optional<ItemStack> result, int requiredUpgrades) implements SmithingRecipe {

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!template.test(input.template()) || !base.test(input.base()) || !addition.test(input.addition())
                || !(input.base().getItem() instanceof StaffItem)) {
            return false;
        }
        StaffData data = input.base().getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        return result.isPresent() || data.upgradeCount() == requiredUpgrades;
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        ItemStack original = input.base();
        StaffData data = original.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        if (result.isEmpty()) {
            ItemStack expanded = original.copyWithCount(1);
            expanded.set(ModDataComponents.STAFF_DATA.get(), data.withUpgradeCount(data.upgradeCount() + 1));
            return expanded;
        }

        ItemStack upgraded = result.get().copy();
        if (!(upgraded.getItem() instanceof StaffItem staff)) return ItemStack.EMPTY;
        upgraded.applyComponents(original.getComponentsPatch());
        int damage = Math.round((float) original.getDamageValue() / original.getMaxDamage() * upgraded.getMaxDamage());
        upgraded.setDamageValue(StaffItem.isExhausted(original) ? upgraded.getMaxDamage() - 1
                : Math.min(upgraded.getMaxDamage() - 2, damage));
        upgraded.set(ModDataComponents.STAFF_DATA.get(), new StaffData(
                Math.min(data.mana(), staff.maxMana(upgraded)), data.lastRegenTick(), data.cooldownUntilTick(),
                data.upgradeCount(), data.runes()));
        return upgraded;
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
        if (result.isPresent()) return result.get().copy();
        ItemStack[] inputs = base.getItems();
        if (inputs.length == 0) return ItemStack.EMPTY;
        ItemStack expanded = inputs[0].copy();
        expanded.set(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY.withUpgradeCount(requiredUpgrades + 1));
        return expanded;
    }

    public static class Serializer implements RecipeSerializer<StaffUpgradeRecipe> {
        private static final MapCodec<StaffUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Ingredient.CODEC.fieldOf("template").forGetter(StaffUpgradeRecipe::template),
                        Ingredient.CODEC.fieldOf("base").forGetter(StaffUpgradeRecipe::base),
                        Ingredient.CODEC.fieldOf("addition").forGetter(StaffUpgradeRecipe::addition),
                        ItemStack.STRICT_CODEC.optionalFieldOf("result").forGetter(StaffUpgradeRecipe::result),
                        Codec.intRange(0, ContentRules.INSTANCE.maxUpgrades() - 1).optionalFieldOf("required_upgrades", 0).forGetter(StaffUpgradeRecipe::requiredUpgrades)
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
            Optional<ItemStack> result = buffer.readBoolean()
                    ? Optional.of(ItemStack.STREAM_CODEC.decode(buffer)) : Optional.empty();
            return new StaffUpgradeRecipe(template, base, addition, result, buffer.readVarInt());
        }

        private static void toNetwork(RegistryFriendlyByteBuf buffer, StaffUpgradeRecipe recipe) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.template());
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.base());
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.addition());
            buffer.writeBoolean(recipe.result().isPresent());
            recipe.result().ifPresent(result -> ItemStack.STREAM_CODEC.encode(buffer, result));
            buffer.writeVarInt(recipe.requiredUpgrades());
        }
    }
}

