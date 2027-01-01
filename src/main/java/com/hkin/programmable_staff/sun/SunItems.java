package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.stream.Stream;

/** Loose reagents, not programmable spells. One of each ordinary heart completes a star. */
public enum SunItems {
    SEED("sun_seed", 0, SunStep.SEED),
    STONE("sun_stone", 0, SunStep.STONE),
    FIRE("blaze_heart", 1, SunStep.FIRE),
    WATER("deep_heart", 2, SunStep.WATER),
    AIR("storm_heart", 4, SunStep.AIR),
    EARTH("earth_heart", 8, SunStep.EARTH),
    CORRUPT("corrupt_heart", 16, SunStep.CORRUPT);

    final int bit;
    final SunStep achievement;
    private final DeferredItem<Item> holder;

    SunItems(String id, int bit, SunStep achievement) {
        this.bit = bit;
        this.achievement = achievement;
        holder = ModItems.register(id, () -> new Item(new Item.Properties().fireResistant()
                .stacksTo(bit == 0 ? 1 : 16).rarity(bit == 16 ? Rarity.EPIC : Rarity.RARE)));
    }

    /** Initializing the enum registers every item before the registry bus and legacy aliases bind. */
    public static void bootstrap() {}

    public Item get() { return holder.get(); }

    public static Stream<Item> creative() {
        return Stream.of(values()).map(SunItems::get);
    }

    static SunItems heart(ItemStack stack) {
        for (SunItems element : HEARTS) if (stack.is(element.get())) return element;
        return null;
    }
    private static final SunItems[] HEARTS = {FIRE, WATER, AIR, EARTH, CORRUPT};
}
