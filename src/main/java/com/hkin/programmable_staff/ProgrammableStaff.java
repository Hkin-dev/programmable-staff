package com.hkin.programmable_staff;

import com.hkin.programmable_staff.compat.PreviousRelease;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffHolderSet;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.particle.ModParticles;
import com.hkin.programmable_staff.event.ModAnvilEvents;
import com.hkin.programmable_staff.event.ArcanaEvents;
import com.hkin.programmable_staff.event.ModProjectileEvents;
import com.hkin.programmable_staff.event.ToolRuneUtilityEvents;
import com.hkin.programmable_staff.recipe.ModRecipes;
import com.hkin.programmable_staff.tab.ModTabs;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import com.hkin.programmable_staff.spell.ModEffects;
import com.hkin.programmable_staff.spell.ModPotions;
import com.hkin.programmable_staff.spell.ManaTide;
import com.hkin.programmable_staff.spell.StellarSounds;
import com.hkin.programmable_staff.spell.SpellFlight;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ProgrammableStaff.MODID)
public class ProgrammableStaff {
    public static final String MODID = "programmable_staff";

    public ProgrammableStaff(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(PreviousRelease::onModMismatch);
        com.hkin.programmable_staff.content.StaffCatalog.register();
        com.hkin.programmable_staff.spell.RuneCatalog.bootstrap();
        com.hkin.programmable_staff.sun.SunItems.bootstrap();
        com.hkin.programmable_staff.alchemy.OpusItems.bootstrap();
        PreviousRelease.registerAliases(ModDataComponents.DATA_COMPONENTS, ModEntities.ENTITY_TYPES,
                ModParticles.PARTICLES, ModItems.ITEMS, StaffEditMenu.MENUS, ModTabs.CREATIVE_TABS,
                ModRecipes.RECIPE_SERIALIZERS);
        com.hkin.programmable_staff.content.ExplorationLoot.TYPES.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModParticles.PARTICLES.register(modEventBus);
        SpellFlight.TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        StaffHolderSet.TYPES.register(modEventBus);
        ModEffects.EFFECTS.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(ModPotions::registerBrewing);
        NeoForge.EVENT_BUS.addListener(ModEffects::onInvulnerabilityCheck);
        NeoForge.EVENT_BUS.addListener(ManaTide::onPlayerTick);
        StellarSounds.SOUNDS.register(modEventBus);
        StaffEditMenu.MENUS.register(modEventBus);
        ModTabs.CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(ModTabs::hideDisabledBooks);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(ModAnvilEvents::onAnvilUpdate);
        NeoForge.EVENT_BUS.addListener(ArcanaEvents::onDamage);
        NeoForge.EVENT_BUS.addListener(ArcanaEvents::onKnockback);
        NeoForge.EVENT_BUS.addListener(ArcanaEvents::onDrops);
        NeoForge.EVENT_BUS.addListener(ArcanaEvents::onClone);
        NeoForge.EVENT_BUS.addListener(SurvivalSummons::discardLegacyProjection);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onEntityTickPre);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onSpellDamage);
        NeoForge.EVENT_BUS.addListener(com.hkin.programmable_staff.spell.SpellEnchantments::afterDamage);
        NeoForge.EVENT_BUS.addListener(com.hkin.programmable_staff.spell.FlightRune::beforeDamage);
        NeoForge.EVENT_BUS.addListener(com.hkin.programmable_staff.spell.FlightRune::afterDamage);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onLivingExperienceDrop);
        NeoForge.EVENT_BUS.addListener(ToolRuneUtilityEvents::onLeftClickBlock);
    }
}
