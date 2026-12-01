package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public final class ToolRuneResolver {
    private ToolRuneResolver() {
    }

    public static MiningSelection selectMiningTool(ItemStack staffStack, BlockState state) {
        if (StaffItem.isExhausted(staffStack)) return null;
        StaffData data = staffStack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        MiningSelection best = null;
        for (ResourceLocation runeId : data.runes()) {
            ToolRuneItem rune = resolve(runeId);
            if (rune == null) {
                continue;
            }
            float speed = rune.destroySpeed(state);
            boolean correctForDrops = rune.isCorrectForDrops(state);
            if (speed <= 1.0F && !correctForDrops) {
                continue;
            }
            MiningSelection candidate = new MiningSelection(rune, speed, correctForDrops);
            if (isBetterMiningChoice(candidate, best)) {
                best = candidate;
            }
        }
        return best;
    }

    public static ToolRuneItem strongestSword(ItemStack staffStack) {
        if (StaffItem.isExhausted(staffStack)) return null;
        StaffData data = staffStack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        ToolRuneItem best = null;
        for (ResourceLocation runeId : data.runes()) {
            ToolRuneItem rune = resolve(runeId);
            if (rune == null || rune.toolKind() != ToolRuneItem.ToolKind.SWORD) {
                continue;
            }
            if (best == null
                    || rune.toolTier().swordDamage() > best.toolTier().swordDamage()
                    || rune.toolTier().swordDamage() == best.toolTier().swordDamage()
                    && rune.toolTier().progressionRank() > best.toolTier().progressionRank()) {
                best = rune;
            }
        }
        return best;
    }

    public static List<ToolRuneItem> utilityToolsInSlotOrder(ItemStack staffStack) {
        if (StaffItem.isExhausted(staffStack)) return List.of();
        StaffData data = staffStack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        List<ToolRuneItem> tools = new ArrayList<>();
        for (ResourceLocation runeId : data.runes()) {
            ToolRuneItem rune = resolve(runeId);
            if (rune == null) {
                continue;
            }
            if (rune.toolKind() == ToolRuneItem.ToolKind.AXE
                    || rune.toolKind() == ToolRuneItem.ToolKind.SHOVEL
                    || rune.toolKind() == ToolRuneItem.ToolKind.HOE) {
                tools.add(rune);
            }
        }
        return List.copyOf(tools);
    }

    public static boolean isToolRune(ResourceLocation runeId) {
        return resolve(runeId) != null;
    }

    private static ToolRuneItem resolve(ResourceLocation runeId) {
        Item item = BuiltInRegistries.ITEM.get(runeId);
        return item instanceof ToolRuneItem toolRune ? toolRune : null;
    }

    private static boolean isBetterMiningChoice(MiningSelection candidate, MiningSelection current) {
        if (current == null) {
            return true;
        }
        if (candidate.correctForDrops() != current.correctForDrops()) {
            return candidate.correctForDrops();
        }
        if (candidate.speed() != current.speed()) {
            return candidate.speed() > current.speed();
        }
        return candidate.rune().toolTier().progressionRank()
                > current.rune().toolTier().progressionRank();
    }

    public record MiningSelection(ToolRuneItem rune, float speed, boolean correctForDrops) {
    }
}
