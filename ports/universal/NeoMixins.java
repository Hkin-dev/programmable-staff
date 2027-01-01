package com.hkin.staffport;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import java.util.*;

public final class NeoMixins implements IMixinConfigPlugin {
    private boolean active;
    public void onLoad(String pkg) {
        active=pkg.startsWith(NeoSelection.prefix());
        if(active)System.out.println("STAFF_PORT mixins "+pkg);
    }
    public boolean shouldApplyMixin(String target,String mixin){return active;}
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> own, Set<String> other){}
    public List<String> getMixins(){return null;}
    public void preApply(String name,ClassNode target,String mixin,IMixinInfo info){}
    public void postApply(String name,ClassNode target,String mixin,IMixinInfo info){}
}
