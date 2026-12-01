package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class ModifierRuneItem extends Item {
    private final String modifierType;

    public ModifierRuneItem(Properties properties, String modifierType) {
        super(properties);
        this.modifierType = modifierType;
    }

    public String getModifierType() {
        return modifierType;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.programmable_staff.rune_type." + runeTypeKey(modifierType)));
        if (modifierType.startsWith("spawn_")) {
            tooltip.add(Component.translatable("tooltip.programmable_staff.summon_charge"));
            String creature = modifierType.substring("spawn_".length());
            if (creature.equals("wither") || creature.equals("ender_dragon")) {
                tooltip.add(Component.translatable("tooltip.programmable_staff.summon_milestone." + creature));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.programmable_staff.rune." + modifierType));
        }
        tooltip.add(chantStatLine());
    }

    private static String runeTypeKey(String modifierType) {
        if (modifierType.startsWith("digit_") || modifierType.equals("spell_copy") || modifierType.equals("alpha")) {
            return "special";
        }
        if (modifierType.startsWith("cast_")) {
            return "multicast";
        }
        if (modifierType.startsWith("farsight_") || modifierType.startsWith("wide_perception_")) {
            return "targeting";
        }
        return "modifier";
    }

    private Component chantStatLine() {
        String prefix = "tooltip.programmable_staff.modifier_stat.";
        int ticks = StaffCasting.getModifierChantTicks(modifierType);
        String chant = ticks > 0 ? "+" + ticks : Integer.toString(ticks);
        if (modifierType.startsWith("farsight_")) {
            int level = targetingLevel(modifierType, "farsight_");
            return Component.translatable(prefix + "farsight", chant, farsightRange(level));
        }
        if (modifierType.startsWith("wide_perception_")) {
            int level = targetingLevel(modifierType, "wide_perception_");
            return Component.translatable(prefix + "wide_perception", chant, wideTargetCount(level), wideAngle(level));
        }
        if (modifierType.startsWith("delegate_")) {
            return Component.translatable(prefix + "delegate_range", chant, modifierType.substring("delegate_".length()));
        }
        if (modifierType.startsWith("orbit_")) {
            return Component.translatable(prefix + "orbit_level", chant, modifierType.substring("orbit_".length()));
        }
        if (modifierType.startsWith("digit_")) {
            return Component.translatable(prefix + "digit", chant);
        }
        if (modifierType.startsWith("effect_") && !modifierType.equals("effect_amp")) {
            return Component.translatable(prefix + "effect", chant, effectName(modifierType.substring("effect_".length())));
        }
        return switch (modifierType) {
            case "damage_boost", "effect_amp", "homing", "speed_boost", "speed_reduce", "split_two", "split_three",
                    "split_ten", "mana_restore", "cooldown_reduce", "charge_reduce", "extra_mana", "phasing",
                    "no_gravity", "gravity", "short_homing", "accelerate_homing", "blink_homing", "piercing",
                    "harmless", "no_blast", "hover", "true_strike", "lifetime_extend", "lifetime_reduce", "eternal",
                    "potent", "persistent", "purify", "illuminate", "delegate", "refine", "teleport", "repel", "orbit",
                    "magic_eater", "world_heart", "lightning_ring", "cast_double", "cast_triple", "cast_quad",
                    "cast_octal", "cast_exhaust", "spell_copy", "alpha", "self_isolation", "self_protection" ->
                    Component.translatable(prefix + modifierType, chant);
            default -> Component.translatable(prefix + "base", chant);
        };
    }

    private static int targetingLevel(String modifierType, String prefix) {
        try {
            return Math.max(1, Math.min(5, Integer.parseInt(modifierType.substring(prefix.length()))));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private static int farsightRange(int level) {
        return switch (level) {
            case 2 -> 40;
            case 3 -> 48;
            case 4 -> 60;
            case 5 -> 72;
            default -> 32;
        };
    }

    private static int wideAngle(int level) {
        return switch (level) {
            case 2 -> 16;
            case 3 -> 20;
            case 4 -> 25;
            case 5 -> 30;
            default -> 12;
        };
    }

    private static int wideTargetCount(int level) {
        return switch (level) {
            case 2 -> 3;
            case 3 -> 4;
            case 4 -> 6;
            case 5 -> 8;
            default -> 2;
        };
    }

    private static Component effectName(String effect) {
        String key = switch (effect) {
            case "jump" -> "effect.minecraft.jump_boost";
            case "heal" -> "effect.minecraft.instant_health";
            case "harm" -> "effect.minecraft.instant_damage";
            case "slowness", "water_breathing", "regeneration", "resistance", "levitation" ->
                    "tooltip.programmable_staff.effect_name." + effect;
            default -> "effect.minecraft." + effect;
        };
        return Component.translatableWithFallback(key, effect);
    }
}
