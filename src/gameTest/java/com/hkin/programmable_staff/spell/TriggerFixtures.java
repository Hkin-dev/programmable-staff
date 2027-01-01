package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** Fixed IDs used by existing loadout regression tests, independent of generation. */
public final class TriggerFixtures {
    private TriggerFixtures() {}

    private static DeferredItem<Item> item(String path) {
        return DeferredItem.createItem(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path));
    }

    public static final DeferredItem<Item> RUNE_BLACK_HOLE_COLLISION = item("rune_black_hole_collision");
    public static final DeferredItem<Item> RUNE_BLACK_HOLE_EXPIRE = item("rune_black_hole_expire");
    public static final DeferredItem<Item> RUNE_BLACK_HOLE_TIMER = item("rune_black_hole_timer");
    public static final DeferredItem<Item> RUNE_ICICLE_COLLISION = item("rune_icicle_collision");
    public static final DeferredItem<Item> RUNE_ICICLE_EXPIRE = item("rune_icicle_expire");
    public static final DeferredItem<Item> RUNE_ICICLE_TIMER = item("rune_icicle_timer");
    public static final DeferredItem<Item> RUNE_LIGHTSABER_COLLISION = item("rune_lightsaber_collision");
    public static final DeferredItem<Item> RUNE_LIGHTSABER_EXPIRE = item("rune_lightsaber_expire");
    public static final DeferredItem<Item> RUNE_LIGHTSABER_TIMER = item("rune_lightsaber_timer");
    public static final DeferredItem<Item> RUNE_MINI_MAGIC_BOLT_COLLISION = item("rune_mini_magic_bolt_collision");
    public static final DeferredItem<Item> RUNE_MINI_MAGIC_BOLT_EXPIRE = item("rune_mini_magic_bolt_expire");
    public static final DeferredItem<Item> RUNE_MINI_MAGIC_BOLT_TIMER = item("rune_mini_magic_bolt_timer");
    public static final DeferredItem<Item> RUNE_SPARK_COLLISION = item("rune_spark_collision");
    public static final DeferredItem<Item> RUNE_SPARK_TIMER = item("rune_spark_timer");
    public static final DeferredItem<Item> RUNE_TNT_COLLISION = item("rune_tnt_collision");
    public static final DeferredItem<Item> RUNE_TNT_EXPIRE = item("rune_tnt_expire");
    public static final DeferredItem<Item> RUNE_TNT_TIMER = item("rune_tnt_timer");
}
