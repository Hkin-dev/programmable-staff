package com.hkin.programmable_staff.spell;

/** Cosmetic-only counters: rejecting visuals must never skip spell execution. */
public final class VisualBudget {
    public static final int BEAMS_PER_CAST = 12;
    public static final int BURSTS_PER_CAST = 4;
    public static final int EVENTS_PER_WORLD_TICK = 256;
    private int beams, bursts, events;
    private long tick = Long.MIN_VALUE;

    public boolean beam() { return beams++ < BEAMS_PER_CAST; }
    public boolean burst() { return bursts++ < BURSTS_PER_CAST; }
    public boolean event(long now) {
        if (now != tick) { tick = now; events = 0; }
        if (events >= EVENTS_PER_WORLD_TICK) return false;
        events++;
        return true;
    }
}
