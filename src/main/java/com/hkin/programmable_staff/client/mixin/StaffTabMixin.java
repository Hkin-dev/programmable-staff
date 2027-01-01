package com.hkin.programmable_staff.client.mixin;

import com.hkin.programmable_staff.event.StaffPage;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementTab.class)
abstract class StaffTabMixin {
    @Shadow @Final private AdvancementNode rootNode;
    @Shadow @Final private AdvancementWidget root;
    @Shadow private boolean centered;
    @Shadow private int minX;
    @Shadow private int minY;
    @Shadow private int maxX;
    @Shadow private int maxY;
    @Shadow private double scrollX;
    @Shadow private double scrollY;

    // Start on the fork, even if only one side of the tree is discovered.
    @Inject(method = "drawContents", at = @At("HEAD"))
    private void programmable_staff$openAtRoot(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        if (centered || !rootNode.holder().id().equals(StaffPage.ROOT)) return;
        scrollX = maxX - minX > 234 ? Math.clamp(104 - root.getX(), 234 - maxX, -minX) : 117 - (maxX + minX) / 2;
        scrollY = maxY - minY > 113 ? Math.clamp(43 - root.getY(), 113 - maxY, -minY) : 56 - (maxY + minY) / 2;
        centered = true;
    }

    // Vanilla assumes minX == 0. Undiscovered left branches leave a gap.
    @Inject(method = "scroll", at = @At("RETURN"))
    private void programmable_staff$limitToDiscoveries(double dx, double dy, CallbackInfo ci) {
        if (maxX - minX > 234 && rootNode.holder().id().equals(StaffPage.ROOT))
            scrollX = Math.min(scrollX, -minX);
    }
}
