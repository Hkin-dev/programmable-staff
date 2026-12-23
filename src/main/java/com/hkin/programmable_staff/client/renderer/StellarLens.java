package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.Supernova;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.io.IOException;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
final class StellarLens {
    private static ShaderInstance program;
    private static final WorldSpellPass PASS = new WorldSpellPass();

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "supernova"),
                DefaultVertexFormat.POSITION), shader -> program = shader);
    }

    static void release() {
        PASS.release();
    }

    static void draw(Minecraft mc, RenderLevelStageEvent event, Vec3 core, double ticks, float yaw,
                     double weight, boolean environment) {
        PASS.draw(mc, event, program, core, shader -> {
            shader.safeGetUniform("Phase").set((float)(ticks / 20), (float)Supernova.horizon(ticks),
                    (float)Supernova.shock(ticks), yaw);
            shader.safeGetUniform("Ground").set((float)Supernova.surfaceRadius(ticks),
                    (float)Supernova.smooth((Supernova.DURATION - ticks) / 18.0));
            shader.safeGetUniform("Strength").set((float)weight, environment ? 1f : 0f);
        });
    }
}
