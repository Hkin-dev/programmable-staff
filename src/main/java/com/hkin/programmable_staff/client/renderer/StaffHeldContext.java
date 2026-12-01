package com.hkin.programmable_staff.client.renderer;

import net.minecraft.world.entity.LivingEntity;

/** Item renderers do not receive the holder, so carry it only across the actual held-item call. */
public final class StaffHeldContext {
    private record Frame(LivingEntity holder, boolean vanillaArm) { }
    private static final ThreadLocal<Frame> HOLDER = new ThreadLocal<>();
    private StaffHeldContext() { }
    public static LivingEntity holder() { return HOLDER.get() == null ? null : HOLDER.get().holder(); }
    public static boolean vanillaArm() { return HOLDER.get() != null && HOLDER.get().vanillaArm(); }
    public static void render(LivingEntity entity, Runnable draw) {
        Frame previous = HOLDER.get();
        render(entity, previous != null && previous.holder() == entity && previous.vanillaArm(), draw);
    }
    public static void renderVanillaArm(LivingEntity entity, Runnable draw) {
        render(entity, true, draw);
    }
    private static void render(LivingEntity entity, boolean vanillaArm, Runnable draw) {
        Frame previous = HOLDER.get();
        HOLDER.set(new Frame(entity, vanillaArm));
        try { draw.run(); }
        finally { if (previous == null) HOLDER.remove(); else HOLDER.set(previous); }
    }
}
