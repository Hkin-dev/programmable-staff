package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** The resource ID is also the persistence key. Do not depend on ordinal order. */
public enum SunStep {
    SEED, STONE, IGNITION, SACRIFICE, CHILD, FIRE, WATER, AIR, EARTH, CORRUPT,
    SUN("rune_solar_descent"), DARK, ZENITH, INFERNO, CROWN, DESCENT, ASCENT,
    COLLISION, NOVA("rune_supernova"), WALK, WARMTH, TEN, SURVIVE;

    public final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,
            "sun/" + name().toLowerCase(Locale.ROOT));
    final String reward;

    SunStep() { this(null); }
    SunStep(String reward) { this.reward = reward; }

    public boolean done(ServerPlayer player) {
        var entry = player.server.getAdvancements().get(id);
        return entry != null && player.getAdvancements().getOrStartProgress(entry).isDone();
    }

    static SunStep parse(String key) {
        for (var step : values()) if (step.name().equals(key)) return step;
        return null;
    }
}
