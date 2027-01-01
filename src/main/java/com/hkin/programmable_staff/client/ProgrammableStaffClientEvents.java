package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import com.hkin.programmable_staff.client.particle.ImplosionParticle;
import com.hkin.programmable_staff.client.particle.MagicCircleParticle;
import com.hkin.programmable_staff.client.particle.SpellBeamParticle;
import com.hkin.programmable_staff.particle.ModParticles;
import com.hkin.programmable_staff.client.model.ApprenticeStaffModel;
import com.hkin.programmable_staff.client.model.KingOrangeStaffModel;
import com.hkin.programmable_staff.client.model.ModularStaffModel;
import com.hkin.programmable_staff.client.model.ProgrammableStaffModelLayers;
import com.hkin.programmable_staff.client.renderer.BlenderStaffItemRenderer;
import com.hkin.programmable_staff.client.renderer.ElementalProjectileRenderer;
import com.hkin.programmable_staff.client.renderer.MagicBoltProjectileRenderer;
import com.hkin.programmable_staff.client.renderer.SawBladeProjectileRenderer;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.item.ModItems;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ProgrammableStaffClientEvents {
    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(StaffEditMenu.TYPE.get(), StaffEditScreen::new);
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.IMPLOSION.get(), ImplosionParticle.Provider::new);
        event.registerSpriteSet(ModParticles.CAST_CIRCLE.get(), MagicCircleParticle.Provider::new);
        event.registerSpriteSet(ModParticles.ARCANE_BEAM.get(), sprites -> new SpellBeamParticle.Provider(sprites, false));
        event.registerSpriteSet(ModParticles.SABER_BEAM.get(), sprites -> new SpellBeamParticle.Provider(sprites, true));
    }

    private static BlenderStaffItemRenderer staffRenderer;

    private static BlenderStaffItemRenderer staffRenderer() {
        if (staffRenderer == null) staffRenderer = new BlenderStaffItemRenderer();
        return staffRenderer;
    }

    @SubscribeEvent
    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(staffRenderer());
    }

    private ProgrammableStaffClientEvents() {
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ProgrammableStaffModelLayers.KING_ORANGE_STAFF, KingOrangeStaffModel::createBodyLayer);
        event.registerLayerDefinition(ProgrammableStaffModelLayers.APPRENTICE_STAFF, ApprenticeStaffModel::createBodyLayer);
        event.registerLayerDefinition(ProgrammableStaffModelLayers.GALE_STAFF,
                () -> ModularStaffModel.createBodyLayer(ModularStaffModel.Style.GALE));
        event.registerLayerDefinition(ProgrammableStaffModelLayers.WEAVER_STAFF,
                () -> ModularStaffModel.createBodyLayer(ModularStaffModel.Style.WEAVER));
        event.registerLayerDefinition(ProgrammableStaffModelLayers.SIEGE_STAFF,
                () -> ModularStaffModel.createBodyLayer(ModularStaffModel.Style.SIEGE));
        event.registerLayerDefinition(ProgrammableStaffModelLayers.CONDUIT_STAFF,
                () -> ModularStaffModel.createBodyLayer(ModularStaffModel.Style.CONDUIT));
        event.registerLayerDefinition(ProgrammableStaffModelLayers.CHAOS_STAFF,
                () -> ModularStaffModel.createBodyLayer(ModularStaffModel.Style.CHAOS));
    }

    @SubscribeEvent
    public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MINI_MAGIC_BOLT.get(), ElementalProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.ICICLE.get(), ElementalProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.BLACK_HOLE.get(), ElementalProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.ICE_SHARD.get(), ElementalProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BOLT.get(), MagicBoltProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.SAW_BLADE.get(), SawBladeProjectileRenderer::new);
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        IClientItemExtensions blenderStaffRenderer = new IClientItemExtensions() {
            @Override
            public BlenderStaffItemRenderer getCustomRenderer() {
                return staffRenderer();
            }
        };
        ModItems.registeredStaffs().forEach(staff -> event.registerItem(blenderStaffRenderer, staff));
    }
}
