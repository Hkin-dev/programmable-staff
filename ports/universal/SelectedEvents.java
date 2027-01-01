package com.hkin.programmable_staff;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Mirrors the two NeoForge event buses without auto-registering the other builds. */
final class SelectedEvents {
    static void attach(IEventBus bus){
        for(String name:ListHolder.common)register(bus,name);
        if(/* CLIENT */)for(String name:ListHolder.client)register(bus,name);
    }
    private static final class ListHolder {
        static final String[] common={/* COMMON_CLASSES */};
        static final String[] client={/* CLIENT_CLASSES */};
    }
    private static void register(IEventBus bus,String name){
        try {
            var type=Class.forName(name,true,SelectedEvents.class.getClassLoader());
            for(var method:type.getDeclaredMethods()){
                if(!method.isAnnotationPresent(SubscribeEvent.class))continue;
                var eventType=method.getParameterTypes()[0];
                (IModBusEvent.class.isAssignableFrom(eventType)?bus:NeoForge.EVENT_BUS).register(method);
            }
        } catch (ClassNotFoundException e) { throw new IllegalStateException(name,e); }
    }
}
