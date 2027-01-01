package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.client.renderer.ProjectileMotion;
import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.spell.SpellFlight;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Limit the caster's own shots near the muzzle or a front-facing camera. */
@Mixin(EntityRenderDispatcher.class)
abstract class SpellLaunchMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void programmable_staff$hide(Entity entity, double x, double y, double z, float yaw, float partial,
                                         PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (com.hkin.programmable_staff.spell.FlightRune.hidden(entity)) ci.cancel();
    }

    // Bracket both the model and Minecraft's separate burning overlay. The dispatcher's
    // second translation begins the shadow/debug passes, which must use the original pose.
    @Inject(method = "render", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void programmable_staff$begin(Entity entity, double x, double y, double z, float yaw, float partial,
                                         PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!programmable_staff$projectile(entity)) return;
        stack.pushPose();
        float scale = programmable_staff$launchScale(entity, partial, x, y, z);
        if (scale < 1) stack.scale(scale, scale, scale);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
    private void programmable_staff$end(Entity entity, double x, double y, double z, float yaw, float partial,
                                       PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (programmable_staff$projectile(entity)) stack.popPose();
    }

    private static boolean programmable_staff$projectile(Entity entity) {
        boolean spell = entity instanceof AbstractSpellProjectile
                || (entity instanceof AbstractArrow || entity instanceof LargeFireball || entity instanceof PrimedTnt)
                && entity.hasData(SpellFlight.MARK);
        // A stationary or returning shot can stay in front of either camera indefinitely.
        return spell && (entity.tickCount <= 16 || Minecraft.getInstance().options.getCameraType().isMirrored()
                || entity.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 16);
    }

    private static float programmable_staff$launchScale(Entity entity, float partial, double x, double y, double z) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        if (mc.player == null || camera.getEntity() != mc.player
                || camera.isDetached() && !mc.options.getCameraType().isMirrored()) return 1;
        if (entity instanceof AbstractSpellProjectile spell ? spell.getOwner() != mc.player
                : !mc.player.getUUID().equals(entity.getData(SpellFlight.MARK).caster())) return 1;
        // Dispatcher arguments still point at the vanilla position. Match the
        // translation already applied to the model before computing its apparent size.
        if (entity instanceof AbstractSpellProjectile shot) {
            var offset = ProjectileMotion.offset(shot, partial);
            x += offset.x;
            y += offset.y;
            z += offset.z;
        }
        double distance = Math.sqrt(x * x + y * y + z * z);
        double fullSizeAt = entity instanceof LargeFireball ? 9 : entity instanceof PrimedTnt ? 7 : 4.5;
        float ramp = (float) Math.clamp((distance - .55) / (fullSizeAt - .55), 0, 1);
        if (camera.isDetached()) {
            // In the front view the projectile flies straight through the lens.
            // Ease it out before the near plane, independently of projectile age.
            return Math.max(.001F, ramp * ramp * (3 - 2 * ramp));
        }
        float normal = Math.max(Math.max(.001F, ramp), Math.clamp((entity.tickCount + partial - 11) / 5, 0, 1));
        float close = ProjectileMotion.nearScale(distance);
        return Math.min(close, Math.max(normal, .055F));
    }
}
