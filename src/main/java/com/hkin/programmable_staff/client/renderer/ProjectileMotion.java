package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.WeakHashMap;

/** Keep both render passes on one flight segment, even if a velocity packet
 * resets the vanilla previous position between two frames (zero yaw and pitch). */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class ProjectileMotion {
    private static final WeakHashMap<AbstractSpellProjectile, ProjectileMotion> FLIGHTS = new WeakHashMap<>();
    private static final double REBASE_DISTANCE_SQR = 8 * 8;
    private Vec3 from, to, velocity, bend;
    private float oldYaw, oldPitch, yaw, pitch;

    private ProjectileMotion() { }

    /** Preserve a visible aiming pip on a held spell, even after muzzle easing ends. */
    public static float nearScale(double distance) {
        return (float)Math.clamp(distance * (.055 + .118 * distance), .001, 1);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) FLIGHTS.clear();
    }

    @SubscribeEvent
    public static void capture(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractSpellProjectile shot && shot.level().isClientSide()) {
            FLIGHTS.computeIfAbsent(shot, ignored -> new ProjectileMotion()).advance(
                    new Vec3(shot.xOld, shot.yOld, shot.zOld), shot.position());
        }
    }

    private void advance(Vec3 origin, Vec3 end) {
        boolean reset = to == null || to.distanceToSqr(origin) > REBASE_DISTANCE_SQR;
        from = reset ? origin : to;
        // A burst of late packets can correct several ticks at once. Remove 20% of
        // the residual per tick, capped at a quarter of the current step while moving.
        Vec3 error = from.subtract(origin);
        double errorSqr = error.lengthSqr();
        to = end;
        if (errorSqr > 1.0E-6) {
            double travelSqr = origin.distanceToSqr(end);
            double correction = travelSqr < 1.0E-6 ? .2 : Math.min(.2, Math.sqrt(travelSqr / errorSqr) / 4);
            to = end.add(error.scale(1 - correction));
        }
        Vec3 step = to.subtract(from);
        // Cubic Hermite interpolation. Carry the previous segment's exit velocity
        // through a turn. Do not curve back past a reversal or a teleport.
        bend = reset || velocity.dot(step) <= 0 || velocity.lengthSqr() > 4 * step.lengthSqr()
                ? Vec3.ZERO : velocity.subtract(step);
        velocity = step;
        oldYaw = yaw;
        oldPitch = pitch;
        if (step.lengthSqr() > 1.0E-6) {
            if (step.horizontalDistanceSqr() > 1.0E-8)
                yaw = (float) (Mth.atan2(step.x, step.z) * Mth.RAD_TO_DEG);
            pitch = (float) (Mth.atan2(step.y, step.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        if (reset) { oldYaw = yaw; oldPitch = pitch; }
    }

    public static Vec3 offset(AbstractSpellProjectile shot, float partial) {
        var motion = FLIGHTS.get(shot);
        if (motion == null || motion.to.distanceToSqr(shot.position()) > REBASE_DISTANCE_SQR) return Vec3.ZERO;
        // LevelRenderer has already translated by lerp(xOld, x). Adjust only the model.
        double weight = partial * (1 - partial) * (1 - partial);
        return new Vec3(
                Mth.lerp(partial, motion.from.x - shot.xOld, motion.to.x - shot.getX()) + weight * motion.bend.x,
                Mth.lerp(partial, motion.from.y - shot.yOld, motion.to.y - shot.getY()) + weight * motion.bend.y,
                Mth.lerp(partial, motion.from.z - shot.zOld, motion.to.z - shot.getZ()) + weight * motion.bend.z);
    }

    static void align(PoseStack poses, AbstractSpellProjectile shot, float partial) {
        var motion = FLIGHTS.get(shot);
        float yaw, pitch;
        if (motion == null) {
            Vec3 step = shot.getDeltaMovement();
            if (step.lengthSqr() < 1.0E-6) return;
            yaw = (float) (Mth.atan2(step.x, step.z) * Mth.RAD_TO_DEG);
            pitch = (float) (Mth.atan2(step.y, step.horizontalDistance()) * Mth.RAD_TO_DEG);
        } else {
            yaw = Mth.rotLerp(partial, motion.oldYaw, motion.yaw);
            pitch = Mth.lerp(partial, motion.oldPitch, motion.pitch);
        }
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        poses.mulPose(Axis.XP.rotationDegrees(-pitch));
    }
}
