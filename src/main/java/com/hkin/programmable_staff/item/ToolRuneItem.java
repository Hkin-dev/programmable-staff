package com.hkin.programmable_staff.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class ToolRuneItem extends Item {
    private final ToolKind toolKind;
    private final ToolTier toolTier;
    private final ItemStack referenceStack;

    public ToolRuneItem(Properties properties, ToolKind toolKind, ToolTier toolTier) {
        super(properties);
        this.toolKind = toolKind;
        this.toolTier = toolTier;
        this.referenceStack = referenceItem(toolKind, toolTier).getDefaultInstance();
    }

    public ToolKind toolKind() {
        return toolKind;
    }

    public ToolTier toolTier() {
        return toolTier;
    }

    public float destroySpeed(BlockState state) {
        return referenceStack.getDestroySpeed(state);
    }

    public boolean isCorrectForDrops(BlockState state) {
        return referenceStack.isCorrectToolForDrops(state);
    }

    public ItemAttributeModifiers referenceAttributeModifiers() {
        return referenceStack.getAttributeModifiers();
    }

    public ItemStack referenceStack() {
        return referenceStack.copy();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.programmable_staff.rune_type.tool").withStyle(ChatFormatting.GOLD));
        if (toolKind == ToolKind.SWORD) {
            tooltip.add(Component.translatable("tooltip.programmable_staff.tool_rune.attack_damage", toolTier.swordDamage())
                    .withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("tooltip.programmable_staff.tool_rune.attack_speed", 1.6F)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.programmable_staff.tool_rune.harvest_tier",
                    Component.translatable(toolTier.harvestTranslationKey())).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.programmable_staff.tool_rune.mining_speed", toolTier.miningSpeed())
                    .withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable("tooltip.programmable_staff.tool_rune.left_click_only")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Item referenceItem(ToolKind kind, ToolTier tier) {
        return switch (kind) {
            case PICKAXE -> switch (tier) {
                case WOOD -> Items.WOODEN_PICKAXE;
                case STONE -> Items.STONE_PICKAXE;
                case IRON -> Items.IRON_PICKAXE;
                case GOLD -> Items.GOLDEN_PICKAXE;
                case DIAMOND -> Items.DIAMOND_PICKAXE;
                case NETHERITE -> Items.NETHERITE_PICKAXE;
            };
            case AXE -> switch (tier) {
                case WOOD -> Items.WOODEN_AXE;
                case STONE -> Items.STONE_AXE;
                case IRON -> Items.IRON_AXE;
                case GOLD -> Items.GOLDEN_AXE;
                case DIAMOND -> Items.DIAMOND_AXE;
                case NETHERITE -> Items.NETHERITE_AXE;
            };
            case SHOVEL -> switch (tier) {
                case WOOD -> Items.WOODEN_SHOVEL;
                case STONE -> Items.STONE_SHOVEL;
                case IRON -> Items.IRON_SHOVEL;
                case GOLD -> Items.GOLDEN_SHOVEL;
                case DIAMOND -> Items.DIAMOND_SHOVEL;
                case NETHERITE -> Items.NETHERITE_SHOVEL;
            };
            case HOE -> switch (tier) {
                case WOOD -> Items.WOODEN_HOE;
                case STONE -> Items.STONE_HOE;
                case IRON -> Items.IRON_HOE;
                case GOLD -> Items.GOLDEN_HOE;
                case DIAMOND -> Items.DIAMOND_HOE;
                case NETHERITE -> Items.NETHERITE_HOE;
            };
            case SWORD -> switch (tier) {
                case WOOD -> Items.WOODEN_SWORD;
                case STONE -> Items.STONE_SWORD;
                case IRON -> Items.IRON_SWORD;
                case GOLD -> Items.GOLDEN_SWORD;
                case DIAMOND -> Items.DIAMOND_SWORD;
                case NETHERITE -> Items.NETHERITE_SWORD;
            };
        };
    }

    public enum ToolKind {
        PICKAXE("pickaxe"),
        AXE("axe"),
        SHOVEL("shovel"),
        HOE("hoe"),
        SWORD("sword");

        private final String id;

        ToolKind(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public String translationKey() {
            return "tooltip.programmable_staff.tool_kind." + id;
        }
    }

    public enum ToolTier {
        WOOD("wood", 2.0F, 4.0F, "wood", 0, Rarity.COMMON),
        STONE("stone", 4.0F, 5.0F, "stone", 1, Rarity.COMMON),
        IRON("iron", 6.0F, 6.0F, "iron", 2, Rarity.UNCOMMON),
        GOLD("gold", 12.0F, 4.0F, "wood", 0, Rarity.UNCOMMON),
        DIAMOND("diamond", 8.0F, 7.0F, "diamond", 3, Rarity.RARE),
        NETHERITE("netherite", 9.0F, 8.0F, "netherite", 4, Rarity.EPIC);

        private final String id;
        private final float miningSpeed;
        private final float swordDamage;
        private final String harvestTier;
        private final int progressionRank;
        private final Rarity rarity;

        ToolTier(String id, float miningSpeed, float swordDamage, String harvestTier,
                 int progressionRank, Rarity rarity) {
            this.id = id;
            this.miningSpeed = miningSpeed;
            this.swordDamage = swordDamage;
            this.harvestTier = harvestTier;
            this.progressionRank = progressionRank;
            this.rarity = rarity;
        }

        public String id() {
            return id;
        }

        public float miningSpeed() {
            return miningSpeed;
        }

        public float swordDamage() {
            return swordDamage;
        }

        public int progressionRank() {
            return progressionRank;
        }

        public Rarity rarity() {
            return rarity;
        }

        public String translationKey() {
            return "tooltip.programmable_staff.tool_tier." + id;
        }

        public String harvestTranslationKey() {
            return "tooltip.programmable_staff.tool_tier." + harvestTier;
        }
    }
}
