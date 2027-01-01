package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.content.ContentRules;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

public final class ModAnvilEvents {
    private ModAnvilEvents() {
    }

    public static boolean ignoresPriorWork(ItemStack base) {
        return base.getItem() instanceof StaffItem && !ContentRules.INSTANCE.staffPriorWorkPenalty();
    }

    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!(left.getItem() instanceof StaffItem staffItem)) {
            return;
        }

        ResourceLocation runeId = ModItems.getRuneId(right.getItem());
        if (runeId == null) {
            return;
        }

        StaffData data = left.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY)
                .initialized(staffItem.maxMana(left), 0);
        if (!data.hasEmptySlot(staffItem.slotCapacity(left))) {
            return;
        }

        ItemStack output = left.copy();
        output.set(ModDataComponents.STAFF_DATA.get(), data.withRuneInstalled(runeId, staffItem.slotCapacity(left)));
        // This recipe returns before the vanilla result calculation.
        if (ignoresPriorWork(left)) output.set(DataComponents.REPAIR_COST, 0);
        event.setOutput(output);
        event.setCost(1);
        event.setMaterialCost(1);
    }
}
