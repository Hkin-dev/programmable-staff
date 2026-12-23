package com.hkin.programmable_staff.client.particle;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;

/** One network particle = one complete, short-lived 3D particle constellation. */
public final class MagicCircleParticle extends TextureSheetParticle {
    private final Vec3 forward, side, up;
    private final boolean reduced;
    private final float[] sample = new float[5];

    private MagicCircleParticle(ClientLevel level, double x, double y, double z,
                                double dx, double dy, double dz, SpriteSet sprites, boolean reduced) {
        super(level, x, y, z);
        this.reduced = reduced;
        Vec3 direction = new Vec3(dx, dy, dz);
        forward = direction.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : direction.normalize();
        Vec3 reference = Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        side = forward.cross(reference).normalize();
        up = side.cross(forward).normalize();
        lifetime = SpellCircleGeometry.LIFETIME;
        hasPhysics = false;
        xd = yd = zd = 0;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        // Stay at the release location; packet speed encodes a normal, not motion.
        if (++age >= lifetime) remove();
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 cameraPosition = camera.getPosition();
        double cx = x - cameraPosition.x, cy = y - cameraPosition.y, cz = z - cameraPosition.z;
        for (SpellCircleGeometry.Point point : reduced ? SpellCircleGeometry.REDUCED : SpellCircleGeometry.POINTS) {
            SpellCircleGeometry.sample(point, age + partialTick, sample);
            if (sample[4] <= .001F) continue;
            rCol = ((point.color() >> 16) & 255) / 255.0F;
            gCol = ((point.color() >> 8) & 255) / 255.0F;
            bCol = (point.color() & 255) / 255.0F;
            alpha = sample[4];
            quadSize = sample[3];
            float px = (float) (cx + side.x * sample[0] + up.x * sample[1] + forward.x * sample[2]);
            float py = (float) (cy + side.y * sample[0] + up.y * sample[1] + forward.y * sample[2]);
            float pz = (float) (cz + side.z * sample[0] + up.z * sample[1] + forward.z * sample[2]);
            renderRotatedQuad(buffer, camera.rotation(), px, py, pz, partialTick);
        }
    }

    @Override
    protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    @Override
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override
    public AABB getRenderBoundingBox(float partialTick) {
        // The default single-spark bounds would incorrectly cull the outer ring.
        return new AABB(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1);
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private static final int MAX_ACTIVE = 24;
        private final SpriteSet sprites;
        private final ArrayDeque<WeakReference<MagicCircleParticle>> active = new ArrayDeque<>();

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z, double dx, double dy, double dz) {
            ParticleStatus quality = Minecraft.getInstance().options.particles().get();
            if (quality == ParticleStatus.MINIMAL) return null;
            boolean reduced = quality == ParticleStatus.DECREASED;
            active.removeIf(ref -> {
                MagicCircleParticle particle = ref.get();
                return particle == null || !particle.isAlive() || particle.level != level;
            });
            // Bound rapid-fire / crowded-server cost without affecting casting or damage.
            while (active.size() >= (reduced ? 8 : MAX_ACTIVE)) {
                MagicCircleParticle oldest = active.removeFirst().get();
                if (oldest != null) oldest.remove();
            }
            MagicCircleParticle particle = new MagicCircleParticle(level, x, y, z, dx, dy, dz, sprites, reduced);
            active.addLast(new WeakReference<>(particle));
            return particle;
        }
    }
}
