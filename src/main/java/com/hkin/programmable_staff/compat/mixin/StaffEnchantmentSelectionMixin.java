package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.item.StaffEnchantments;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(EnchantmentHelper.class)
abstract class StaffEnchantmentSelectionMixin {
    // Keep level, weight, eligibility and random selection. Only drop the already rolled key.
    @WrapOperation(method = "selectEnchantment", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;filterCompatibleEnchantments(Ljava/util/List;Lnet/minecraft/world/item/enchantment/EnchantmentInstance;)V"))
    private static void programmable_staff$filter(List<EnchantmentInstance> candidates, EnchantmentInstance picked,
                                                   Operation<Void> original, RandomSource random, ItemStack stack) {
        if (StaffEnchantments.allowsConflicts(stack)) {
            candidates.removeIf(candidate -> candidate.enchantment.equals(picked.enchantment));
        } else {
            original.call(candidates, picked);
        }
    }
}
