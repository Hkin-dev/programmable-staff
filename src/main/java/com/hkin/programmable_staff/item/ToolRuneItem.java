package com.hkin.programmable_staff.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class ToolRuneItem extends RuneItem {
    private final ToolKind toolKind;
    private final ToolTier toolTier;
    private final ItemStack referenceStack;

    public record Grid(Item corners, Item sides, ItemLike center) {
        RuneRecipe forTool(Item vanilla) {
            return new RuneRecipe(RuneRecipe.Shape.RING, 1, List.of(corners, sides, center, vanilla));
        }
    }

    public ToolRuneItem(Properties properties, ToolKind toolKind, ToolTier toolTier, Grid grid) {
        this(properties, toolKind, toolTier, grid, referenceItem(toolKind, toolTier));
    }

    private ToolRuneItem(Properties properties, ToolKind toolKind, ToolTier toolTier, Grid grid, Item vanilla) {
        super(properties, Category.TOOL, com.hkin.programmable_staff.spell.RuneCost.FREE, grid.forTool(vanilla));
        this.toolKind = toolKind;
        this.toolTier = toolTier;
        this.referenceStack = vanilla.getDefaultInstance();
    }

    public ToolKind toolKind() {
        return toolKind;
    }

    public ToolTier toolTier() {
        return toolTier;
    }

    boolean supportsEnchantment(Holder<Enchantment> enchantment) {
        return referenceStack.supportsEnchantment(enchantment);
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
    protected void appendEffect(List<Component> tooltip, boolean expanded) {
        var tool = referenceStack.getHoverName().copy().withColor(ItemTooltip.ACCENT);
        String ability = switch (toolKind) {
            case SWORD -> "melee";
            case AXE -> "axe";
            case PICKAXE, SHOVEL, HOE -> "mining";
        };
        tooltip.add(ItemTooltip.line("tool_rune." + ability, tool).withColor(ItemTooltip.TEXT));
        if (!expanded) return;
        if (toolKind == ToolKind.SWORD) {
            tooltip.add(ItemTooltip.line("tool_rune.attack_damage", ItemTooltip.number(toolTier.swordDamage())));
            tooltip.add(ItemTooltip.line("tool_rune.attack_speed", ItemTooltip.number(1.6F)));
        } else {
            tooltip.add(ItemTooltip.line("tool_rune.harvest_tier",
                    Component.translatable(toolTier.harvestTranslationKey()).withColor(ItemTooltip.ACCENT)));
            tooltip.add(ItemTooltip.line("tool_rune.mining_speed", ItemTooltip.number(toolTier.miningSpeed())));
            if (toolKind != ToolKind.PICKAXE) {
                tooltip.add(ItemTooltip.line("tool_rune.use." + toolKind.id()));
            }
        }
    }

    private static Item referenceItem(ToolKind kind, ToolTier tier) {
        String prefix = tier.prefix();
        var id = net.minecraft.resources.ResourceLocation.withDefaultNamespace(prefix + "_" + kind.id());
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("Missing vanilla tool " + id));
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

    public record ToolTier(String id, String prefix, float miningSpeed, float swordDamage,
                           String harvestTier, int progressionRank, Rarity rarity) {
        public String translationKey() {
            return "tooltip.programmable_staff.tool_tier." + id;
        }

        public String harvestTranslationKey() {
            return "tooltip.programmable_staff.tool_tier." + harvestTier;
        }
    }
}
