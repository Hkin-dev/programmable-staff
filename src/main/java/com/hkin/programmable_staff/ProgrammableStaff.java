package com.hkin.programmable_staff;

import com.hkin.programmable_staff.compat.PreviousRelease;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.particle.ModParticles;
import com.hkin.programmable_staff.event.ModAnvilEvents;
import com.hkin.programmable_staff.event.ModProjectileEvents;
import com.hkin.programmable_staff.event.ToolRuneUtilityEvents;
import com.hkin.programmable_staff.recipe.ModRecipes;
import com.hkin.programmable_staff.tab.ModTabs;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import com.hkin.programmable_staff.spell.FlowerRot;
import com.hkin.programmable_staff.spell.StellarSounds;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(ProgrammableStaff.MODID)
public class ProgrammableStaff {
    public static final String MODID = "programmable_staff";

    public ProgrammableStaff(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(PreviousRelease::onModMismatch);
        PreviousRelease.registerAliases(ModDataComponents.DATA_COMPONENTS, ModEntities.ENTITY_TYPES,
                ModParticles.PARTICLES, ModItems.ITEMS, StaffEditMenu.MENUS, ModTabs.CREATIVE_TABS,
                ModRecipes.RECIPE_SERIALIZERS);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModParticles.PARTICLES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        FlowerRot.EFFECTS.register(modEventBus);
        StellarSounds.SOUNDS.register(modEventBus);
        StaffEditMenu.MENUS.register(modEventBus);
        ModTabs.CREATIVE_TABS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(ModAnvilEvents::onAnvilUpdate);
        NeoForge.EVENT_BUS.addListener(SurvivalSummons::tickProjection);
        NeoForge.EVENT_BUS.addListener(SurvivalSummons::onInteract);
        NeoForge.EVENT_BUS.addListener(SurvivalSummons::onInteractSpecific);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onEntityTickPre);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(ModProjectileEvents::onLivingExperienceDrop);
        NeoForge.EVENT_BUS.addListener(ToolRuneUtilityEvents::onLeftClickBlock);
    }
}
