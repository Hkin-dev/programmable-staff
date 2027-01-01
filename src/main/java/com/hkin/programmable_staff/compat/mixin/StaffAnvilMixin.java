package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.event.ModAnvilEvents;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.item.StaffArcana;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilMenu.class)
abstract class StaffAnvilMixin {
    @Unique
    private boolean programmable_staff$waivesPriorWork() {
        var menu = (AnvilMenu) (Object) this;
        return ModAnvilEvents.ignoresPriorWork(menu.getSlot(0).getItem());
    }

    // Only filter the donor. Keep the left item's saved data, even during repairs.
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentsForCrafting(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/enchantment/ItemEnchantments;"))
    private ItemEnchantments programmable_staff$availableEnchantments(ItemEnchantments donor) {
        if (donor.keySet().stream().noneMatch(StaffArcana::disabled)) return donor;
        var result = new ItemEnchantments.Mutable(donor);
        result.removeIf(StaffArcana::disabled);
        return result.toImmutable();
    }

    // Vanilla already handles equal enchantments and checks item eligibility separately.
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;areCompatible(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)Z"))
    private boolean programmable_staff$pairAllowed(boolean compatible) {
        var menu = (AnvilMenu) (Object) this;
        return compatible || StaffEnchantments.allowsConflicts(menu.getSlot(0).getItem());
    }

    // Vanilla adds both inputs' history before checking the survival cost ceiling.
    // Ignore only that component, without touching the items if the player cancels.
    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object programmable_staff$priorWork(ItemStack input, DataComponentType<?> type, Object fallback,
                                                  Operation<Object> original) {
        if (type == DataComponents.REPAIR_COST && programmable_staff$waivesPriorWork()) return 0;
        return original.call(input, type, fallback);
    }

    // Vanilla still grows a zero penalty to one on any non-rename operation.
    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/AnvilMenu;calculateIncreasedRepairCost(I)I"))
    private int programmable_staff$nextPriorWork(int increased) {
        return programmable_staff$waivesPriorWork() ? 0 : increased;
    }
}
