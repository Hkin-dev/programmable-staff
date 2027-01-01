package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.WeakHashMap;

/** Render-only attachment. The server still traces and damages from the original ray. */
public final class StaffTip {
    private record Sample(int tick, Vec3 point, boolean firstPerson, boolean drawing) { }
    private static final WeakHashMap<LivingEntity, Sample> TIPS = new WeakHashMap<>();

    private StaffTip() { }

    static void remember(PoseStack.Pose pose, float x, float y, float z, boolean firstPerson, boolean drawing) {
        var holder = StaffHeldContext.holder();
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (holder == null || firstPerson && camera.getEntity() != holder) return;
        Vector3f point = pose.pose().transformPosition(x, y, z, new Vector3f());
        RenderSystem.getModelViewMatrix().transformPosition(point);
        if (point.z >= -.05F) return;
        if (firstPerson) {
            // Hand and world FOV may differ. Save normalized screen coordinates.
            RenderSystem.getProjectionMatrix().transformProject(point);
            if (!point.isFinite() || Math.abs(point.x) > 1 || Math.abs(point.y) > 1) return;
            TIPS.put(holder, new Sample(holder.tickCount, new Vec3(point), true, false));
        } else {
            Vec3 world = camera.getPosition().add(new Vec3(point.rotate(camera.rotation())));
            if (world.distanceToSqr(holder.getEyePosition()) < 9) {
                TIPS.put(holder, new Sample(holder.tickCount, world, false, drawing));
            }
        }
    }

    /** Resolve the shooter just once, using the transmitted eye position. */
    public static LivingEntity shooter(Vec3 origin) {
        LivingEntity nearest = null;
        double best = .75 * .75;
        for (var holder : TIPS.keySet()) {
            if (holder.level() != Minecraft.getInstance().level || !holder.isAlive()) continue;
            Sample sample = TIPS.get(holder);
            if (sample == null || holder.tickCount - sample.tick > 5) continue;
            double distance = holder.getEyePosition().distanceToSqr(origin);
            if (distance < best) {
                nearest = holder;
                best = distance;
            }
        }
        return nearest;
    }

    /** Only the vanilla third-person cast needs to finish the forward push. */
    public static boolean drawing(LivingEntity shooter) {
        Sample tip = shooter == null ? null : TIPS.get(shooter);
        return tip != null && tip.drawing && shooter.tickCount - tip.tick <= 2;
    }

    public static Vec3 start(LivingEntity holder, Camera camera, Vec3 origin, Vec3 delta) {
        Sample tip = holder == null ? null : TIPS.get(holder);
        if (tip == null || holder.tickCount - tip.tick > 6) return origin;
        if (!tip.firstPerson) {
            Vec3 offset = tip.point.subtract(camera.getPosition()).subtract(origin);
            return origin.add(offset.scale(Math.min(1, .85 * delta.length() / Math.max(.01, offset.length()))));
        }
        if (camera.getEntity() != holder || camera.isDetached()) return origin;
        var projection = RenderSystem.getProjectionMatrix();
        Vector3f ray = new Vector3f((float)tip.point.x / projection.m00(),
                (float)tip.point.y / projection.m11(), -1).rotate(camera.rotation());
        return ray.isFinite() ? new Vec3(ray).scale(Math.min(1.25, delta.length() * .6)) : origin;
    }
}
