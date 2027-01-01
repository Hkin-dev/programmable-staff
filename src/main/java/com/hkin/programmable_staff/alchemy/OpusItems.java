package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.stream.Stream;

public final class OpusItems {
    private OpusItems() {}
    private static DeferredItem<Item> core(String id) {
        return ModItems.register(id, () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    }

    public static final DeferredItem<Item> CHAOS = core("chaos_core");
    public static final DeferredItem<Item> PRIMA = core("prima_materia");
    public static final DeferredItem<Item> MOON = core("silver_moon");
    public static final DeferredItem<Item> SUN = core("golden_sun");
    public static final DeferredItem<Item> STONE = ModItems.register("philosophers_stone",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)) {
                @Override public void appendHoverText(ItemStack stack, TooltipContext c, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.translatable("opus.programmable_staff.socket").withStyle(ChatFormatting.GOLD));
                }
            });
    public static final DeferredItem<Item> TABLET = ModItems.register("emerald_tablet",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override public void appendHoverText(ItemStack stack, TooltipContext c, List<Component> lines, TooltipFlag f) {
                    int i = number(stack);
                    lines.add(Component.translatable("tooltip.programmable_staff.emerald_tablet." + i).withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable("text.programmable_staff.emerald_tablet." + i).withStyle(ChatFormatting.DARK_AQUA));
                }
            });
    public static void bootstrap() { OpusLoot.bootstrap(); }
    public static Stream<Item> creative() {
        return Stream.of(CHAOS.get(), PRIMA.get(), MOON.get(), SUN.get(), STONE.get());
    }
    public static int number(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("tablet"), 1, 13);
    }
    public static ItemStack tablet(int i) {
        ItemStack stack = TABLET.toStack();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("tablet", i));
        return stack;
    }
}
