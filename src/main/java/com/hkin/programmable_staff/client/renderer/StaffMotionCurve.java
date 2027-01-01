package com.hkin.programmable_staff.client.renderer;

/** Tick-based animation shared by both hands and both cameras. */
public final class StaffMotionCurve {
    public record Pose(float lift, float thrust, float charge, float roll, float spin) {
        public Pose(float lift, float thrust, float charge, float roll) {
            this(lift, thrust, charge, roll, 0);
        }
    }
    public static final Pose IDLE = new Pose(0, 0, 0, 0);
    public static final float RELEASE_TICKS = 10;
    private static final float STRIKE_TICKS = 1.6F;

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
                start.roll * (1 - rise) + wind, (float) ((start.spin + ticks * 36.0) % 360));
    }

    public static Pose release(float age, Pose start, boolean fired) {
        if (age <= 0) return start;
        if (age >= RELEASE_TICKS || !fired && age >= 7) return IDLE;
        float ease = 1 - smooth(age / 7);
        float spin = (float) Math.IEEEremainder(start.spin, 360) * ease;
        if (!fired) {
            return new Pose(start.lift * ease, start.thrust * ease, start.charge * ease, start.roll * ease, spin);
        }
        // A server confirmation may arrive while the hand is already settling.
        float strike = smooth(age / STRIKE_TICKS);
        float recovery = 1 - smooth((age - 2) / 8);
        float thrust = (start.thrust + (1 - start.thrust) * strike) * (1 - smooth((age - STRIKE_TICKS) / 3.2F));
        float lift = start.lift + (1 - start.lift) * strike;
        float roll = start.roll + (-.45F - start.roll) * strike;
        return new Pose(lift * recovery, thrust, start.charge * (1 - smooth(age / 5)), roll * recovery, spin);
    }

    /** Vanilla third-person key poses. The unused weight belongs to the normal stance. */
    public record Sweep(float draw, float reach, float lift) {
        public static final Sweep REST = new Sweep(0, 0, 0);

        public float weight() { return draw + reach; }
        // Both the model and the held item use these angles (radians). During
        // the draw the base hand is low, the other hand higher up the shaft.
        public float armPitch() { return -.26F * (1 - weight()) - .68F * draw - .34F * lift - 1.40F * reach; }
        public float armYaw() { return -.55F * draw - .54F * reach; }
        public float armRoll() { return -.10F * (1 - weight()); }
        public float shaftPitch() {
            return (.26F - (float) Math.PI / 4) * (1 - weight()) - .52F * draw + .18F * lift - 1.445F * reach;
        }
        public float shaftTilt() { return -.10F * (1 - weight()) + .51F * draw - .18F * lift; }
        public float lean() { return -.10F * draw - .185F * lift + .29F * reach; }
        public float twist() { return .16F * draw + .45F * reach; }
    }

    /** One track per hand. Only ticks and confirmed casts change the timeline. */
    static final class Track {
        private Pose start = IDLE;
        private Sweep stance = Sweep.REST;
        private double since;
        private int duration, lastElapsed;
        private boolean charging, fired, using;

        Pose sample(double now) {
            float age = (float) Math.max(0, now - since);
            return charging ? charge(age, duration, start) : release(age, start, fired);
        }

        Sweep sweep(double now) {
            float age = (float) Math.max(0, now - since);
            if (charging) {
                float rise = smooth(age / Math.min(8, duration));
                // The wrists meet first, then the torso pulls back and lifts the staff.
                // Keep the held pose alive without letting it drift between frames.
                float span = Math.min(16, duration);
                float lift = smooth((age / span - .30F) / .70F);
                lift *= .92F + .08F * (float) Math.cos((age - span) * .31F);
                return new Sweep(stance.draw + (1 - stance.draw) * rise, stance.reach * (1 - rise),
                        stance.lift * (1 - rise) + lift * rise);
            }
            // Keep the shoulders set while waiting briefly for the server to confirm a cast.
            if (!fired) {
                float ease = 1 - smooth((age - 1.5F) / 5.5F);
                return new Sweep(stance.draw * ease, stance.reach * ease, stance.lift * ease);
            }
            float swing = smooth(age / 2.1F);
            float hold = 1 - smooth((age - 7) / 7);
            return new Sweep(stance.draw * (1 - swing), (stance.reach + (1 - stance.reach) * swing) * hold,
                    stance.lift * (1 - swing));
        }

        private void transition(double now) {
            stance = sweep(now);
            start = sample(now);
            since = now;
        }

        void fire(double now) {
            transition(now);
            charging = false;
            fired = true;
        }

        void update(int tick, boolean held, boolean automatic, int elapsed, int required) {
            boolean active = held && (!automatic || elapsed > 0);
            if (!active && charging) {
                transition(tick);
                charging = false;
                fired = false;
            } else if (active && (!using || !charging || elapsed < lastElapsed)) {
                // Leave room for the strike. Only the remaining part of a new automatic
                // cycle may be played from this point, even when the cooldown is zero.
                if (!fired || !using || automatic && tick - since >= STRIKE_TICKS) {
                    transition(tick);
                    duration = Math.max(2, required - elapsed);
                    charging = true;
                    fired = false;
                }
            }
            using = held;
            lastElapsed = elapsed;
        }
    }
}
