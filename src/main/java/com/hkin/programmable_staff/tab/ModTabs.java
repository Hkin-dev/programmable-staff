package com.hkin.programmable_staff.tab;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ProgrammableStaff.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> UPGRADABLE_STAFF_TAB =
            CREATIVE_TABS.register("upgradable_staff_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ProgrammableStaff.MODID))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(() -> ModItems.APPRENTICE_STAFF.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        ModItems.CREATIVE_ITEMS.forEach(item -> output.accept(item.get()));
                    }).build());
}
