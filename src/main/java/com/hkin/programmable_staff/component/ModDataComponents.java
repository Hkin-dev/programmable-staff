package com.hkin.programmable_staff.component;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ProgrammableStaff.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Exploration>> EXPLORATION =
            DATA_COMPONENTS.registerComponentType("exploration", builder -> builder.persistent(Exploration.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.fromCodec(Exploration.CODEC)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StaffData>> STAFF_DATA =
            DATA_COMPONENTS.registerComponentType("staff_data",
                    builder -> builder
                            .persistent(StaffData.CODEC)
                            .networkSynchronized(StaffData.STREAM_CODEC));
}
