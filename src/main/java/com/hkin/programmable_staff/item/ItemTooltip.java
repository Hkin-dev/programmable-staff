package com.hkin.programmable_staff.item;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.fml.loading.FMLEnvironment;

final class ItemTooltip {
    private static final String PREFIX = "tooltip.programmable_staff.";
    static final int MUTED = 0xA4ACBE;
    static final int TEXT = 0xDFE4EE;
    static final int ACCENT = 0x84DFD4;

    private ItemTooltip() {}

    static boolean expanded() {
        return FMLEnvironment.dist.isClient() && Screen.hasShiftDown();
    }

    static MutableComponent line(String key, Object... args) {
        return Component.translatable(PREFIX + key, args).withColor(MUTED);
    }

    static MutableComponent number(Object value) {
        return Component.literal(value.toString()).withColor(ACCENT);
    }

    static String seconds(int ticks) {
        return java.math.BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
    }

    // One block equals one metre. Keep velocities in blocks/tick until presentation.
    static MutableComponent initialSpeed(String blocksPerTick) {
        var metresPerSecond = new java.math.BigDecimal(blocksPerTick)
                .multiply(java.math.BigDecimal.valueOf(net.minecraft.SharedConstants.TICKS_PER_SECOND));
        return number(metresPerSecond.stripTrailingZeros().toPlainString());
    }

    static Component hint() {
        return line("details", Component.literal("[Shift]").withColor(MUTED)).withColor(0x8993AA);
    }
}
