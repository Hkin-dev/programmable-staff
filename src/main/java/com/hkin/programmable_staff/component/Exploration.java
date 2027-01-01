package com.hkin.programmable_staff.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

/** Instance properties, independent of both staff recharge and anvil renaming.
 * Rune ids stay in StaffData at their physical indices. */
public record Exploration(int mask, int manaDelta, int regenDelta, int appearance) {
    public static final Codec<Exploration> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 8191).fieldOf("mask").forGetter(Exploration::mask),
            Codec.intRange(-80, 80).fieldOf("mana_delta").forGetter(Exploration::manaDelta),
            Codec.intRange(-2, 2).fieldOf("regen_delta").forGetter(Exploration::regenDelta),
            // Existing loot lacks this field and keeps its original master staff mesh.
            Codec.INT.optionalFieldOf("appearance", 0).forGetter(Exploration::appearance)
    ).apply(i, Exploration::new));

    private static final Exploration NONE = new Exploration(0, 0, 0, 0);

    public static Exploration of(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.EXPLORATION.get(), NONE);
    }

    public int count() { return Integer.bitCount(mask); }
    public boolean fixed(int index) { return index >= 0 && index < 13 && (mask & (1 << index)) != 0; }
}
