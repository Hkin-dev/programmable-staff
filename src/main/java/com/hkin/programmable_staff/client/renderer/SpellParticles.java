package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.spell.Supernova;
import com.hkin.programmable_staff.spell.TimeStop;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;

/** World-space secondary visuals only. Never generates hits or changes an entity. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class SpellParticles {
    public enum Shape {
        SCATTER(0), SPIRAL(1), INFALL(2), SHELL(3);
        final int id;
        Shape(int id) { this.id = id; }
    }

    /** Duration in ticks, size and radius in blocks. Gravity is the total downward drift. */
    public record Style(Shape shape, int rgb, int ticks, float radius, float size, float gravity,
                        float opacity, boolean impact) {
        public Style {
            if (shape == null || ticks < 1 || ticks > 1200 || !(radius > 0 && radius <= 128)
                    || !(size > 0 && size <= 1) || !(opacity > 0 && opacity <= 1)
                    || !(Math.abs(gravity) <= 128)) throw new IllegalArgumentException("Invalid particle style");
        }
    }

    public static final Style COLLAPSE = new Style(Shape.SPIRAL, 0xffab49, 9, 1.85F, .030F, 0, .85F, true);
    private static final Style DUST = new Style(Shape.INFALL, 0xffb246, 24, 1.48F, .022F, 0, .82F, false);
    private static final Style FRONT = new Style(Shape.SHELL, 0xff9034, Supernova.FRONT_END - Supernova.FLASH,
            (float)Supernova.BLAST_RADIUS, .075F, 0, .64F, false);

    private static final class Burst {
        final Vec3 center, drift;
        final Style style;
        final int count;
        final float seed;
        int ticks;
        boolean held;
        float stagger;

        Burst(Vec3 center, Vec3 drift, Style style, int count, float seed) {
            this.center = center;
            this.drift = drift;
            this.style = style;
            this.count = count;
            this.seed = seed;
        }
    }

    private record Front(Vec3 center, float age, float radius, float seed) {}
    private static final ArrayDeque<Burst> HITS = new ArrayDeque<>(), DETAILS = new ArrayDeque<>();
    private static final LinkedHashSet<ElementalProjectile> WELLS = new LinkedHashSet<>();
    private static final ArrayDeque<Front> FRONTS = new ArrayDeque<>();
    private static final ParticleBatch BATCH = new ParticleBatch();
    private static ParticleBudget budget = new ParticleBudget();
    private static final Matrix4f clip = new Matrix4f();
    // Reuse a small descriptor per visible source, never allocate a Java object per speck.
    private static final class Pending {
        Style style;
        Vec3 point, drift;
        int count, diameter;
        float age, seed, radius, fade;
    }
    private static final Pending[] pending = new Pending[384];
    private static int queued;

    private static final Vec3[] centers = new Vec3[32];
    private static final float[] wellAges = new float[centers.length];
    private static final float[] wellSeeds = new float[centers.length];
    private static int fields, serial, submitted, batches;
    private static Vec3 eye = Vec3.ZERO;
    private static float scale;
    private static boolean decreased;

    private SpellParticles() {}

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) { BATCH.register(event); }

    /** Client thread. Drift is total displacement over the effect's life. Counts are upper bounds. */
    public static boolean burst(ClientLevel level, Vec3 center, Vec3 drift, Style style, int count) {
        Minecraft mc = Minecraft.getInstance();
        if (count <= 0 || !BATCH.ready() || level != mc.level || level == null
                || mc.options.particles().get() == ParticleStatus.MINIMAL
                || !Double.isFinite(center.lengthSqr()) || !(drift.lengthSqr() <= 128 * 128)
                || TimeStop.delay(level, center.x, center.y, center.z) > 0) return false;
        var queue = style.impact ? HITS : DETAILS;
        if (queue.size() >= (style.impact ? 128 : 384)) queue.removeFirst();
        queue.addLast(new Burst(center, drift, style, Math.min(ParticleBudget.MAX_PARTICLES, count),
                (++serial & 65535) * .618034F));
        return true;
    }

    static void track(ElementalProjectile hole) {
        if (WELLS.size() < centers.length && !hole.isRemoved()) WELLS.add(hole);
    }

    // The existing lens owns the clock and submits its front once per rendered frame.
    static void front(Vec3 core, double age, long start) {
        if (age > Supernova.FLASH && age < Supernova.FRONT_END && FRONTS.size() < 3) {
            FRONTS.addLast(new Front(core, (float)(age - Supernova.FLASH), (float)Supernova.shock(age), start & 65535));
        }
    }

    private static void advance(ArrayDeque<Burst> list, ClientLevel level) {
        list.removeIf(b -> {
            Vec3 p = b.center;
            b.held = TimeStop.delay(level, p.x, p.y, p.z) > 0;
            return !b.held && ++b.ticks >= b.style.ticks;
        });
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        WELLS.removeIf(e -> e.isRemoved() || e.level() != mc.level);
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) {
            HITS.clear();
            DETAILS.clear();
            WELLS.clear();
        } else {
            advance(HITS, mc.level);
            advance(DETAILS, mc.level);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        HITS.clear();
        DETAILS.clear();
        WELLS.clear();
        FRONTS.clear();
        BATCH.release();
        budget = new ParticleBudget();
        queued = fields = batches = submitted = 0;
    }

    /** Counts for optional client diagnostics, excluding vanilla particles. */
    public static int lastCount() { return submitted; }
    public static int lastBatches() { return batches; }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        submitted = batches = 0;
        try {
            if (mc.level == null || !BATCH.ready()
                    || (HITS.isEmpty() && WELLS.isEmpty() && DETAILS.isEmpty() && FRONTS.isEmpty())) return;
            var option = mc.options.particles().get();
            var target = mc.getMainRenderTarget();
            if (option == ParticleStatus.MINIMAL || target.width <= 0 || target.height <= 0
                    || target.getDepthTextureId() < 0 || GlStateManager.getBoundFramebuffer() != target.frameBufferId) return;
            decreased = option == ParticleStatus.DECREASED;
            budget.begin(option, System.nanoTime(), mc.isPaused());
            eye = event.getCamera().getPosition();
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            clip.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
            scale = .5F * target.height * Math.abs(event.getProjectionMatrix().m11());
            fields = 0;
            for (ElementalProjectile hole : WELLS) {
                if (hole.isRemoved() || hole.isInvisible() || hole.level() != mc.level) continue;
                float t = TimeStop.frozen(hole) ? 1 : partial;
                Vec3 p = hole.getPosition(t).add(ProjectileMotion.offset(hole, t));
                if (p.distanceToSqr(eye) > 68 * 68) continue;
                centers[fields] = p;
                wellAges[fields] = hole.tickCount + t;
                wellSeeds[fields++] = (hole.getId() & 255) * 2.4F;
            }
            bursts(event, HITS, partial);
            flush();
            for (int i = 0; i < fields; i++) {
                submit(event, DUST, centers[i], Vec3.ZERO, wellAges[i], wellSeeds[i], 128, DUST.radius);
            }
            flush();
            for (Front front : FRONTS) {
                submit(event, FRONT, front.center, Vec3.ZERO, front.age, front.seed, 100_000, front.radius);
            }
            flush();
            bursts(event, DETAILS, partial);
            flush();
        } finally {
            if (batches > 0) BATCH.end();
            FRONTS.clear();
            queued = 0;
        }
    }

    private static void bursts(RenderLevelStageEvent event, ArrayDeque<Burst> list, float partial) {
        for (Burst b : list) {
            float age = b.ticks + (b.held ? 0 : partial);
            // Dense secondary flecks only. Keep a third on the hit frame and use the
            // same seed throughout the burst. Earlier instances never jump or reroll.
            if (b.ticks == 0 && !b.held && list.size() >= 32 && b.style.impact && b.stagger == 0) {
                int key = Float.floatToIntBits(b.seed) * 0x9e3779b9;
                b.stagger = .5F + (key >>> 8) * (1.5F / 16777216F);
            }
            int count = b.count;
            if (age < b.stagger) {
                count = Math.max(1, Math.round(b.count * (1 + 2 * age / b.stagger) / 3));
            }
            submit(event, b.style, b.center, b.drift, age, b.seed, count, b.style.radius);
        }
    }

    private static void submit(RenderLevelStageEvent event, Style style, Vec3 point, Vec3 drift,
                               float age, float seed, int count, float radius) {
        boolean shell = style.shape == Shape.SHELL;
        double distance = point.distanceTo(eye);
        if (distance > (shell ? Supernova.VISIBLE : 64) || (!shell && distance < 1.1)) return;
        double extent = radius + drift.length() + Math.abs(style.gravity) + .1;
        if (!event.getFrustum().isVisible(new AABB(point, point).inflate(extent))) return;

        float detail = decreased ? .33F : 1;
        detail *= style.impact ? Math.max(.5F, budget.quality()) : budget.quality();
        if (!shell && distance > 16) detail *= (float)(16 / distance);
        float fade = shell ? 1 : (float)Math.clamp((distance - 1.1) / 1.4, 0, 1);
        if (!shell && distance > 48) fade *= (64 - distance) / 16;
        int diameter = Math.clamp(Math.round(style.size * scale / (float)Math.max(1, distance - radius)), 1, 6);
        if (queued == pending.length) return;
        Pending job = pending[queued];
        if (job == null) pending[queued] = job = new Pending();
        queued++;
        job.style = style;
        job.point = point;
        job.drift = drift;
        job.count = Math.max(1, Math.round(count * detail));
        job.diameter = diameter;
        job.age = age;
        job.seed = seed;
        job.radius = radius;
        job.fade = fade;
        budget.request(job.count, diameter);
    }

    private static void flush() {
        if (queued == 0) return;
        budget.plan();
        for (int i = 0; i < queued; i++) {
            Pending job = pending[i];
            int n = budget.claim(job.count, job.diameter);
            if (n > 0) draw(job, n);
        }
        queued = 0;
    }

    private static void draw(Pending job, int n) {
        Vec3 point = job.point;
        Vec3 drift = job.drift;
        Style style = job.style;

        Vec3 delta = Vec3.ZERO;
        float pull = 0;
        if (style.shape == Shape.SCATTER) {
            double nearest = 16;
            for (int i = 0; i < fields; i++) {
                double d = centers[i].distanceToSqr(point);
                if (d < nearest) {
                    nearest = d;
                    delta = centers[i].subtract(point);
                }
            }
            pull = (float)(1 - nearest / 16);
        }
        if (batches == 0) {
            var target = Minecraft.getInstance().getMainRenderTarget();
            BATCH.begin(clip, target.width, target.height);
        }
        batches++;
        submitted += n;
        BATCH.draw(n, style, (float)(point.x - eye.x), (float)(point.y - eye.y), (float)(point.z - eye.z),
                job.age, job.seed, (float)drift.x, (float)drift.y, (float)drift.z, job.radius,
                style.opacity * job.fade, job.diameter,
                (float)delta.x, (float)delta.y, (float)delta.z, pull);
    }
}
