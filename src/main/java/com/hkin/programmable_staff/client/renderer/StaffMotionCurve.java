package com.hkin.programmable_staff.client.renderer;

/** Tick-based animation shared by both hands and both cameras. */
public final class StaffMotionCurve {
    public record Pose(float lift, float thrust, float charge, float roll) { }
    public static final Pose IDLE = new Pose(0, 0, 0, 0);
    public static final float RELEASE_TICKS = 10;
    private StaffMotionCurve() { }

    private static float smooth(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static Pose charge(float ticks, int required, Pose start) {
        float rise = smooth(ticks / Math.min(8, Math.max(1, required)));
        float energy = smooth(ticks / Math.max(1, required));
        float lift = start.lift + (1 - start.lift) * rise;
        float wind = rise * (.55F + .45F * energy);
        return new Pose(lift, start.thrust * (1 - rise), start.charge * (1 - rise) + energy,
                start.roll * (1 - rise) + wind);
    }

    public static Pose release(float age, Pose start, boolean fired) {
        if (age >= RELEASE_TICKS) return IDLE;
        if (!fired) {
            float ease = 1 - smooth(age / 7);
            return new Pose(start.lift * ease, 0, start.charge * ease, start.roll * ease);
        }
        // Snap forward, turn the wrist through neutral, then settle at the grip.
        float strike = smooth(age / 1.6F);
        float recovery = 1 - smooth((age - 2) / 8);
        float thrust = strike * (1 - smooth((age - 1.6F) / 3.2F));
        return new Pose(recovery, thrust, 1 - smooth(age / 5), (1 - 1.45F * strike) * recovery);
    }
}
