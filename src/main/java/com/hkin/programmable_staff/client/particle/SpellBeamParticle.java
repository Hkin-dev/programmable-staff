package com.hkin.programmable_staff.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;

/** Entire beam and endpoint flare drawn locally from a single bounded message. */
public final class SpellBeamParticle extends TextureSheetParticle {
    private final Vec3 delta, side, up;
    private final boolean saber;
    private final int steps;
    private static final ArrayDeque<WeakReference<SpellBeamParticle>> ACTIVE = new ArrayDeque<>();

    private SpellBeamParticle(ClientLevel level, double x, double y, double z,
                              Vec3 delta, boolean saber, SpriteSet sprites, boolean reduced) {
        super(level, x, y, z);
        this.delta = delta;
        this.saber = saber;
        Vec3 forward = delta.normalize();
        side = forward.cross(Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        up = side.cross(forward).normalize();
        steps = Math.clamp((int) Math.ceil(delta.length() * 6), 8, reduced ? 72 : 144);
        lifetime = 6; hasPhysics = false; xd = yd = zd = 0;
        pickSprite(sprites);
    }

    @Override public void tick() { if (++age >= lifetime) remove(); }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override public AABB getRenderBoundingBox(float partialTick) {
        return new AABB(x - delta.x / 2, y - delta.y / 2, z - delta.z / 2,
                x + delta.x / 2, y + delta.y / 2, z + delta.z / 2).inflate(.5);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 origin = new Vec3(x, y, z).subtract(delta.scale(.5)).subtract(camera.getPosition());
        alpha = .85F * Math.clamp((lifetime - age - partialTick) / 4, 0, 1);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double px = origin.x + delta.x * t, py = origin.y + delta.y * t, pz = origin.z + delta.z * t;
            spark(buffer, camera, px, py, pz, saber ? 0xE9FBFF : 0x55E6FF, .04F, partialTick);
            if (saber) {
                double width = .045 + .015 * Math.sin(t * Math.PI * 10);
                spark(buffer, camera, px + side.x * width, py + side.y * width, pz + side.z * width,
                        0xB14DFF, .032F, partialTick);
                spark(buffer, camera, px - side.x * width, py - side.y * width, pz - side.z * width,
                        0xB14DFF, .032F, partialTick);
            }
        }
        for (int i = 0; i < 16; i++) {
            double angle = Math.PI * 2 * i / 16;
            double r = (saber ? .28 : .16) * (1 + age * .08);
            spark(buffer, camera, origin.x + delta.x + (side.x * Math.cos(angle) + up.x * Math.sin(angle)) * r,
                    origin.y + delta.y + (side.y * Math.cos(angle) + up.y * Math.sin(angle)) * r,
                    origin.z + delta.z + (side.z * Math.cos(angle) + up.z * Math.sin(angle)) * r,
                    saber ? 0xB14DFF : 0x55E6FF, .03F, partialTick);
        }
    }

    private void spark(VertexConsumer buffer, Camera camera, double px, double py, double pz,
                       int color, float size, float partialTick) {
        rCol = ((color >> 16) & 255) / 255F; gCol = ((color >> 8) & 255) / 255F; bCol = (color & 255) / 255F;
        quadSize = size;
        renderRotatedQuad(buffer, camera.rotation(), (float) px, (float) py, (float) pz, partialTick);
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final boolean saber;
        public Provider(SpriteSet sprites, boolean saber) { this.sprites = sprites; this.saber = saber; }
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double dx, double dy, double dz) {
            ParticleStatus quality = Minecraft.getInstance().options.particles().get();
            if (quality == ParticleStatus.MINIMAL) return null;
            Vec3 delta = new Vec3(dx, dy, dz);
            if (!Double.isFinite(delta.lengthSqr()) || delta.lengthSqr() < 1E-8 || delta.lengthSqr() > 73 * 73) return null;
            ACTIVE.removeIf(ref -> { var p = ref.get(); return p == null || !p.isAlive() || p.level != level; });
            int limit = quality == ParticleStatus.DECREASED ? 12 : 24;
            while (ACTIVE.size() >= limit) { var p = ACTIVE.removeFirst().get(); if (p != null) p.remove(); }
            var particle = new SpellBeamParticle(level, x, y, z, delta, saber, sprites, quality == ParticleStatus.DECREASED);
            ACTIVE.addLast(new WeakReference<>(particle));
            return particle;
        }
    }
}
