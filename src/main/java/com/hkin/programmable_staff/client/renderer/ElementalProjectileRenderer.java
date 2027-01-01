package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A tiny star, a stepped ice crystal and an animated dark core. */
public final class ElementalProjectileRenderer extends EntityRenderer<ElementalProjectile> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final ResourceLocation MINI = ProjectilePixels.texture("mini_magic_bolt");
    private static final ResourceLocation[] HORIZON = {
            ProjectilePixels.texture("black_hole_0"), ProjectilePixels.texture("black_hole_1"),
            ProjectilePixels.texture("black_hole_2"), ProjectilePixels.texture("black_hole_3"),
            ProjectilePixels.texture("black_hole_4"), ProjectilePixels.texture("black_hole_5")
    };
    private static final int FROST = 0xFFEFFFFF, SKY = 0xFF9BFAFF, BLUE = 0xFF46BEFF, DEEP = 0xFF3472CB;

    public ElementalProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public Vec3 getRenderOffset(ElementalProjectile shot, float partial) {
        return ProjectileMotion.offset(shot, partial);
    }

    @Override
    public ResourceLocation getTextureLocation(ElementalProjectile shot) {
        if (shot.isIce()) return WHITE;
        if (!shot.isBlackHole()) return MINI;
        return HORIZON[Math.floorMod(shot.tickCount / 2 + shot.getId(), HORIZON.length)];
    }

    @Override
    public void render(ElementalProjectile shot, float yaw, float partial, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        stack.pushPose();
        float age = shot.tickCount + partial;
        float seed = (shot.getId() & 255) * 2.4F;
        if (shot.isIce() && ProjectileBatch.submit(shot, partial, seed)) {
            stack.popPose();
            super.render(shot, yaw, partial, stack, buffers, light);
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(shot)));
        if (shot.isIce()) {
            ProjectileMotion.align(stack, shot, partial);
            stack.mulPose(Axis.ZP.rotation(seed + age * .13F));
            ice(stack, out, shot.isShard());
        } else {
            stack.mulPose(entityRenderDispatcher.cameraOrientation());
            if (shot.isBlackHole()) {
                ProjectilePixels.sprite(out, stack.last(), .57F, 0, 0xFFFFFFFF);
            } else {
                mini(stack, buffers, out, shot, age, seed);
            }
        }
        stack.popPose();
        super.render(shot, yaw, partial, stack, buffers, light);
    }

    private void mini(PoseStack stack, MultiBufferSource buffers, VertexConsumer core,
                      ElementalProjectile shot, float age, float seed) {
        float phase = age * .74F + seed;
        ProjectilePixels.sprite(core, stack.last(), .132F + .006F * Mth.sin(phase), 0, 0xFFFFFFFF);

        Vector3f travel = shot.getDeltaMovement().toVector3f();
        if (travel.lengthSquared() < .0001F) return;
        entityRenderDispatcher.cameraOrientation().transformInverse(travel.normalize());
        float side = Mth.sqrt(travel.x * travel.x + travel.y * travel.y);
        if (side < .15F) return;
        stack.mulPose(Axis.ZP.rotation((float) Mth.atan2(travel.y, travel.x)));
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for (int i = 0; i < 2; i++) {
            float t = Mth.frac(phase * .26F + i * .5F);
            float x = -(.10F + .33F * t) * side;
            float y = (i == 0 ? .10F : -.086F) * (.5F + t);
            float size = .021F * Mth.sin(t * Mth.PI);
            mote(out, stack.last(), x, y, size, i == 0 ? 0xFFF6EBFF : 0xFFCDB0FF);
        }
    }

    private static void mote(VertexConsumer out, PoseStack.Pose pose, float x, float y, float r, int color) {
        face(pose, out, x - r, y - r, x + r, y + r, -.012F, color);
    }

    // The shaft narrows by one texel per step. A continuous longitudinal highlight
    // on each side keeps the ridges readable while the crystal rolls.
    static void ice(PoseStack stack, VertexConsumer out, boolean shard) {
        float unit = (shard ? .36F : 1F) / 38;
        stack.scale(unit, unit, unit);
        tier(stack, out, 0, 0, 1, -17, -15);
        tier(stack, out, 0, 0, 3, -15, -13);
        tier(stack, out, 0, 0, 5, -13, -11);
        tier(stack, out, 0, 0, 6, -11, -7);
        tier(stack, out, 0, 0, 5, -7, -2);
        tier(stack, out, 0, 0, 4, -2, 4);
        tier(stack, out, 0, 0, 3, 4, 10);
        tier(stack, out, 0, 0, 2, 10, 17);
        tier(stack, out, 0, 0, 1, 17, 24);
        if (shard) return;
        // Split points sweep out and back from the base.
        for (int i = 0; i < 4; i++) {
            tier(stack, out, 5, 0, 2, -13, -9);
            tier(stack, out, 7, 0, 2, -15, -12);
            tier(stack, out, 9, 0, 1, -19 + i % 2 * 2, -14);
            stack.mulPose(Axis.ZP.rotationDegrees(90));
        }
    }

    private static void tier(PoseStack stack, VertexConsumer out, int x, int y, int r, int back, int front) {
        stack.pushPose();
        stack.translate(x, y, 0);
        face(stack.last(), out, -r, -r, r, r, back, r <= 2 ? FROST : SKY);
        face(stack.last(), out, -r, -r, r, r, front, FROST);
        for (int side = 0; side < 4; side++) {
            int glint = r >= 3 ? 2 : 1;
            int blue = side < 2 || r <= 2 ? SKY : BLUE;
            if (r > 1) {
                stripe(stack.last(), out, -r, -glint, r, back, front, r >= 5 && side >= 2 ? DEEP : BLUE);
                stripe(stack.last(), out, glint, r, r, back, front, SKY);
            }
            stripe(stack.last(), out, -glint, 0, r, back, front, blue);
            stripe(stack.last(), out, 0, glint, r, back, front, FROST);
            stack.mulPose(Axis.ZP.rotationDegrees(90));
        }
        stack.popPose();
    }

    private static void stripe(PoseStack.Pose pose, VertexConsumer out, int left, int right, int y,
                               int back, int front, int color) {
        ProjectilePixels.corner(out, pose, left, y, back, color, 0, 0);
        ProjectilePixels.corner(out, pose, left, y, front, color, 0, 1);
        ProjectilePixels.corner(out, pose, right, y, front, color, 1, 1);
        ProjectilePixels.corner(out, pose, right, y, back, color, 1, 0);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer out, float left, float bottom, float right,
                             float top, float z, int color) {
        ProjectilePixels.corner(out, pose, left, bottom, z, color, 0, 0);
        ProjectilePixels.corner(out, pose, right, bottom, z, color, 1, 0);
        ProjectilePixels.corner(out, pose, right, top, z, color, 1, 1);
        ProjectilePixels.corner(out, pose, left, top, z, color, 0, 1);
    }
}
