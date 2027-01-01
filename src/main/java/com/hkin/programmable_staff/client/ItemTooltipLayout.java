package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ManaBottleItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.StaffItem;
import com.mojang.datafixers.util.Either;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.ListIterator;
import java.util.Map;
import java.util.regex.Pattern;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class ItemTooltipLayout {
    private static final int MAX_WIDTH = 216;
    private static final String PREFIX = "tooltip.programmable_staff.";

    private static final Pattern FIELD_BREAK = Pattern.compile(" +· +");
    private static final Pattern TARGET_BREAK = Pattern.compile(" +[·/] +");

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOW)
    public static void wrapDescriptions(RenderTooltipEvent.GatherComponents event) {
        var item = event.getItemStack().getItem();
        if (!(item instanceof RuneItem || item instanceof StaffItem || item instanceof ManaBottleItem)) {
            WandPanel.capture(event.getItemStack(), event.getTooltipElements(), Map.of());
            return;
        }
        var fields = new IdentityHashMap<Component, String>();
        if (event.getMaxWidth() <= 0 || event.getMaxWidth() > MAX_WIDTH) event.setMaxWidth(MAX_WIDTH);
        var lines = event.getTooltipElements();
        // Keep native components intact for search, narration and other tooltip providers.
        boolean compact = lines.stream().anyMatch(line -> key(line).equals("details"));
        int primary = -1;
        for (int i = 1; i < lines.size(); i++) {
            String id = key(lines.get(i));
            if (compact && isCategory(id)) {
                lines.remove(i);
                break;
            }
            if (id.startsWith("spell_stat.") && id.endsWith(".primary")) primary = i;
            if (id.equals("cost") || id.equals("tool_rune.harvest_tier") || id.equals("tool_rune.attack_damage")
                    || (id.startsWith("spell_stat.") && id.endsWith(".secondary"))) {
                // Keep projectile damage with the other stats below the description and any warning.
                if (primary > 0 && primary < i - 1 && key(lines.get(i - 1)).startsWith("rune.")) {
                    lines.add(i - 1, lines.remove(primary));
                    i--;
                }
                lines.add(i, Either.left(Component.empty()));
                break;
            }
        }

        var it = lines.listIterator();
        while (it.hasNext()) {
            var line = it.next();
            String id = key(line);
            if (id.equals("modifier_stat.farsight") || id.equals("modifier_stat.wide_perception")) {
                splitFields(it, (Component) line.left().orElseThrow(), TARGET_BREAK, fields, id);
            } else if (id.equals("cost") || id.startsWith("spell_stat.") || id.startsWith("modifier_stat.")
                    || id.startsWith("summary.") || id.startsWith("tool_rune.use.") || id.startsWith("arcana.")
                    || id.equals("mana_bottle")) {
                splitFields(it, (Component) line.left().orElseThrow(), FIELD_BREAK, fields, id);
            }
        }
        if (item instanceof StaffItem staff && !compact) StaffModifierTooltip.append(event, staff);
        else StaffModifierTooltip.reset();
        // Keep the underlying searchable and narrated text unchanged.
        var panel = new ArrayList<>(lines);
        if (compact && item instanceof RuneItem rune && rune.category() != RuneItem.Category.TOOL) {
            var cost = rune.costLine();
            panel.add(Either.left(cost));
            var extra = panel.listIterator(panel.size() - 1);
            extra.next();
            splitFields(extra, cost, FIELD_BREAK, fields, "cost");
        } else if (compact && item instanceof StaffItem staff) {
            var timing = new ArrayList<Component>();
            staff.appendTiming(event.getItemStack(), timing);
            timing.forEach(line -> panel.add(Either.left(line)));
        }
        WandPanel.capture(event.getItemStack(), panel, fields);
    }

    @SubscribeEvent
    public static void scrollStaffPreview(ScreenEvent.MouseScrolled.Pre event) {
        StaffModifierTooltip.scroll(event);
    }

    @SubscribeEvent
    public static void closeStaffPreview(ScreenEvent.Closing event) {
        StaffModifierTooltip.reset();
    }

    // Only these three labels are already shown in the panel header.
    static boolean isCategory(String id) {
        return id.equals("rune_type.tool") || id.equals("rune_type.modifier") || id.equals("rune_type.spell");
    }

    static String key(Either<FormattedText, TooltipComponent> line) {
        if (line.left().orElse(null) instanceof Component c && c.getContents() instanceof TranslatableContents t
                && t.getKey().startsWith(PREFIX)) return t.getKey().substring(PREFIX.length());
        return "";
    }

    // Split translated stat groups without losing the colour of numeric arguments.
    private static void splitFields(ListIterator<Either<FormattedText, TooltipComponent>> lines,
                                    Component text, Pattern separator, Map<Component, String> fieldsByRow, String id) {
        if (!separator.matcher(text.getString()).find()) return;
        var row = Component.empty();
        int partNumber = 0;
        lines.remove();
        for (var part : text.toFlatList()) {
            String[] fields = separator.split(part.getString(), -1);
            for (int i = 0; i < fields.length; i++) {
                if (i > 0) {
                    fieldsByRow.put(row, id + "#" + partNumber++);
                    lines.add(Either.left(row));
                    row = Component.empty();
                }
                if (!fields[i].isEmpty()) row.append(Component.literal(fields[i]).setStyle(part.getStyle()));
            }
        }
        fieldsByRow.put(row, id + "#" + partNumber);
        lines.add(Either.left(row));
    }
}
