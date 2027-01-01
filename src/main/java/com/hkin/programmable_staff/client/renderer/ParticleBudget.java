package com.hkin.programmable_staff.client.renderer;

import net.minecraft.client.ParticleStatus;

/** Separate ceilings for draw calls, vertex work and the area of overlapping quads. */
final class ParticleBudget {
    static final int MAX_PARTICLES = 500_000;
    private static final int MAX_SAMPLES = 5_000_000;
    private static final int MAX_DRAWS = 320;
    private long previous;
    private double slowSeconds, fastSeconds;
    private float quality = 1;
    private int particles, pixels, calls;
    private long requested, area;
    private int sources, total, slots, cursor;
    private double share, carry;

    void begin(ParticleStatus option, long now, boolean paused) {
        double dt = (now - previous) * 1e-9;
        if (paused || previous == 0 || dt > .5 || dt <= 0) {
            slowSeconds = fastSeconds = 0;
        } else if (dt > .019) {
            fastSeconds = 0;
            slowSeconds += dt;
            if (slowSeconds >= .35) {
                quality = Math.max(.125F, quality * .75F);
                slowSeconds = 0;
            }
        } else {
            slowSeconds = Math.max(0, slowSeconds - dt);
            fastSeconds = dt < .015 ? fastSeconds + dt : 0;
            if (fastSeconds >= 1.5) {
                quality = Math.min(1, quality + .0625F);
                fastSeconds = 0;
            }
        }
        previous = paused ? 0 : now;
        requested = area = sources = 0;
        float fraction = switch (option) {
            case MINIMAL -> 0;
            case DECREASED -> .25F;
            default -> 1;
        };
        particles = (int)(MAX_PARTICLES * quality * fraction);
        pixels = (int)(MAX_SAMPLES * quality * fraction);
        calls = (int)(MAX_DRAWS * Math.sqrt(quality * fraction));
    }

    void request(int count, int diameter) {
        sources++;
        requested += count;
        area += (long)count * diameter * diameter;
    }

    // Allocate an entire priority tier together, including a proportional share of
    // the fill budget. Spread draw slots across the list when there are too many sources.
    void plan() {
        share = Math.min(1, Math.min((double)particles / Math.max(1, requested),
                (double)pixels / Math.max(1, area)));
        total = sources;
        slots = Math.min(calls, sources);
        sources = 0;
        cursor = 0;
        carry = 0;
        requested = area = 0;
    }

    int claim(int count, int diameter) {
        cursor += slots;
        boolean draw = cursor >= total;
        if (draw) cursor -= total;
        if (!draw || calls <= 0) return 0;
        double amount = count * share + carry;
        int grant = Math.min((int)amount, Math.min(particles, pixels / (diameter * diameter)));
        carry = amount - (int)amount;
        if (grant > 0) {
            calls--;
            particles -= grant;
            pixels -= grant * diameter * diameter;
        }
        return grant;
    }

    float quality() { return quality; }
}
