package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.item.StaffEnchantments;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.EnchantCommand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;

@Mixin(EnchantCommand.class)
abstract class StaffEnchantCommandMixin {
    @WrapOperation(method = "enchant", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;isEnchantmentCompatible(Ljava/util/Collection;Lnet/minecraft/core/Holder;)Z"))
    private static boolean programmable_staff$check(Collection<Holder<Enchantment>> current, Holder<Enchantment> next,
                                                     Operation<Boolean> original, @Local ItemStack stack) {
        return StaffEnchantments.allowsConflicts(stack) ? !current.contains(next) : original.call(current, next);
    }
}
