package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(Registries.POTION, ProgrammableStaff.MODID);
    public static final Holder<Potion> CALM = register("calm", ModEffects.CALM, false);
    public static final Holder<Potion> LONG_CALM = register("calm", ModEffects.CALM, true);
    public static final Holder<Potion> SUN_SIGHT = register("sun_sight", ModEffects.SUN_SIGHT, false);
    public static final Holder<Potion> LONG_SUN_SIGHT = register("sun_sight", ModEffects.SUN_SIGHT, true);

    private ModPotions() {}

    private static Holder<Potion> register(String name, Holder<MobEffect> effect, boolean extended) {
        int ticks = (extended ? 8 : 3) * 60 * 20;
        return POTIONS.register(extended ? "long_" + name : name,
                () -> new Potion(ProgrammableStaff.MODID + "." + name, new MobEffectInstance(effect, ticks)));
    }

    public static void registerBrewing(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(Potions.AWKWARD, Items.CORNFLOWER, CALM);
        builder.addMix(CALM, Items.REDSTONE, LONG_CALM);
        builder.addMix(Potions.FIRE_RESISTANCE, Items.SUNFLOWER, SUN_SIGHT);
        builder.addMix(SUN_SIGHT, Items.REDSTONE, LONG_SUN_SIGHT);
        builder.addMix(Potions.LONG_FIRE_RESISTANCE, Items.SUNFLOWER, LONG_SUN_SIGHT);
    }
}
