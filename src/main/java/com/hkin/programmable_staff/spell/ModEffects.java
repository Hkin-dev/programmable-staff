package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, ProgrammableStaff.MODID);
    public static final DeferredHolder<MobEffect, FlowerRot> FLOWER_ROT = EFFECTS.register("flower_rot", FlowerRot::new);
    public static final DeferredHolder<MobEffect, ManaTide> MANA_TIDE = EFFECTS.register("mana_tide", ManaTide::new);

    public static final DeferredHolder<MobEffect, MobEffect> CALM = EFFECTS.register("calm", () -> new Boon(0x68DCCC));
    public static final DeferredHolder<MobEffect, MobEffect> SUN_SIGHT = EFFECTS.register("sun_sight", () -> new Boon(0xFFB330));

    private ModEffects() {}

    private static final class Boon extends MobEffect {
        Boon(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }
    }

    public static void onInvulnerabilityCheck(EntityInvulnerabilityCheckEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FIRE)
                && event.getEntity() instanceof LivingEntity living && living.hasEffect(SUN_SIGHT)) {
            event.setInvulnerable(true);
        }
    }
}
