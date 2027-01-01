package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.item.RuneItem;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemInput.class)
abstract class RuneCommandInputMixin {
    // Restrict direct creation by /give and /item, without interfering with loading saved stacks.
    @Inject(method = "createItemStack", at = @At("HEAD"))
    private void programmable_staff$checkAcquisition(int count, boolean checkLimit,
            CallbackInfoReturnable<ItemStack> callback) throws CommandSyntaxException {
        if (((ItemInput) (Object) this).getItem() instanceof RuneItem rune && rune.acquisitionPaused()) {
            throw new SimpleCommandExceptionType(Component.translatable("item.disabled")).create();
        }
    }
}
