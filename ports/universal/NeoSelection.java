package com.hkin.staffport;
import net.neoforged.fml.loading.LoadingModList;

final class NeoSelection {
    static String prefix() {
        for(net.neoforged.neoforgespi.language.IModInfo info:LoadingModList.get().getMods()){
            if(info.getModId().equals("minecraft")){
                String game=info.getVersion().toString();
                return switch(game) {
                    /* TARGETS */
                    default -> throw new IllegalStateException("Unsupported programmable_staff version "+game);
                };
            }
        }
        throw new IllegalStateException("No Minecraft entry in NeoForge loading list");
    }
}
