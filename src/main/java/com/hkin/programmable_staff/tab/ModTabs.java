package com.hkin.programmable_staff.tab;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffArcana;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ProgrammableStaff.MODID);

    public static void hideDisabledBooks(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
        event.getParameters().holders().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(StaffArcana::disabled).forEach(holder -> {
                    for (int level = holder.value().getMinLevel(); level <= holder.value().getMaxLevel(); level++) {
                        var book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, level));
                        event.remove(book, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                    }
                });
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> UPGRADABLE_STAFF_TAB =
            CREATIVE_TABS.register("upgradable_staff_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ProgrammableStaff.MODID))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(() -> ModItems.ref(com.hkin.programmable_staff.content.ContentRules.INSTANCE.creativeIcon()).get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        ModItems.creativeItems().forEachOrdered(output::accept);
                        for (int i=1; i<=13; i++) output.accept(com.hkin.programmable_staff.alchemy.OpusItems.tablet(i));
                    }).build());
}
