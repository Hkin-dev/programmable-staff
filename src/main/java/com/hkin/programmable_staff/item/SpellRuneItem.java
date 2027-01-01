package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.spell.RuneCost;
import com.hkin.programmable_staff.spell.StaffCasting.ProjectileDef;
import com.hkin.programmable_staff.spell.StaffCasting.TriggerMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public class SpellRuneItem extends RuneItem {
    private final ProjectileDef definition;
    private final boolean warning;
    private final boolean consumable;

    public SpellRuneItem(Properties properties, RuneCost cost, ProjectileDef definition, RuneRecipe recipe) {
        this(properties, cost, definition, recipe, false, false);
    }

    public SpellRuneItem(Properties properties, RuneCost cost, ProjectileDef definition, RuneRecipe recipe,
                         boolean warning, boolean consumable) {
        super(properties, Category.SPELL, cost, recipe);
        this.warning = warning;
        this.consumable = consumable;
        this.definition = definition;
    }

    public ProjectileDef definition() { return definition; }
    public String getRuneType() { return definition.type(); }
    public boolean isExperimental() { return definition.field() != null; }
    public boolean isConsumable() { return consumable; }
    public boolean isTrigger() { return definition.mode() != TriggerMode.NONE; }

    public static SpellRuneItem resolve(ResourceLocation id) {
        return find(id) instanceof SpellRuneItem spell && spell.available() ? spell : null;
    }

    static Component experimentalLabel() {
        return Component.translatable("tooltip.programmable_staff.rune_type.experimental").withStyle(ChatFormatting.GOLD);
    }

    Component riskWarning() {
        return Component.translatable("tooltip.programmable_staff.risk." + getRuneType()).withStyle(ChatFormatting.RED);
    }

    @Override
    protected void appendEffect(List<Component> tooltip, boolean expanded) {
        if (isExperimental()) {
            tooltip.add(experimentalLabel());
            tooltip.add(riskWarning());
        }
        if (definition.creature() != null) {
            tooltip.add(ItemTooltip.line(available() ? "summon_effect" : "summon_unavailable").withColor(ItemTooltip.TEXT));
            if (definition.ritual() != null) {
                tooltip.add(ItemTooltip.line("summon_milestone." + definition.creature()));
            }
            return;
        }

        String stats = "spell_stat." + definition.kind();
        var description = ItemTooltip.line("rune." + getRuneType()).withColor(ItemTooltip.TEXT);
        if (isExperimental()) {
            tooltip.add(description);
            if (expanded) {
                tooltip.add(ItemTooltip.line(stats + ".primary"));
                tooltip.add(ItemTooltip.line(stats + ".secondary"));
            }
            return;
        }

        var damage = new java.math.BigDecimal(Float.toString(definition.damage())).stripTrailingZeros().toPlainString();
        tooltip.add(ItemTooltip.line(stats + ".primary", ItemTooltip.number(damage), ItemTooltip.initialSpeed(Double.toString(definition.speed()))));
        if (warning) tooltip.add(Component.translatable("tooltip.programmable_staff.terrain_warning").withStyle(ChatFormatting.GOLD));
        if (consumable) tooltip.add(ItemTooltip.line("consumable").withStyle(ChatFormatting.GOLD));
        if (expanded) {
            tooltip.add(description);
            if ("lightsaber".equals(definition.kind())) {
                tooltip.add(ItemTooltip.line(stats + ".range", ItemTooltip.number(ProjectileDef.SABER_RANGE)));
            } else if ("tnt".equals(definition.kind())) {
                tooltip.add(ItemTooltip.line(stats + ".secondary", ItemTooltip.number(ItemTooltip.seconds(definition.lifetimeTicks())),
                        ItemTooltip.number(definition.radius())));
            } else {
                tooltip.add(ItemTooltip.line(stats + ".secondary", ItemTooltip.number(ItemTooltip.seconds(definition.lifetimeTicks()))));
            }
        }
    }
}
