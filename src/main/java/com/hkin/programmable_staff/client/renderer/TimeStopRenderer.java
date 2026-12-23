package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.TimeStopPayload;
import com.hkin.programmable_staff.spell.TimeStop;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class TimeStopRenderer {
    public interface HeldParticle {
        boolean programmable_staff$holdParticle();
    }

    private static ShaderInstance program;
    private static final WorldSpellPass PASS = new WorldSpellPass();

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "time_stop"),
                DefaultVertexFormat.POSITION), shader -> program = shader);
    }

    @SubscribeEvent
    public static void lockActions(InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (player != null && TimeStop.frozen(player)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) PASS.release();
    }

    public static boolean hideClouds() {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        for (var field : TimeStop.fields(mc.level)) {
            long age = mc.level.getGameTime() - field.start();
            if (age > 36 && age < TimeStop.RELEASE + 12
                    && field.center().distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())
                    <= TimeStop.RADIUS * TimeStop.RADIUS) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var fields = TimeStop.fields(mc.level);
        if (fields.isEmpty()) {
            PASS.release();
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        long now = mc.level.getGameTime();
        double partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var order = new ArrayList<>(fields);
        order.sort(Comparator.comparingDouble(s -> s.center().distanceToSqr(camera)));
        // Limit full-screen passes in a crowd. Only the nearest dial controls the color grade.
        for (int i = Math.min(3, order.size()) - 1; i >= 0; i--) {
            TimeStopPayload field = order.get(i);
            double age = now - field.start() + partial;
            Vec3 center = field.center().subtract(camera);
            double d = center.length();
            if (age <= 0 || age >= TimeStop.DURATION || d >= TimeStop.VISIBLE) continue;
            float fade = (float)Math.clamp((TimeStop.VISIBLE - d) / 64, 0.0, 1.0);
            float world = i == 0 ? 1 : 0;
            PASS.draw(mc, event, program, center, shader -> {
                shader.safeGetUniform("Phase").set((float)age, field.yaw(), field.tilt(), (float)TimeStop.DURATION);
                shader.safeGetUniform("Extent").set((float)TimeStop.RADIUS, (float)TimeStop.FACE_HEIGHT,
                        (float)TimeStop.CHARGE, (float)TimeStop.HOLD);
                shader.safeGetUniform("Strength").set(fade, world);
            });
        }
    }
}
