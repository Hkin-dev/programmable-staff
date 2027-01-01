package com.hkin.programmable_staff.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.WeakHashMap;

/** Identical, simultaneous sounds at nearly the same position share one voice. */
public final class SpellSounds {
    private static final WeakHashMap<ServerLevel, SpellSounds> LEVELS = new WeakHashMap<>();
    private record Voice(SoundEvent sound, long cell) {}
    private final HashSet<Voice> voices = new HashSet<>();
    private long tick;

    private SpellSounds() {}

    public static void burst(ServerLevel level, Vec3 point, SoundEvent sound, float volume, float pitch) {
        var state = LEVELS.computeIfAbsent(level, ignored -> new SpellSounds());
        if (state.tick != level.getGameTime()) {
            state.tick = level.getGameTime();
            state.voices.clear();
        }
        long cell = BlockPos.asLong(Mth.floor(point.x) >> 1, Mth.floor(point.y) >> 1, Mth.floor(point.z) >> 1);
        if (state.voices.add(new Voice(sound, cell))) {
            level.playSound(null, point.x, point.y, point.z, sound, SoundSource.PLAYERS, volume, pitch);
        }
    }
}
