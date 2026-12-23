package com.hkin.programmable_staff.client.particle;

import com.hkin.programmable_staff.client.renderer.StaffTip;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;

/** Entire beam and endpoint flare drawn locally from a single bounded message. */
public final class SpellBeamParticle extends TextureSheetParticle {
    private final Vec3 delta, side, up;
    private final LivingEntity shooter;
    private final boolean saber;
    private final boolean reduced;
    private static final ArrayDeque<WeakReference<SpellBeamParticle>> ACTIVE = new ArrayDeque<>();

    private SpellBeamParticle(ClientLevel level, double x, double y, double z,
                              Vec3 delta, boolean saber, SpriteSet sprites, boolean reduced) {
        super(level, x, y, z);
        this.delta = delta;
        shooter = StaffTip.shooter(new Vec3(x, y, z).subtract(delta.scale(.5)));
        this.saber = saber;
        Vec3 forward = delta.normalize();
        side = forward.cross(Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        up = side.cross(forward).normalize();
        this.reduced = reduced;
        lifetime = 6; hasPhysics = false; xd = yd = zd = 0;
        pickSprite(sprites);
    }

    @Override public void tick() { if (++age >= lifetime) remove(); }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override public AABB getRenderBoundingBox(float partialTick) {
        return new AABB(x - delta.x / 2, y - delta.y / 2, z - delta.z / 2,
                x + delta.x / 2, y + delta.y / 2, z + delta.z / 2).inflate(2);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 origin = new Vec3(x, y, z).subtract(delta.scale(.5)).subtract(camera.getPosition());
        Vec3 end = origin.add(delta);
        Vec3 start = StaffTip.start(shooter, camera, origin, delta);
        Vec3 across = end.subtract(start).cross(start).normalize();
        float fade = Math.clamp((lifetime - age - partialTick) / 4, 0, 1);
        int rim = saber ? 0xFFA72D : 0x447DFF;
        if (!reduced) ribbon(buffer, start, end, across.scale(saber ? .030 : .022), rim, .32F * fade);
        ribbon(buffer, start, end, across.scale(saber ? .012 : .008), saber ? 0xFFE488 : 0x55E6FF, .92F * fade);
        alpha = .85F * fade;
        int count = reduced ? 6 : 12;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            double r = (saber ? .23 : .14) * (1 + (age + partialTick) * .12);
            spark(buffer, camera, origin.x + delta.x + (side.x * Math.cos(angle) + up.x * Math.sin(angle)) * r,
                    origin.y + delta.y + (side.y * Math.cos(angle) + up.y * Math.sin(angle)) * r,
                    origin.z + delta.z + (side.z * Math.cos(angle) + up.z * Math.sin(angle)) * r,
                    saber ? 0xFFA72D : 0x55E6FF, .03F, partialTick);
        }
    }

    // A single camera-facing strip avoids gaps on long beams and hundreds of overlapping sprites.
    private void ribbon(VertexConsumer out, Vec3 a, Vec3 b, Vec3 offset, int color, float opacity) {
        int argb = (Math.round(opacity * 255) << 24) | color;
        corner(out, a.subtract(offset), argb);
        corner(out, b.subtract(offset), argb);
        corner(out, b.add(offset), argb);
        corner(out, a.add(offset), argb);
    }

    private void corner(VertexConsumer out, Vec3 point, int argb) {
        out.addVertex((float)point.x, (float)point.y, (float)point.z)
                .setUv(sprite.getU(.5625F), sprite.getV(.5625F))
                .setColor(argb).setLight(LightTexture.FULL_BRIGHT);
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
