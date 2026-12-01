package com.hkin.programmable_staff.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class SpellRuneItem extends Item {
    private final String runeType;

    public SpellRuneItem(Properties properties, String runeType) {
        super(properties);
        this.runeType = runeType;
    }

    public String getRuneType() {
        return runeType;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.programmable_staff.rune_type.spell"));
        tooltip.add(Component.translatable("tooltip.programmable_staff.rune." + runeType));
        String base = runeType.replace("_collision", "").replace("_timer", "").replace("_expire", "");
        String stats = "tooltip.programmable_staff.spell_stat." + switch (base) {
            case "magic_arrow", "magic_bolt", "saw_blade", "lightsaber", "fireball", "arrow", "tnt" -> base;
            default -> "spark";
        };
        tooltip.add(Component.translatable(stats + ".primary"));
        tooltip.add(Component.translatable(stats + ".secondary"));
    }
}
