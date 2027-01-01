package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.content.ContentRules;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.stream.Stream;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProgrammableStaff.MODID);

    private static final java.util.Map<String, DeferredItem<Item>> content = new java.util.LinkedHashMap<>();

    public static DeferredItem<Item> register(String id, java.util.function.Supplier<Item> factory) {
        if (content.containsKey(id)) throw new IllegalArgumentException("Duplicate content ID " + id);
        var item = ITEMS.register(id, factory);
        content.put(id, item);
        return item;
    }

    public static DeferredItem<Item> ref(String id) {
        var item = content.get(id);
        if (item == null) throw new IllegalArgumentException("Unknown content ID " + id);
        return item;
    }

    public static final DeferredItem<Item> BLANK_RUNE = register("blank_rune", com.hkin.programmable_staff.sun.BlankRuneItem::new);
    public static final DeferredItem<Item> MANA_BOTTLE = register("mana_bottle", ManaBottleItem::new);
    public static final DeferredItem<Item> SLOT_UPGRADE = register("slot_upgrade_component",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(ItemTooltip.line("slot_template_purpose", ItemTooltip.number(ContentRules.INSTANCE.maxUpgrades())));
                    tooltip.add(ItemTooltip.line("slot_template_copy"));
                }
            });

    // Query after registry freeze, including StaffItem subclasses registered outside ITEMS.
    public static Stream<StaffItem> registeredStaffs() {
        return BuiltInRegistries.ITEM.stream()
                .filter(StaffItem.class::isInstance).map(StaffItem.class::cast)
                .filter(staff -> ProgrammableStaff.MODID.equals(BuiltInRegistries.ITEM.getKey(staff).getNamespace()));
    }

    public static Stream<RuneItem> registeredRunes() {
        return BuiltInRegistries.ITEM.stream()
                .filter(RuneItem.class::isInstance).map(RuneItem.class::cast)
                .filter(rune -> ProgrammableStaff.MODID.equals(BuiltInRegistries.ITEM.getKey(rune).getNamespace()));
    }

    public static Stream<Item> creativeItems() {
        var staffs = registeredStaffs().filter(StaffItem::showInCreative);
        var runes = registeredRunes().filter(rune -> rune.available() && !rune.acquisitionPaused())
                .sorted(java.util.Comparator.comparing(RuneItem::category));
        return Stream.concat(Stream.concat(staffs, Stream.concat(
                Stream.of(SLOT_UPGRADE.get(), BLANK_RUNE.get(), MANA_BOTTLE.get()),
                Stream.concat(com.hkin.programmable_staff.sun.SunItems.creative(),
                        com.hkin.programmable_staff.alchemy.OpusItems.creative()))), runes);
    }

    public static boolean isRuneItem(Item item) {
        return item instanceof RuneItem;
    }

    public static ResourceLocation getRuneId(Item item) {
        return isRuneItem(item) ? BuiltInRegistries.ITEM.getKey(item) : null;
    }
}
