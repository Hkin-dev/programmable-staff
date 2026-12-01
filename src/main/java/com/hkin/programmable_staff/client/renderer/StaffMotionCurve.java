package com.hkin.programmable_staff.client.renderer;

/** Tick-based, bounded single-handed casting motion. No game state is changed here. */
public final class StaffMotionCurve {
    public record Pose(float lift, float thrust, float charge) { }
    public static final Pose IDLE = new Pose(0, 0, 0);
    public static final float RELEASE_TICKS = 10;
    private StaffMotionCurve() { }
    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
    public static Pose charge(float ticks, int required, float initialLift) {
        float lift = initialLift + (1 - initialLift) * smooth(ticks / Math.min(8, Math.max(1, required)));
        return new Pose(lift, 0, Math.max(0, Math.min(1, ticks / Math.max(1, required))));
    }
    public static Pose release(float age, float initialLift, boolean fired) {
        if (age >= RELEASE_TICKS) return IDLE;
        float returnProgress = smooth((age - 2) / 8);
        float thrust = fired ? smooth(age / 2) * (1 - returnProgress) : 0;
        return new Pose(initialLift * (1 - returnProgress), thrust, initialLift * (1 - returnProgress));
    }
}
