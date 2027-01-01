package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.mojang.datafixers.util.Either;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Inventory inspection panel. Gather keeps the original translation arguments, before vanilla wraps them. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class WandPanel {
    private static final int GOLD = 0xFFE7BD76, EDGE = 0xFF946942, RULE = 0xFF654B40;
    private static final int CREAM = 0xFFFFEDC2, INK = 0xFF19151C, PALE = 0xFFE1D8CB;
    private static final int ACCENT = 0x84DFD4;
    private static final int PAD = 8, STEP = 12;
    private static Pending pending;

    private record Pending(ItemStack stack, List<Either<FormattedText, TooltipComponent>> lines,
                           Map<Component, String> fields) {}

    static void capture(ItemStack stack, List<Either<FormattedText, TooltipComponent>> lines, Map<Component, String> fields) {
        pending = null;
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(ProgrammableStaff.MODID)
                || lines.isEmpty() || lines.stream().anyMatch(l -> !(l.left().orElse(null) instanceof Component))) return;
        pending = new Pending(stack, lines, fields);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(RenderTooltipEvent.Pre event) {
        var source = pending;
        pending = null;
        if (source == null || source.stack != event.getItemStack() || event.getComponents().isEmpty()) return;
        new WandPanel(event, source).render(event);
        event.setCanceled(true);
    }

    private final Font font;
    private final GuiGraphics g;
    private final ItemStack stack;
    private final int inner;
    private final List<Line> body = new ArrayList<>();
    private final List<Stat> stats = new ArrayList<>();
    private final List<Line> extra = new ArrayList<>();
    private final List<Line> hint = new ArrayList<>();
    private final List<Line> heading = new ArrayList<>();
    private final List<Line> subtitle = new ArrayList<>();
    private final StaffData data;
    private final int slots;
    private record Line(FormattedCharSequence text, int width) {}
    private record Stat(Mark icon, String name, String value) {}

    private WandPanel(RenderTooltipEvent.Pre event, Pending source) {
        font = event.getFont();
        g = event.getGraphics();
        stack = source.stack;
        data = stack.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        slots = stack.getItem() instanceof StaffItem staff ? staff.slotCapacity(stack) : 0;
        boolean wide = slots > 0 || (stack.getItem() instanceof SpellRuneItem spell && spell.isExperimental());
        inner = Math.min(wide ? 180 : 166, Math.max(104, event.getScreenWidth() - 2 * PAD - 12));
        var title = (Component) source.lines.getFirst().left().orElseThrow();
        wrap(heading, title, inner - 34);
        if (stack.getItem() instanceof RuneItem rune) wrap(subtitle, rune.category().label(), inner - 34);
        boolean details = false;
        for (int i = 1; i < source.lines.size(); i++) {
            var line = source.lines.get(i);
            var text = (Component) line.left().orElseThrow();
            var id = source.fields.getOrDefault(text, ItemTooltipLayout.key(line));
            if (text.getString().isBlank() || ItemTooltipLayout.isCategory(id)) continue;
            if (id.startsWith("summary.cast_order.")) {
                wrap(subtitle, text, inner - 34);
            } else if (id.equals("details")) {
                wrap(hint, text, inner);
            } else if (id.equals("active_modifiers")) {
                details = true;
                wrap(extra, text, inner);
            } else if (details || !stat(text, id)) {
                wrap(details || (slots > 0 && !stats.isEmpty()) ? extra : body, text, inner);
            }
        }
    }

    private void wrap(List<Line> into, Component text, int limit) {
        for (var row : font.split(text, limit)) into.add(new Line(row, font.width(row)));
    }

    // Only align numeric arguments marked by the item. Never split a translated sentence on digits.
    private boolean stat(Component text, String id) {
        Mark icon = Mark.forId(id);
        if (icon == null) return false;
        var name = new StringBuilder();
        var value = new StringBuilder();
        for (var part : text.toFlatList()) {
            var color = part.getStyle().getColor();
            boolean number = color != null && (color.getValue() == ACCENT ||
                    (id.equals("summary.durability") && color.getValue() == 0xFFFF55));
            if (number || !value.isEmpty()) value.append(part.getString());
            else name.append(part.getString());
        }
        String label = name.toString().strip(), amount = value.toString().strip();
        if (label.isEmpty() || amount.isEmpty() || font.width(label) + font.width(amount) + 23 > inner) return false;
        if (label.endsWith("×") || label.endsWith("+") || label.endsWith("−") || label.endsWith("-")) {
            amount = label.substring(label.length() - 1) + amount;
            label = label.substring(0, label.length() - 1).stripTrailing();
        }
        stats.add(new Stat(icon, label, amount));
        return true;
    }

    private int lines(List<Line> rows, int x, int y, boolean paint) {
        for (var row : rows) {
            if (paint) g.drawString(font, row.text, x, y, PALE, false);
            y += STEP;
        }
        return y;
    }

    private int layout(boolean paint) {
        int head = Math.max(24, (heading.size() + subtitle.size()) * STEP - 3);
        int y = PAD + (head - (heading.size() + subtitle.size()) * STEP + 3) / 2;
        if (paint) {
            g.pose().pushPose();
            g.pose().translate(PAD, PAD + (head - 24) / 2f, 0);
            g.pose().scale(1.5f, 1.5f, 1);
            g.renderItem(stack, 0, 0);
            g.pose().popPose();
            for (var row : heading) {
                g.drawString(font, row.text, PAD + 32, y, CREAM, true);
                y += STEP;
            }
            lines(subtitle, PAD + 32, y, true);
        }
        y = PAD + head + 1;
        if (!body.isEmpty()) y = lines(body, PAD, divider(y, paint), paint);
        if (!stats.isEmpty()) {
            y = divider(y, paint);
            for (var stat : stats) {
                if (paint) {
                    stat.icon.paint(g, PAD, y);
                    g.drawString(font, stat.name, PAD + 14, y, PALE, false);
                    g.drawString(font, stat.value, PAD + inner - font.width(stat.value), y, stat.icon.color, false);
                }
                y += STEP;
            }
        }
        if (slots > 0) y = program(divider(y, paint), paint);
        if (!extra.isEmpty()) y = lines(extra, PAD, divider(y, paint), paint);
        if (!hint.isEmpty()) {
            y = divider(y, paint);
            for (var row : hint) {
                if (paint) g.drawString(font, row.text, PAD + (inner - row.width) / 2, y, GOLD, false);
                y += STEP;
            }
        }
        return y + PAD - 2;
    }

    private int program(int y, boolean paint) {
        int columns = Math.max(1, inner / 18);
        int shown = Math.min(slots, 100);
        if (paint) {
            var fixed = Exploration.of(stack);
            int filled = data.filledRuneCount();
            var label = Component.translatable("tooltip.programmable_staff.summary.slots", filled, slots);
            g.drawString(font, label, PAD, y, GOLD, false);
            if (shown < slots) {
                String more = "+" + (slots - shown);
                g.drawString(font, more, PAD + inner - font.width(more), y, GOLD, false);
            }
            for (int i = 0; i < shown; i++) {
                int x = PAD + (i % columns) * 18, top = y + 13 + (i / columns) * 18;
                boolean occupied = i < data.runes().size() && !StaffData.isEmptySlot(data.runes().get(i));
                g.fill(x, top, x + 18, top + 18, fixed.fixed(i) ? GOLD : occupied ? EDGE : 0xFF544139);
                g.fill(x + 1, top + 1, x + 17, top + 17, occupied ? 0xFF352332 : 0xFF100E15);
                if (occupied) {
                    var rune = BuiltInRegistries.ITEM.get(data.runes().get(i));
                    g.renderItem(rune.getDefaultInstance(), x + 1, top + 1);
                }
                if (fixed.fixed(i)) g.fill(x, top, x + 5, top + 2, CREAM);
            }
        }
        return y + 13 + 18 * ((shown + columns - 1) / columns);
    }

    private int divider(int y, boolean paint) {
        if (paint) {
            int mid = PAD + inner / 2;
            g.fill(PAD, y + 3, mid - 4, y + 4, RULE);
            g.fill(mid + 5, y + 3, PAD + inner, y + 4, RULE);
            g.fill(mid - 1, y + 3, mid + 2, y + 4, EDGE);
            g.fill(mid, y + 2, mid + 1, y + 5, GOLD);
        }
        return y + 9;
    }

    private void render(RenderTooltipEvent.Pre event) {
        int w = inner + PAD * 2, h = layout(false);
        int sw = event.getScreenWidth(), sh = event.getScreenHeight();
        // Prefer the right side. At large GUI scales even a centred slot needs breathing room.
        int room = Math.max(event.getX(), sw - event.getX()) - 15;
        float scale = Math.min(1f, Math.min(Math.max(room, sw / 3) / (float) w, (sh - 10f) / h));
        if (scale <= 0) return;
        int width = (int) Math.ceil(w * scale), height = (int) Math.ceil(h * scale);
        int right = event.getX() + 10, left = event.getX() - 10 - width;
        int x = right + width <= sw - 4 ? right : left;
        x = Math.clamp(x, 4, sw - width - 4);
        int y = Math.clamp(event.getY() - 16, 4, sh - height - 4);
        g.flush();
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 400);
            g.pose().scale(scale, scale, 1);
            frame(w, h);
            layout(true);
            g.flush();
        } finally {
            g.pose().popPose();
        }
    }

    private void frame(int w, int h) {
        g.fill(2, 2, w + 2, h + 2, 0x88000000);
        g.fill(0, 0, w, h, 0xFF09080B);
        g.fill(1, 1, w - 1, h - 1, EDGE);
        g.fill(2, 2, w - 2, h - 2, INK);
        g.fill(3, 3, w - 3, h - 3, 0xFF392A2B);
        g.fillGradient(4, 4, w - 4, h - 4, 0xFF231D25, 0xFF14131B);
        for (int dx : new int[]{-1, 1}) for (int dy : new int[]{-1, 1}) {
            int x = dx > 0 ? 1 : w - 2, y = dy > 0 ? 1 : h - 2;
            g.fill(Math.min(x, x + 9 * dx), y, Math.max(x, x + 9 * dx) + 1, y + 1, GOLD);
            g.fill(x, Math.min(y, y + 9 * dy), x + 1, Math.max(y, y + 9 * dy) + 1, GOLD);
            for (int i = 1; i <= 3; i++) {
                int u = x + i * dx, v = y + (4 - i) * dy;
                g.fill(u, v, u + 1, v + 1, GOLD);
            }
        }
    }

    // Nine-pixel GUI marks, encoded left to right as bit masks. No texture atlas or font fallback.
    private enum Mark {
        MANA(0xFF82D6FF, 16,16,56,124,124,254,190,124,56),
        REGEN(0xFF87E5C6, 60,66,129,16,56,16,129,66,60),
        CAST(0xFFF5D18D, 16,8,260,130,511,130,260,8,16),
        CHANT(0xFFF5D18D, 254,68,68,40,16,40,84,124,254),
        COOLDOWN(0xFFB6C8EE, 56,68,146,272,284,256,130,68,56),
        DAMAGE(0xFFFFA184, 3,7,14,28,184,112,48,72,128),
        SPEED(0xFFB8E48D, 0,136,68,34,17,34,68,136,0),
        SPREAD(0xFFF6D48D, 7,3,37,72,511,72,37,3,7),
        WEAR(0xFFEFCE92, 16,124,254,130,130,68,68,40,16),
        EFFECT(0xFFDBB2FF, 16,16,56,108,455,108,56,16,16);

        final int color;
        final int[] rows;
        Mark(int color, int... rows) {
            this.color = color;
            this.rows = rows;
        }

        static Mark forId(String id) {
            if (id.equals("spell_stat.black_hole.primary#2")) return DAMAGE;
            if (id.equals("modifier_stat.split_step") || id.equals("modifier_stat.split_variant")) return SPREAD;
            if (id.equals("spell_stat.tnt.secondary#0")) return EFFECT;
            if (id.equals("spell_stat.tnt.secondary#1")) return CHANT;
            if (id.startsWith("spell_stat.")) {
                if (id.endsWith("primary#1")) return SPEED;
                if (id.endsWith("primary") || id.endsWith("primary#0")) return DAMAGE;
                if (id.endsWith(".secondary")) return CHANT;
                return EFFECT;
            }
            if (id.startsWith("modifier_stat.reverse_digit")) return null;
            if (id.startsWith("modifier_stat.damage_")) return DAMAGE;
            if (id.startsWith("modifier_stat.speed_")) return SPEED;
            if (id.startsWith("modifier_stat.cooldown_")) return COOLDOWN;
            if (id.startsWith("modifier_stat.")) return EFFECT;
            return switch (id) {
                case "summary.mana", "cost#0", "summary.enchanted#0" -> MANA;
                case "summary.cast_limit" -> CAST;
                case "summary.regen" -> REGEN;
                case "summary.chant", "cost#1" -> CHANT;
                case "summary.cooldown" -> COOLDOWN;
                case "summary.durability", "tool_rune.harvest_tier" -> WEAR;
                case "tool_rune.attack_damage", "summary.enchanted#1" -> DAMAGE;
                case "tool_rune.attack_speed", "tool_rune.mining_speed" -> SPEED;
                default -> null;
            };
        }

        void paint(GuiGraphics g, int x, int y) {
            for (int r = 0; r < rows.length; r++) {
                for (int bits = rows[r]; bits != 0;) {
                    int start = Integer.numberOfTrailingZeros(bits);
                    int length = Integer.numberOfTrailingZeros(~(bits >> start));
                    g.fill(x + 9 - start - length, y + r, x + 9 - start, y + r + 1, color);
                    bits &= -1 << (start + length);
                }
            }
        }
    }
}
