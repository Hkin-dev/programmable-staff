package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.event.StaffPage;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AdvancementWidget.class)
abstract class StaffLinkMixin {
    @Shadow @Final private AdvancementNode advancementNode;
    @Shadow @Final private int x;
    @Shadow private AdvancementWidget parent;

    // The second local in drawConnectivity is the elbow. Reflect the vanilla
    // 17 px offset about the parent's centre for both the line and its shadow.
    @ModifyVariable(method = "drawConnectivity", at = @At("STORE"), index = 6)
    private int programmable_staff$leftElbow(int elbow) {
        return parent != null && x < parent.getX() && advancementNode.root().holder().id().equals(StaffPage.ROOT)
                ? elbow - 34 : elbow;
    }
}
