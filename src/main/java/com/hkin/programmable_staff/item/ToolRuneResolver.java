package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.spell.TrueNames;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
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
        var settings = TrueNames.edits(staffStack);
        int slot = 0;
        for (ResourceLocation runeId : data.runes()) {
            var name = TrueNames.at(settings,slot++);
            if (!TrueNames.enabled(name)) continue;
            ToolRuneItem rune = resolve(runeId);
            if (rune == null) {
                continue;
            }
            float speed = rune.destroySpeed(state);
            boolean correctForDrops = rune.isCorrectForDrops(state);
            if (speed <= 1.0F && !correctForDrops) {
                continue;
            }
            speed *= TrueNames.get(name,"mining",10)/10f;
            MiningSelection candidate = new MiningSelection(rune, speed, correctForDrops, TrueNames.get(name,"wear",1));
            if (isBetterMiningChoice(candidate, best)) {
                best = candidate;
            }
        }
        return best;
    }

    static boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        if (StaffItem.isExhausted(stack)) return false;
        for (var id : stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY).runes()) {
            var rune = resolve(id);
            if (rune != null && rune.supportsEnchantment(enchantment)) return true;
        }
        return false;
    }

    public static ToolRuneItem strongestSword(ItemStack staffStack) {
        return strongest(staffStack, ToolRuneItem.ToolKind.SWORD);
    }

    static ToolRuneItem meleeTool(ItemStack staffStack) {
        ToolRuneItem sword = strongestSword(staffStack);
        return sword != null ? sword : strongest(staffStack, ToolRuneItem.ToolKind.AXE);
    }

    private static ToolRuneItem strongest(ItemStack staffStack, ToolRuneItem.ToolKind kind) {
        var selected = choose(staffStack,kind);
        return selected == null ? null : selected.rune();
    }

    record Melee(ToolRuneItem rune, CompoundTag options, float power) {
        ItemAttributeModifiers attributes() {
            var result = rune.referenceAttributeModifiers();
            int attack = TrueNames.get(options,"attack",0);
            int swing = TrueNames.get(options,"swing",0);
            if (attack != 0) result = result.withModifierAdded(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath("programmable_staff","inscribed_power"),
                            attack,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
            if (swing != 0) result = result.withModifierAdded(Attributes.ATTACK_SPEED,
                    new AttributeModifier(ResourceLocation.fromNamespaceAndPath("programmable_staff","inscribed_swing"),
                            swing/10.,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND);
            return result;
        }
        int wear() { return TrueNames.get(options,"wear",1); }
    }

    static Melee melee(ItemStack stack) {
        var sword = choose(stack,ToolRuneItem.ToolKind.SWORD);
        return sword != null ? sword : choose(stack,ToolRuneItem.ToolKind.AXE);
    }

    private static Melee choose(ItemStack staffStack, ToolRuneItem.ToolKind kind) {
        if (StaffItem.isExhausted(staffStack)) return null;
        StaffData data = staffStack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        Melee best = null;
        var settings = TrueNames.edits(staffStack);
        int slot = 0;
        for (ResourceLocation runeId : data.runes()) {
            var name = TrueNames.at(settings,slot++);
            if (!TrueNames.enabled(name)) continue;
            ToolRuneItem rune = resolve(runeId);
            if (rune == null || rune.toolKind() != kind) {
                continue;
            }
            float power = rune.toolTier().swordDamage()+TrueNames.get(name,"attack",0);
            if (best == null || power > best.power() || power == best.power()
                    && rune.toolTier().progressionRank() > best.rune().toolTier().progressionRank())
                best = new Melee(rune,name,power);
        }
        return best;
    }

    public static List<ToolRuneItem> utilityToolsInSlotOrder(ItemStack staffStack) {
        if (StaffItem.isExhausted(staffStack)) return List.of();
        StaffData data = staffStack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        List<ToolRuneItem> tools = new ArrayList<>();
        var settings = TrueNames.edits(staffStack);
        int slot = 0;
        for (ResourceLocation runeId : data.runes()) {
            var name = TrueNames.at(settings,slot++);
            if (!TrueNames.enabled(name)) continue;
            ToolRuneItem rune = resolve(runeId);
            if (rune == null) {
                continue;
            }
            if (TrueNames.get(name,"utility",1)==0) continue;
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

    public record MiningSelection(ToolRuneItem rune, float speed, boolean correctForDrops, int wear) {
    }
}
