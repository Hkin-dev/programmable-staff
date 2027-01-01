package com.hkin.programmable_staff.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.Optional;

/** Crafting metadata, resolved only after item registration. */
public record RuneRecipe(Shape shape, int count, List<ItemLike> ingredients, Optional<Holder<Potion>> potion) {
    public RuneRecipe(Shape shape, int count, List<ItemLike> ingredients) {
        this(shape, count, ingredients, Optional.empty());
    }

    public enum Shape { BASE, DERIVED, RING, STATUS, NONE, WITHHELD, MOB_DROP, UNAVAILABLE }
    public static final RuneRecipe NONE = new RuneRecipe(Shape.NONE, 0, List.of());
    public static final RuneRecipe WITHHELD = new RuneRecipe(Shape.WITHHELD, 0, List.of());
    public static final RuneRecipe MOB_DROP = new RuneRecipe(Shape.MOB_DROP, 1, List.of());

    public boolean craftable() {
        return switch (shape) {
            case NONE, WITHHELD, MOB_DROP, UNAVAILABLE -> false;
            case BASE, DERIVED, RING, STATUS -> true;
        };
    }

    public static final RuneRecipe UNAVAILABLE = new RuneRecipe(Shape.UNAVAILABLE, 0, List.of());

    public static RuneRecipe craft(ItemLike... catalysts) {
        return new RuneRecipe(Shape.BASE, 1, List.of(catalysts));
    }

    public static RuneRecipe derive(ItemLike previous, ItemLike... catalysts) {
        var items = new java.util.ArrayList<ItemLike>();
        items.add(previous);
        items.addAll(List.of(catalysts));
        return new RuneRecipe(Shape.DERIVED, 1, List.copyOf(items));
    }
}
