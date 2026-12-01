package com.hkin.programmable_staff.recipe;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ProgrammableStaff.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StaffUpgradeRecipe>> STAFF_UPGRADE_SERIALIZER =
            RECIPE_SERIALIZERS.register("staff_upgrade", StaffUpgradeRecipe.Serializer::new);
}
