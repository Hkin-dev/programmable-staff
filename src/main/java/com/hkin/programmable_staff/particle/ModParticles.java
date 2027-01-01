package com.hkin.programmable_staff.particle;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side registration; no client classes may be referenced here. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, ProgrammableStaff.MODID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> IMPLOSION =
            PARTICLES.register("implosion", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CAST_CIRCLE =
            PARTICLES.register("cast_circle", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ARCANE_BEAM =
            PARTICLES.register("arcane_beam", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SABER_BEAM =
            PARTICLES.register("saber_beam", () -> new SimpleParticleType(false));

    private ModParticles() { }
}
