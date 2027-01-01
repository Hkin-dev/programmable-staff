package com.hkin.programmable_staff.spell;

import net.minecraft.world.phys.Vec3;

/** Immutable world-space geometry shared by the sky pass and the server simulation. */
public record SolarSphere(Vec3 center, float radius) {
    public static final double HEIGHT = 10_000;
    private static final double[][] INNER = {
            {0,0},{-.465,.046},{.49,-.045},{.236,.344},{-.248,.384},
            {-.235,-.31},{.22,-.346},{.756,.255},{-.78,.305},{-.751,-.225},
            {.749,-.307},{.004,.431},{.49,-.406},{-.50,-.36},{.521,.385},
            {-.53,.342},{.012,-.436},{.772,-.029},{-.806,.052}
    };

    public static SolarSphere spawn(int slot, Vec3 anchor, float tilt) {
        double h = HEIGHT - Math.clamp(anchor.y, 0, 320);
        double y = Math.sqrt(1 - tilt*tilt);
        if (slot < INNER.length) {
            double u = INNER[slot][0], v = INNER[slot][1];
            double scale = h / (y - tilt*v);
            Vec3 center = new Vec3(anchor.x + (tilt + y*v)*scale, HEIGHT, anchor.z + u*scale);
            double size = slot == 0 ? .235 : slot < 10 ? .10 + .012*Math.sin(slot*15.) : .065;
            return new SolarSphere(center, (float)(size * scale * Math.sqrt(1+u*u+v*v)));
        }
        // Extend the outer spiral without ever moving or resizing existing suns.
        int i = slot - INNER.length;
        double angle = i * 2.399963229728653;
        double distance = 1.36 + .11 * Math.sqrt(i);
        return new SolarSphere(new Vec3(anchor.x + h*(tilt/y + distance*Math.sin(angle)), HEIGHT,
                anchor.z + h*distance*Math.cos(angle)), (float)(h*.054));
    }

    /** First contact along a unit vector, including shots fired from inside the plasma. */
    public double entry(Vec3 origin, Vec3 unit) {
        Vec3 delta = center.subtract(origin);
        double outside = delta.lengthSqr() - (double)radius*radius;
        if (outside <= 0) return 0;
        double along = delta.dot(unit);
        double disc = along*along - outside;
        return along <= 0 || disc < 0 ? Double.POSITIVE_INFINITY : along - Math.sqrt(disc);
    }
}
