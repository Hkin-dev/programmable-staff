package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.spell.ModifierRule;
import com.hkin.programmable_staff.spell.RuneCost;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public class ModifierRuneItem extends RuneItem {
    private final String type;
    private final ModifierRule rule;
    private final String stat;

    public ModifierRuneItem(Properties properties, String type, RuneCost cost, ModifierRule rule,
                            String stat, RuneRecipe recipe) {
        super(properties, Category.MODIFIER, cost, recipe);
        this.type = type;
        this.rule = rule;
        this.stat = stat;
    }

    public String getModifierType() { return type; }
    public ModifierRule rule() { return rule; }

    public static ModifierRule ruleOf(ResourceLocation id) {
        return find(id) instanceof ModifierRuneItem rune ? rune.rule : null;
    }

    static Component zetaWarning() {
        return ItemTooltip.line("greek.zeta_warning").withStyle(net.minecraft.ChatFormatting.GOLD);
    }

    @Override
    protected void appendEffect(List<Component> tooltip, boolean expanded) {
        String prefix = "modifier_stat.";
        if (rule.directive() == ModifierRule.Directive.REVERSE_DIGIT) {
            tooltip.add(ItemTooltip.line(prefix + stat, ItemTooltip.number(rule.value())).withColor(ItemTooltip.TEXT));
            return;
        }
        if (rule.directive().greek()) {
            tooltip.add(ItemTooltip.line(prefix + stat).withColor(ItemTooltip.TEXT));
            if (rule.directive() == ModifierRule.Directive.ZETA) tooltip.add(zetaWarning());
            if (expanded) {
                tooltip.add(ItemTooltip.line("greek.once"));
                tooltip.add(ItemTooltip.line("greek.copy"));
            }
            return;
        }
        if (rule.directive() == ModifierRule.Directive.INACTIVE) {
            tooltip.add(ItemTooltip.line(prefix + stat));
            return;
        }
        var target = rule.target();
        if (target != null) {
            tooltip.add(target.range() > 0
                    ? ItemTooltip.line(prefix + "farsight", ItemTooltip.number(target.range()))
                    : ItemTooltip.line(prefix + "wide_perception", ItemTooltip.number(target.count()), ItemTooltip.number(target.angle())));
        } else if (rule.effectLabel() != null) {
            tooltip.add(ItemTooltip.line(prefix + "effect", Component.translatable(rule.effectLabel()).withColor(ItemTooltip.ACCENT)));
        } else if (rule.statAmount() != null) {
            var amount = switch (stat) {
                case "speed_boost", "speed_reduce" -> ItemTooltip.initialSpeed(rule.statAmount());
                default -> ItemTooltip.number(rule.statAmount());
            };
            tooltip.add(ItemTooltip.line(prefix + stat, amount));
        } else if (rule.value() > 0 && (rule.directive() == ModifierRule.Directive.APPLY
                || rule.directive() == ModifierRule.Directive.HOMING)) {
            tooltip.add(ItemTooltip.line(prefix + stat, ItemTooltip.number(rule.value())));
        } else if (hasSummary()) {
            tooltip.add(ItemTooltip.line(prefix + stat).withColor(ItemTooltip.TEXT));
        } else {
            tooltip.add(ItemTooltip.line("rune." + type).withColor(ItemTooltip.TEXT));
            return;
        }
        if (stat.equals("split_two") || stat.equals("split_three") || stat.equals("split_ten")) {
            tooltip.add(ItemTooltip.line(prefix + "split_step", ItemTooltip.number(StaffCasting.SPLIT_STEP_DEGREES)));
            if (expanded) for (var spell : SplitVariants.ITEMS) {
                var degrees = java.math.BigDecimal.valueOf(spell.definition().spreadModifier())
                        .multiply(java.math.BigDecimal.valueOf(StaffCasting.SPLIT_STEP_DEGREES));
                tooltip.add(ItemTooltip.line(prefix + "split_variant", Component.translatable(spell.getDescriptionId()),
                        ItemTooltip.number(degrees.stripTrailingZeros().toPlainString())));
            }
        }
        if (expanded) tooltip.add(ItemTooltip.line("rune." + type).withColor(ItemTooltip.TEXT));
        if (expanded && (type.equals("phasing") || type.equals("world_heart"))) {
            tooltip.add(ItemTooltip.line("virtual_flight").withColor(0x7BD9F6));
        }
    }

    // Only nonstandard projectiles need an extra line on the split rune. Triggers inherit their base.
    private static final class SplitVariants {
        static final List<SpellRuneItem> ITEMS = ModItems.ITEMS.getEntries().stream()
                .map(entry -> entry.get()).filter(SpellRuneItem.class::isInstance).map(SpellRuneItem.class::cast)
                .filter(s -> !s.isTrigger() && !s.isExperimental() && s.definition().creature() == null
                        && s.definition().spreadModifier() != 1.0).toList();
    }

    private boolean hasSummary() {
        return switch (rule.directive()) {
            case DIGIT, MORE, EXHAUST, AUTO -> false;
            default -> !stat.equals("base");
        };
    }
}
