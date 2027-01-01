package com.hkin.programmable_staff.client.particle;

import com.hkin.programmable_staff.client.renderer.SpellParticles;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A single short-lived particle packet draws the whole inward spiral, regardless of how many blocks vanished. */
public final class ImplosionParticle extends TextureSheetParticle {
    private final int count;
    private final float offset;

    private ImplosionParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, int count) {
        super(level, x, y, z);
        this.count = count;
        offset = random.nextFloat() * Mth.TWO_PI;
        lifetime = 9;
        hasPhysics = false;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        if (++age >= lifetime) remove();
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partial) {
        Vec3 eye = camera.getPosition();
        float cx = (float) (x - eye.x), cy = (float) (y - eye.y), cz = (float) (z - eye.z);
        var left = camera.getLeftVector();
        var up = camera.getUpVector();
        int perArm = count / 3;
        for (int i = 0; i < count; ++i) {
            // Infall accelerates, with outer sparks reaching the center last.
            float along = (i % perArm) / (perArm - 1F);
            float t = Mth.clamp((age + partial - along * 1.6F) / (lifetime - 1.6F), 0, 1);
            if (t <= 0 || t >= 1) continue;
            float radius = (.53F + along * 1.18F) * (1 - t * t);
            float angle = offset + (i / perArm) * Mth.TWO_PI / 3 + along * 1.44F - t * t * 3.1F;
            float dx = Mth.cos(angle) * radius, dy = Mth.sin(angle) * radius;
            boolean amber = i % 3 == 0;
            setColor(amber ? 1 : .76F, amber ? .71F : .52F, amber ? .41F : 1);
            alpha = Math.min(1, Math.min(t * 6, (1 - t) * 9));
            quadSize = (.045F + .014F * (i % 3)) * (1 - .25F * t);
            renderRotatedQuad(buffer, camera.rotation(),
                    cx + left.x * dx + up.x * dy, cy + left.y * dx + up.y * dy, cz + left.z * dx + up.z * dy, partial);
        }
    }

    @Override
    protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    @Override
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override
    public AABB getRenderBoundingBox(float partialTick) {
        return new AABB(x - 1.8, y - 1.8, z - 1.8, x + 1.8, y + 1.8, z + 1.8);
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            ParticleStatus quality = Minecraft.getInstance().options.particles().get();
            if (quality == ParticleStatus.MINIMAL) return null;
            SpellParticles.burst(level, new Vec3(x, y, z), Vec3.ZERO, SpellParticles.COLLAPSE, 384);
            return new ImplosionParticle(level, x, y, z, sprites, quality == ParticleStatus.DECREASED ? 18 : 48);
        }
    }
}
