package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.spell.RuneCost;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public abstract class RuneItem extends Item {
    public enum Category {
        SPELL("spell"), MODIFIER("modifier"), TOOL("tool");
        private final String key;
        Category(String key) { this.key = key; }
        public Component label() {
            return Component.translatable("tooltip.programmable_staff.rune_type." + key).withColor(ItemTooltip.MUTED);
        }
    }

    private final Category category;
    private final RuneCost cost;
    private final RuneRecipe recipe;

    protected RuneItem(Properties properties, Category category, RuneCost cost, RuneRecipe recipe) {
        super(properties);
        this.category = category;
        this.cost = cost;
        this.recipe = recipe;
    }

    public final Category category() { return category; }
    public final RuneCost cost() { return cost; }
    public final RuneRecipe recipe() { return recipe; }
    public final boolean available() { return recipe.shape() != RuneRecipe.Shape.UNAVAILABLE; }

    // Suspending acquisition does not disable existing stacks or spells saved in staffs.
    public final boolean acquisitionPaused() { return recipe.shape() == RuneRecipe.Shape.WITHHELD; }

    public static RuneItem find(ResourceLocation id) {
        return id != null && BuiltInRegistries.ITEM.get(id) instanceof RuneItem rune ? rune : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        appendRuneTooltip(tooltip, ItemTooltip.expanded());
    }

    public void appendRuneTooltip(List<Component> tooltip, boolean expanded) {
        tooltip.add(category.label());
        appendEffect(tooltip, expanded);
        if (!expanded) {
            tooltip.add(ItemTooltip.hint());
        } else if (category != Category.TOOL) {
            tooltip.add(costLine());
        }
    }

    public Component costLine() {
        int ticks = cost.chantTicks();
        String chant = (ticks > 0 ? "+" : "") + ItemTooltip.seconds(ticks);
        return ItemTooltip.line("cost", ItemTooltip.number(cost.mana()), ItemTooltip.number(chant));
    }

    protected abstract void appendEffect(List<Component> tooltip, boolean expanded);

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }
}
