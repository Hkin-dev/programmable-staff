package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StellarSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ProgrammableStaff.MODID);
    public static final DeferredHolder<SoundEvent, SoundEvent> BIRTH = register("nova_birth");
    public static final DeferredHolder<SoundEvent, SoundEvent> VORTEX = register("nova_vortex");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIRAL = register("nova_spiral");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLLAPSE = register("nova_collapse");
    public static final DeferredHolder<SoundEvent, SoundEvent> BURST = register("nova_burst");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String id) {
        return SOUNDS.register(id, key -> SoundEvent.createFixedRangeEvent(key, 216f));
    }

    private StellarSounds() {}
}
