package com.hkin.staffport;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** Only the selected version is linked. Other versions may refer to absent game types. */
@Mod("programmable_staff")
public final class NeoEntry {
    public NeoEntry(IEventBus bus, ModContainer mod) throws ReflectiveOperationException {
        String target=NeoSelection.prefix()+"ProgrammableStaff";
        Class.forName(target,true,getClass().getClassLoader())
             .getConstructor(IEventBus.class,ModContainer.class).newInstance(bus,mod);
    }
}
