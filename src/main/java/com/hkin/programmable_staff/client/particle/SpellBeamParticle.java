package com.hkin.programmable_staff.client.particle;

import com.hkin.programmable_staff.client.renderer.StaffTip;
import com.hkin.programmable_staff.network.SaberPathPayload;
import com.hkin.programmable_staff.particle.ModParticles;
import java.util.List;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;

/** One particle packet per ray. The client draws the saber strand or the spark impact. */
public final class SpellBeamParticle extends TextureSheetParticle {
    private static final int MAX_LASER_STEPS = 1024;
    private final Vec3 delta, forward, side, up;
    private final LivingEntity shooter;
    private List<Vec3> path;
    private AABB bounds;
    private int samples;
    private double pathLength;

    public static void receive(SaberPathPayload packet) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(packet.dimension())) return;
        var points = packet.points();
        Vec3 start = points.getFirst();
        // The first leg also works for a return shot whose start and end coincide.
        Vec3 leg = points.get(1).subtract(start);
        if (leg.lengthSqr() < 1e-8) return;
        Vec3 middle = start.add(leg.scale(.5));
        var particle = mc.particleEngine.createParticle(ModParticles.SABER_BEAM.get(),
                middle.x, middle.y, middle.z, leg.x, leg.y, leg.z);
        if (particle instanceof SpellBeamParticle beam) {
            beam.path = points;
            AABB box = new AABB(start, start);
            for (int i = 1; i < points.size(); i++) {
                Vec3 point = points.get(i);
                beam.pathLength += point.distanceTo(points.get(i - 1));
                box = box.minmax(new AABB(point, point));
            }
            beam.bounds = box.inflate(2.5);
        }
    }
    private final boolean saber;
    private final boolean reduced;
    private static final ArrayDeque<WeakReference<SpellBeamParticle>> ACTIVE = new ArrayDeque<>();

    private SpellBeamParticle(ClientLevel level, double x, double y, double z,
                              Vec3 delta, boolean saber, SpriteSet sprites, boolean reduced) {
        super(level, x, y, z);
        this.delta = delta;
        shooter = StaffTip.shooter(new Vec3(x, y, z).subtract(delta.scale(.5)));
        this.saber = saber;
        forward = delta.normalize();
        side = forward.cross(Math.abs(forward.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        up = side.cross(forward).normalize();
        this.reduced = reduced;
        lifetime = saber ? 7 : 6; hasPhysics = false; xd = yd = zd = 0;
        pickSprite(sprites);
    }

    @Override public void tick() { if (++age >= lifetime) remove(); }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override public AABB getRenderBoundingBox(float partialTick) {
        if (bounds != null) return bounds;
        return new AABB(x - delta.x / 2, y - delta.y / 2, z - delta.z / 2,
                x + delta.x / 2, y + delta.y / 2, z + delta.z / 2).inflate(2.5);
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        Vec3 origin = new Vec3(x, y, z).subtract(delta.scale(.5)).subtract(camera.getPosition());
        // Pull the hit just off the surface, otherwise a wall clips the entire flash.
        Vec3 hit = origin.add(delta).subtract(forward.scale(Math.min(.08, delta.length() * .2)));
        Vec3 launch = delta;
        if (path != null) {
            Vec3 end = path.getLast();
            Vec3 last = end.subtract(path.get(path.size() - 2));
            hit = end.subtract(camera.getPosition()).subtract(last.normalize().scale(Math.min(.025, last.length() * .2)));
            launch = forward.scale(Math.min(3, pathLength));
        }
        float t = Math.clamp((age + partialTick) / lifetime, 0, 1);
        Vec3 right = new Vec3(camera.getLeftVector()).scale(-1);
        Vec3 top = new Vec3(camera.getUpVector());
        double size = Math.min(1.4, Math.min(hit.length() * .24, .9 + hit.length() * .025));
        if (saber) {
            // Keep the impact and server timing intact. Let the hands come forward
            // before drawing the beam from a still-raised third-person staff.
            if (age + partialTick < 2 && StaffTip.drawing(shooter)) return;
            Vec3 tip = StaffTip.start(shooter, camera, origin, launch);
            // A close target or a missing model sample can put the start at the camera.
            if (tip.equals(origin) && origin.lengthSqr() < .09 && !camera.isDetached()) {
                double depth = Math.min(.65, launch.length() * .45);
                double hand = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT ? -1 : 1;
                tip = new Vec3(camera.getLookVector()).scale(depth).add(right.scale(hand * depth * .34)).subtract(top.scale(depth * .06));
            }
            Vec3 look = new Vec3(camera.getLookVector());
            samples = 0;
            if (path == null) laser(buffer, tip, hit, right, top, look, t, 0);
            else renderPath(buffer, camera.getPosition(), origin, tip, hit, right, top, look, t);
        } else {
            star(buffer, hit, right, top, .51 * size * (1 - t * t), 1 - t);
            if (!reduced && t < .52F && shooter != null && delta.lengthSqr() > 1) {
                Vec3 tip = StaffTip.start(shooter, camera, origin, delta);
                if (tip.lengthSqr() > .64 && tip.distanceToSqr(hit) > 1) {
                    star(buffer, tip, right, top, .06 * (1 - t), 1 - t * 1.8F);
                }
            }
        }
        int count = reduced ? 4 : 10;
        for (int i = 0; i < count; i++) {
            double angle = i * 2.4 + .35;
            double radius = (.22 + .66 * t) * (.7 + .18 * (i % 4)) * size;
            Vec3 p = hit.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius))
                    .subtract(forward.scale((i % 3) * t * .17 * size));
            double r = (.026 + .015 * (i % 3)) * (1 - t) * size;
            pixel(buffer, p, right, top, r, (i & 1) == 0 ? 0xFFF8C4 : 0xFFAD29, 1 - t * t);
        }
    }

    // A white-hot, stepped cross. The four embers of the carrier use the same palette.
    private void star(VertexConsumer out, Vec3 p, Vec3 right, Vec3 up, double radius, float alpha) {
        for (int i = 0; i < 3; i++) {
            double r = radius * (1 - .26 * i);
            int rgb = i == 0 ? 0xFF811C : i == 1 ? 0xFFDA41 : 0xFFFFE5;
            Vec3 a = right.scale(r), b = up.scale(r);
            Vec3 w = right.scale(r * .115), h = up.scale(r * .115);
            quad(out, p.subtract(a), p.subtract(h), p.add(a), p.add(h), rgb, alpha);
            quad(out, p.subtract(w), p.subtract(b), p.add(w), p.add(b), rgb, alpha);
            pixel(out, p, right, up, r * .19, rgb, alpha);
        }
    }

    private void pixel(VertexConsumer out, Vec3 p, Vec3 right, Vec3 up, double r, int rgb, float alpha) {
        // Camera-facing squares have fixed winding. Avoid temporary vectors and
        // a backface test for every corner of every sample in a split cast.
        int argb = (Math.round(alpha * 255) << 24) | rgb;
        pixelCorner(out, p, right, up, -r, -r, argb);
        pixelCorner(out, p, right, up,  r, -r, argb);
        pixelCorner(out, p, right, up,  r,  r, argb);
        pixelCorner(out, p, right, up, -r,  r, argb);
    }

    private void pixelCorner(VertexConsumer out, Vec3 p, Vec3 right, Vec3 up, double u, double v, int argb) {
        out.addVertex((float)(p.x + u * right.x + v * up.x),
                        (float)(p.y + u * right.y + v * up.y),
                        (float)(p.z + u * right.z + v * up.z))
                .setUv(sprite.getU(.5625F), sprite.getV(.5625F))
                .setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    private void renderPath(VertexConsumer out, Vec3 camera, Vec3 origin, Vec3 tip, Vec3 hit,
                            Vec3 right, Vec3 top, Vec3 look, float t) {
        Vec3 previous = tip;
        Vec3 offset = tip.subtract(origin);
        double traveled = 0, gap = 0;
        for (int i = 1; i < path.size() && samples < MAX_LASER_STEPS; i++) {
            Vec3 p = path.get(i);
            traveled += p.distanceTo(path.get(i - 1));
            // Blend only the muzzle attachment. Every subsequent vertex is server-authored.
            Vec3 next = i == path.size() - 1 ? hit : p.subtract(camera);
            if (i < path.size() - 1 && traveled < 2) next = next.add(offset.scale(1 - traveled / 2));
            gap = laser(out, previous, next, right, top, look, t, gap);
            // A turnaround can retrace exactly the same line. Mark the change in direction.
            if (i + 1 < path.size() && next.dot(look) > .18) {
                Vec3 in = p.subtract(path.get(i-1)).normalize();
                Vec3 away = path.get(i+1).subtract(p).normalize();
                if (in.dot(away) < .5) {
                    double size = Math.min(.11, next.length() * .015) * (1 - t * .45);
                    pixel(out, next, right, top, size, 0xFFB637, 1 - t);
                    pixel(out, next, right, top, size * .62, 0xFFFFEB, 1 - t);
                }
            }
            previous = next;
        }
    }

    // Space the squares in the camera plane. Fixed world steps pile up near
    // the crosshair when the player is looking along the beam.
    private double laser(VertexConsumer out, Vec3 tip, Vec3 hit, Vec3 right, Vec3 top, Vec3 look, float t, double gap) {
        double near = .18;
        double startZ = tip.dot(look), endZ = hit.dot(look);
        if (startZ < near && endZ < near) return 0;
        if (startZ < near) {
            tip = tip.lerp(hit, (near - startZ) / (endZ - startZ));
            startZ = near;
        } else if (endZ < near) {
            hit = hit.lerp(tip, (near - endZ) / (startZ - endZ));
            endZ = near;
        }

        // The larger screen component determines where two square edges meet,
        // including on diagonal shots. Keep a gap even between the amber rims.
        Vec3 span = hit.scale(1 / endZ).subtract(tip.scale(1 / startZ));
        double length = Math.max(Math.abs(span.dot(right)), Math.abs(span.dot(top)));
        double pitch = reduced ? 3.95 : 3.35;
        float fade = 1 - t * t;
        // Carry the unused screen-space gap across joints, never restart the dot pattern.
        if (length < 1e-9) return gap;
        while (gap < length && samples < MAX_LASER_STEPS) {
            int i = samples++;
            double u = gap / length;
            // Perspective-correct interpolation keeps each sample on the world ray.
            double depth = 1 / ((1 - u) / startZ + u / endZ);
            Vec3 p = tip.lerp(hit, u * depth / endZ);
            double radius = Math.min(.052, depth * .0075);
            double r = radius * (1 - .25 * t);
            pixel(out, p, right, top, r * 1.26, 0xFF9617, .48F * fade);
            pixel(out, p, right, top, r, 0xFFFCD8, fade);
            if (!reduced && i % 4 == 1) {
                double angle = i * 2.4;
                double spread = radius * (2.1 + (i % 7) * .32 + t * 4);
                Vec3 mote = p.add(side.scale(Math.cos(angle) * spread)).add(up.scale(Math.sin(angle) * spread));
                pixel(out, mote, right, top, radius * .53, 0xFFE477, fade);
            }
            gap += pitch * radius / depth;
        }
        return gap - length;
    }

    private void quad(VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float opacity) {
        // The particle sheet culls backfaces. Keep both sides visible to other players.
        boolean flip = c.subtract(a).cross(d.subtract(b)).dot(a) > 0;
        int argb = (Math.round(opacity * 255) << 24) | rgb;
        corner(out, a, argb);
        corner(out, flip ? d : b, argb);
        corner(out, c, argb);
        corner(out, flip ? b : d, argb);
    }

    private void corner(VertexConsumer out, Vec3 point, int argb) {
        out.addVertex((float)point.x, (float)point.y, (float)point.z)
                .setUv(sprite.getU(.5625F), sprite.getV(.5625F))
                .setColor(argb).setLight(LightTexture.FULL_BRIGHT);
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
