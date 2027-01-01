package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.spell.TrueNames;
import com.hkin.programmable_staff.alchemy.OpusItems;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.ProjectileModifiers;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import com.hkin.programmable_staff.network.Inscription;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class StaffEditScreen extends AbstractContainerScreen<StaffEditMenu> {
    private static final ResourceLocation CONTAINER =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation DISABLED_SLOT =
            ResourceLocation.withDefaultNamespace("container/crafter/disabled_slot");
    private static final String KEY = "screen.programmable_staff.editor.";
    private static final int PANEL_COLOR = 0xffc6c6c6;
    private static final int TEXT_COLOR = 0x404040;
    private static final int BORDER = 5;
    private static final int CONTAINER_WIDTH = 176;
    private static final int CONTAINER_HEIGHT = 222;
    private static final int SLOT_SIZE = 18;
    private static final int STAFF_SLOT_X = 8;
    private static final int STAFF_SLOT_Y = 9;

    private static final String OP = "opus.programmable_staff.";
    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation HOVER = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation DISABLED = ResourceLocation.withDefaultNamespace("widget/button_disabled");
    private static final int PANEL_WIDTH = 210, GAP = 4, BODY = 36, BUTTON_H = 18;
    private static final int MINUS = 78, VALUE = 98, PLUS = 150, RESET = 170;
    private int selected = -1;
    private int sheet, copySlot = -1;
    private boolean filtered;
    private int typing = -1;
    private EditBox input;
    private int consumedButton = -1;

    private record Layout(boolean stacked, int gridX, int gridY, int x, int y, int pitch, int h) {
        int header() { return pitch < 21 ? 27 : BODY; }
        int row(int index) { return y + header() + index * pitch + (pitch - BUTTON_H) / 2; }
    }

    // Use the same coordinates for drawing and hit testing, including after a GUI scale change.
    private Layout layout(int rows) {
        int span = imageWidth + GAP + PANEL_WIDTH;
        boolean stacked = width < span + 4 || height < imageHeight;
        int gridHeight = stacked ? menu.rows * SLOT_SIZE + 14 : 0;
        // Keep the grid fixed when switching between one-field and four-field runes.
        int room = height - gridHeight;
        boolean compact = room < BODY + 4 * 21 + 26;
        int padding = compact ? 46 : BODY + 26;
        int pitch = compact ? 18 : Math.clamp((room - padding) / 4, 21, 30);
        int h = padding + pitch * rows;
        int top = (room - padding - pitch * 4) / 2;
        if (stacked) {
            return new Layout(true, (width - menu.columns * SLOT_SIZE) / 2 + 1, top + 8,
                    (width - PANEL_WIDTH) / 2, top + gridHeight, pitch, h);
        }
        if (rows == 4 && imageHeight - h >= 0 && imageHeight - h <= 8) h = imageHeight;
        int left = (width - span) / 2;
        return new Layout(false, left + StaffEditMenu.GRID_X, topPos + StaffEditMenu.GRID_Y,
                left + imageWidth + GAP, Math.min(topPos, top), pitch, h);
    }

    private void sendEdit(int command) {
        if (minecraft != null && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, command);
    }

    private boolean onStaff(double x, double y) {
        return inside(x, y, leftPos + STAFF_SLOT_X, topPos + STAFF_SLOT_Y, 16, 16);
    }

    private static boolean inside(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private int editableSlot(double x, double y, int gx, int gy) {
        if (x < gx || y < gy) return -1;
        int dx = (int) (x - gx), dy = (int) (y - gy);
        int slot = dy / SLOT_SIZE * menu.columns + dx / SLOT_SIZE;
        if (dx >= menu.columns * SLOT_SIZE || dx % SLOT_SIZE >= 16 || dy % SLOT_SIZE >= 16
                || slot >= menu.slotCapacity || TrueNames.fields(menu.getSlot(slot).getItem()).isEmpty()) return -1;
        return slot;
    }

    private void select(int slot) {
        if (slot != selected) { sheet = 0; filtered = false; }
        selected = slot;
        typing = -1;
        input = null;
        if (slot < 0) leftPos = (width - imageWidth) / 2;
        hoveredSlot = null;
    }

    private List<TrueNames.Field> availableFields() {
        if (selected < 0 || !menu.embedded() || !menu.getCarried().isEmpty()) return List.of();
        var rune = menu.getSlot(selected).getItem();
        var all = TrueNames.fields(rune);
        if (!filtered) return all;
        var name = TrueNames.name(rune);
        var changed = all.stream().filter(f -> name.contains(f.key())).toList();
        if (!changed.isEmpty()) return changed;
        filtered = false;
        return all;
    }

    private List<TrueNames.Field> fields() {
        var all = availableFields();
        sheet = Math.min(sheet, Math.max(0, (all.size() - 1) / 4));
        return all.subList(sheet * 4, Math.min(all.size(), sheet * 4 + 4));
    }

    private void flip(int delta) {
        select(selected);
        sheet = Math.floorMod(sheet + delta, Math.max(1, (availableFields().size() + 3) / 4));
    }

    private void edit(String field, int action, int value) {
        var id = ModItems.getRuneId(menu.getSlot(selected).getItem().getItem());
        if (id != null) PacketDistributor.sendToServer(new Inscription(menu.containerId, selected, id, field, action, value));
    }

    private static boolean choice(TrueNames.Field f) {
        return f.min() == 0 && f.max() == 1 || switch (f.key()) {
            case "pattern", "formation", "receiver", "refresh", "critical", "filter", "cleanse", "mineTier" -> true;
            default -> false;
        };
    }

    private static String display(TrueNames.Field f, int v) {
        if (choice(f)) return Component.translatable(OP + (f.max() == 1 ? (v == 0 ? "no" : "yes") : f.key() + "." + v)).getString();
        if (v == 0 && switch (f.key()) {
            case "timer", "fuse", "pulseStart", "pulseLimit", "readLimit", "stay", "copies", "holdStill", "pierceLimit", "phaseLimit" -> true;
            default -> false;
        } || v == -1 && f.key().equals("facing")) return Component.translatable(OP + "auto").getString();
        return f.format(v);
    }

    private void startInput(Layout panel, int row, TrueNames.Field field) {
        typing = row;
        input = new EditBox(font, panel.x + VALUE, panel.row(row), 50, BUTTON_H, Component.translatable(OP + field.key()));
        input.setMaxLength(10);
        input.setFilter(s -> s.matches("-?[0-9]*\\.?[0-9]*"));
        input.setValue(field.format(field.value(TrueNames.name(menu.getSlot(selected).getItem()))));
        input.setFocused(true);
        input.moveCursorToStart(true);
    }

    private Integer parsed(TrueNames.Field f) {
        try {
            int value = new java.math.BigDecimal(input.getValue()).multiply(java.math.BigDecimal.valueOf(f.scale())).intValueExact();
            return value >= f.min() && value <= f.max() ? value : null;
        } catch (NumberFormatException | ArithmeticException invalid) {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == consumedButton) consumedButton = -1;
        if (selected >= 0) {
            consumedButton = button;
            var fields = fields();
            if (fields.isEmpty()) { select(-1); return true; }
            var panel = layout(fields.size());
            int slot = editableSlot(x, y, panel.gridX, panel.gridY);
            if (slot >= 0 && (button == 0 || button == 1)) {
                select(slot);
                return true;
            }
            if (button == 2) {
                select(selected);
                filtered = !filtered;
                sheet = 0;
                return true;
            }
            if (button == 1) { flip(1); return true; }
            if (button != 0) return true;
            if (availableFields().size() > 4 && inside(x, y, panel.x + 126, panel.y + panel.header() / 2 - 9, 56, 18)) {
                flip(x < panel.x + 154 ? -1 : 1);
                return true;
            }
            if (!inside(x, y, panel.x, panel.y, PANEL_WIDTH, panel.h)
                    || inside(x, y, panel.x + PANEL_WIDTH - 26, panel.y + panel.header() / 2 - 9, 18, BUTTON_H)) {
                select(-1);
                return true;
            }
            for (int i = 0; i < fields.size(); i++) {
                int top = panel.row(i);
                if (inside(x, y, panel.x + VALUE, top, 50, BUTTON_H)) {
                    if (choice(fields.get(i))) {
                        var f = fields.get(i);
                        int current = f.value(TrueNames.name(menu.getSlot(selected).getItem()));
                        select(selected);
                        edit(f.key(), Inscription.SET, current == f.max() ? f.min() : current + 1);
                    } else if (typing == i) input.mouseClicked(x, y, button);
                    else startInput(panel, i, fields.get(i));
                    return true;
                }
                var f = fields.get(i);
                int v = f.value(TrueNames.name(menu.getSlot(selected).getItem()));
                int op = -1;
                if (inside(x, y, panel.x + MINUS, top, 18, BUTTON_H) && v > f.min()) op = hasShiftDown() ? 0 : 1;
                if (inside(x, y, panel.x + PLUS, top, 18, BUTTON_H) && v < f.max()) op = hasShiftDown() ? 4 : 3;
                if (inside(x, y, panel.x + RESET, top, 32, BUTTON_H) && v != f.initial()) op = 2;
                if (op >= 0) {
                    select(selected);
                    edit(f.key(), op, 0);
                    return true;
                }
            }
            return true;
        }
        if (button == 0 && onStaff(x, y) && (menu.embedded() || menu.getCarried().is(OpusItems.STONE.get()))) {
            consumedButton = button;
            sendEdit(0);
            return true;
        }
        if (button == 1 && menu.embedded() && menu.getCarried().isEmpty()) {
            int slot = editableSlot(x, y, leftPos + StaffEditMenu.GRID_X, topPos + StaffEditMenu.GRID_Y);
            if (slot >= 0) {
                consumedButton = button;
                select(slot);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == consumedButton) { consumedButton = -1; return true; }
        return selected >= 0 || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (selected < 0) return super.charTyped(c, mods);
        if (input != null) input.charTyped(c, mods);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (selected < 0) return super.keyPressed(key, scan, mods);
        var fields = fields();
        if (fields.isEmpty() || typing >= fields.size()) { select(-1); return true; }
        if (input == null && hasControlDown()) {
            switch (key) {
                case GLFW.GLFW_KEY_Z -> edit("", Inscription.UNDO, 0);
                case GLFW.GLFW_KEY_R -> edit("", Inscription.RESET, 0);
                case GLFW.GLFW_KEY_C -> copySlot = selected;
                case GLFW.GLFW_KEY_V -> edit("", Inscription.COPY, copySlot);
            }
            return true;
        }
        if (input == null && (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN)) {
            flip(key == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            select(input == null ? -1 : selected);
        } else if (key == GLFW.GLFW_KEY_TAB || input != null && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            int next = Math.floorMod(typing + (hasShiftDown() ? -1 : 1), fields.size());
            boolean advance = input == null || fields.size() > 1;
            if (input != null) {
                Integer value = parsed(fields.get(typing));
                if (value == null) return true;
                edit(fields.get(typing).key(), Inscription.SET, value);
                select(selected);
            } else next = hasShiftDown() ? fields.size() - 1 : 0;
            if (key == GLFW.GLFW_KEY_TAB && advance) {
                int attempts = fields.size();
                while (choice(fields.get(next)) && --attempts > 0)
                    next = Math.floorMod(next + (hasShiftDown() ? -1 : 1), fields.size());
                if (!choice(fields.get(next))) startInput(layout(fields.size()), next, fields.get(next));
            }
        } else if (input != null) input.keyPressed(key, scan, mods);
        return true;
    }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, Component text, boolean enabled) {
        boolean hover = inside(mx, my, x, y, w, BUTTON_H);
        g.blitSprite(!enabled ? DISABLED : hover ? HOVER : BUTTON, x, y, w, BUTTON_H);
        g.drawCenteredString(font, text, x + w / 2, y + 5, enabled ? 0xffffff : 0xa0a0a0);
    }

    private void fit(GuiGraphics g, Component line, int x, int y, int w, int color) {
        if (font.width(line) <= w) g.drawString(font, line, x, y, color, false);
        else {
            var shortLine = Language.getInstance().getVisualOrder(font.substrByWidth(line, w - font.width("…")));
            g.drawString(font, shortLine, x, y, color, false);
            g.drawString(font, "…", x + font.width(shortLine), y, color, false);
        }
    }

    private void drawPicker(GuiGraphics g, Layout p, int mx, int my) {
        if (p.stacked) {
            int w = Math.max(imageWidth, PANEL_WIDTH);
            drawPanel(g, (width - w) / 2, p.gridY - 8, w, menu.rows * SLOT_SIZE + 14);
            for (int i = 0; i < menu.columns * menu.rows; i++) {
                int x = p.gridX + i % menu.columns * SLOT_SIZE, y = p.gridY + i / menu.columns * SLOT_SIZE;
                drawRuneSlot(g, i, x, y);
                if (i < menu.slotCapacity) g.renderItem(menu.getSlot(i).getItem(), x, y);
            }
        }
        int hover = editableSlot(mx, my, p.gridX, p.gridY);
        for (int i = 0; i < menu.slotCapacity; i++) {
            int x = p.gridX + i % menu.columns * SLOT_SIZE, y = p.gridY + i / menu.columns * SLOT_SIZE;
            if (i == selected) {
                g.renderOutline(x - 1, y - 1, 18, 18, 0xff782532);
                g.renderOutline(x, y, 16, 16, 0xffffd47c);
            } else if (i == hover) g.renderOutline(x - 1, y - 1, 18, 18, 0xffffffff);
        }
    }

    private void inspector(GuiGraphics g, Layout p, List<TrueNames.Field> fields, int mx, int my, float partial) {
        var rune = menu.getSlot(selected).getItem();
        var name = TrueNames.name(rune);
        int x = p.x, y = p.y;
        drawPicker(g, p, mx, my);
        drawPanel(g, x, y, PANEL_WIDTH, p.h);
        int cy = y + p.header() / 2;
        drawSlot(g, x + 9, cy - 8);
        g.renderItem(rune, x + 9, cy - 8);
        int pages = (availableFields().size() + 3) / 4;
        int labelWidth = pages > 1 ? 93 : PANEL_WIDTH - 60;
        if (pages > 1) {
            button(g, mx, my, x + 126, cy - 9, 15, Component.literal("<"), true);
            button(g, mx, my, x + 167, cy - 9, 15, Component.literal(">"), true);
            String count = (sheet + 1) + "/" + pages;
            g.drawString(font, count, x + 154 - font.width(count) / 2, cy - 4, TEXT_COLOR, false);
        }
        fit(g, rune.getHoverName(), x + 31, cy - 9, labelWidth, TEXT_COLOR);
        fit(g, filtered ? Component.translatable(OP + "modified") : Component.translatable(OP + "title", selected + 1), x + 31, cy + 3, labelWidth, 0x792638);
        button(g, mx, my, x + PANEL_WIDTH - 26, cy - 9, 18, Component.literal("×"), true);
        if (p.pitch >= 21) separator(g, x, y + BODY - 3);
        int hover = -1;
        for (int i = 0; i < fields.size(); i++) {
            var f = fields.get(i);
            int top = p.row(i);
            int v = f.value(name);
            boolean changed = v != f.initial();
            if (inside(mx, my, x + 6, top, PANEL_WIDTH - 12, BUTTON_H)) hover = i;
            fit(g, Component.translatable(OP + f.key()), x + 9, top + (p.pitch < 21 ? 5 : -1), MINUS - 11, TEXT_COLOR);
            if (p.pitch >= 21) fit(g, Component.translatable("editGamerule.default", display(f, f.initial())), x + 9, top + 10, MINUS - 11,
                    changed ? 0x792638 : 0x626262);
            button(g, mx, my, x + MINUS, top, 18, Component.literal("−"), v > f.min());
            if (typing == i) {
                input.setPosition(x + VALUE, top);
                input.setTextColor(parsed(f) == null ? 0xff7777 : 0xffffff);
                input.render(g, mx, my, partial);
            } else {
                int border = inside(mx, my, x + VALUE, top, 50, BUTTON_H) ? 0xffffffff : 0xff777777;
                g.fill(x + VALUE, top, x + VALUE + 50, top + BUTTON_H, border);
                g.fill(x + VALUE + 1, top + 1, x + VALUE + 49, top + BUTTON_H - 1, 0xff191919);
                g.drawCenteredString(font, display(f, v), x + VALUE + 25, top + 5, changed ? 0xffd47c : 0xffffff);
            }
            button(g, mx, my, x + PLUS, top, 18, Component.literal("+"), v < f.max());
            button(g, mx, my, x + RESET, top, 32, Component.translatable(OP + "reset"), changed);
        }
        if (p.pitch >= 21) separator(g, x, y + p.h - 25);
        if (inside(mx, my, x + 7, y + 4, PANEL_WIDTH - 36, p.header() - 6)
                && font.width(rune.getHoverName()) > labelWidth) {
            g.renderTooltip(font, rune.getHoverName(), mx, my);
        }
        int row = typing >= 0 ? typing : hover;
        Component hint = Component.translatable(OP + "hint");
        int color = TEXT_COLOR;
        if (row >= 0) {
            var f = fields.get(row);
            String range = f.format(f.min()) + " ~ " + f.format(f.max());
            hint = Component.literal(range + (typing >= 0 ? "    Enter  /  Esc" : "    Shift ×10"));
            if (p.pitch < 21 && typing < 0) {
                hint = Component.translatable("editGamerule.default", display(f, f.initial())).append("    " + range);
            }
            if (typing >= 0 && parsed(f) == null) {
                color = 0x990b19;
                hint = Component.literal("!  " + range + "    ±" + f.format(1) + "    Esc");
                g.renderOutline(input.getX(), input.getY(), input.getWidth(), BUTTON_H, 0xffb82c3a);
            }
        }
        if (input == null) {
            if (hasAltDown()) hint = Component.translatable(OP + "keys2");
            else if (copySlot == selected) hint = Component.translatable(OP + "copied");
            else if (inside(mx, my, x, y, PANEL_WIDTH, p.header())) hint = Component.translatable(OP + "options");
            else if (row < 0 && pages > 1) hint = Component.translatable(OP + "keys");
            else if (row >= 0 && choice(fields.get(row))) {
                var field = fields.get(row);
                hint = Component.translatable(OP + field.key()).append("  ·  ")
                        .append(Component.translatable("editGamerule.default", display(field, field.initial())));
            }
        }
        fit(g, hint, x + Math.max(7, (PANEL_WIDTH - font.width(hint)) / 2),
                y + p.h - (p.pitch < 21 ? 13 : 16), PANEL_WIDTH - 14, color);
    }

    private static void separator(GuiGraphics g, int x, int y) {
        g.fill(x + 7, y, x + PANEL_WIDTH - 7, y + 1, 0xff888888);
        g.fill(x + 7, y + 1, x + PANEL_WIDTH - 7, y + 2, 0xffffffff);
    }


    private static final String MODIFIERS = "tooltip.programmable_staff.active_modifiers";
    private List<ResourceLocation> previewSlots = List.of();
    private List<Component> modifierLines = List.of();
    private int previewIndex = -1;
    private int page;
    private int pages;

    public StaffEditScreen(StaffEditMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.imageWidth;
        imageHeight = menu.inventoryY + 82;
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var base = super.getTooltipFromContainerItem(stack);
        if (menu.embedded() && hoveredSlot!=null && hoveredSlot.index<menu.slotCapacity && !TrueNames.fields(stack).isEmpty()) {
            base=new ArrayList<>(base);
            base.add(1,Component.translatable(OP+"edit").withColor(0xffbb75));
        }
        if (hoveredSlot != null && menu.roll.fixed(hoveredSlot.index)) {
            base = new ArrayList<>(base);
            base.add(1, Component.translatable(KEY + "locked").withColor(0xFFCE62));
        }
        if (!hasShiftDown() || hoveredSlot == null || hoveredSlot.index >= menu.slotCapacity
                || !(stack.getItem() instanceof SpellRuneItem spell) || spell.isExperimental() || !spell.available()) {
            return base;
        }
        // Read the live grid, including empty slots. The staff stack may still be awaiting synchronisation.
        var slots = new ArrayList<ResourceLocation>(menu.slotCapacity);
        for (int i = 0; i < menu.slotCapacity; i++) {
            var id = ModItems.getRuneId(menu.getSlot(i).getItem().getItem());
            slots.add(id == null ? StaffData.EMPTY_SLOT : id);
        }
        if (previewIndex != hoveredSlot.index || !previewSlots.equals(slots)) {
            previewIndex = hoveredSlot.index;
            previewSlots = slots;
            modifierLines = describeModifiers(slots, previewIndex);
            page = 0;
        }
        if (modifierLines.isEmpty()) return base;
        var tooltip = new ArrayList<>(base);
        tooltip.add(Component.empty());
        int size = Math.clamp(height / 10 - base.size() - 9, 3, 8);
        pages = (modifierLines.size() + size - 1) / size;
        page = Math.min(page, pages - 1);
        var title = Component.translatable(MODIFIERS).withColor(0xA4ACBE);
        if (pages > 1) title.append("  ↕ " + (page + 1) + "/" + pages);
        tooltip.add(title);
        int start = page * size;
        tooltip.addAll(modifierLines.subList(start, Math.min(start + size, modifierLines.size())));
        return tooltip;
    }

    private List<Component> describeModifiers(List<ResourceLocation> slots, int index) {
        if (StaffCasting.hasZeta(slots)) {
            return List.of(Component.translatable(MODIFIERS + ".zeta").withColor(0xDFE4EE));
        }
        if (menu.stats.shuffleRunes()) {
            return slots.stream().anyMatch(id -> ModifierRuneItem.ruleOf(id) != null)
                    ? List.of(Component.translatable(MODIFIERS + ".shuffled").withColor(0xDFE4EE)) : List.of();
        }
        var shots = ProjectileModifiers.forSlot(slots, menu.castLimit, index);
        var result = new ArrayList<Component>();
        for (int n = 0; n < shots.size(); n++) {
            var counts = new LinkedHashMap<ModifierRuneItem, Integer>();
            for (var mod : shots.get(n)) counts.merge(mod, 1, Integer::sum);
            String prefix = shots.size() > 1 ? "#" + (n + 1) + "  " : "";
            if (shots.size() > 1 && counts.isEmpty()) result.add(Component.literal(prefix + "—").withColor(0xA4ACBE));
            counts.forEach((mod, count) -> {
                var line = Component.literal(prefix).append(Component.translatable(mod.getDescriptionId())).withColor(0x84DFD4);
                if (count > 1) line.append(" ×" + count);
                result.add(line);
            });
        }
        return result;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (selected >= 0) {
            if (dy != 0 && input == null) flip(dy < 0 ? 1 : -1);
            return true;
        }
        if (hasShiftDown() && pages > 1 && hoveredSlot != null && hoveredSlot.index == previewIndex
                && menu.getCarried().isEmpty() && dy != 0) {
            page = Math.clamp(page + (dy < 0 ? 1 : -1), 0, pages - 1);
            return true;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        drawPanel(graphics, 0, 0, imageWidth, imageHeight);

        drawSlot(graphics, STAFF_SLOT_X, STAFF_SLOT_Y);
        graphics.renderItem(menu.embedded()?OpusItems.STONE.toStack():menu.staff, STAFF_SLOT_X, STAFF_SLOT_Y);
        for (int index = 0; index < menu.rows * menu.columns; index++) {
            int x = StaffEditMenu.GRID_X + index % menu.columns * StaffEditMenu.PITCH;
            int y = StaffEditMenu.GRID_Y + index / menu.columns * StaffEditMenu.PITCH;
            drawRuneSlot(graphics, index, x, y);
        }
        for (int index = menu.slotCapacity; index < menu.slots.size(); index++) {
            var slot = menu.getSlot(index);
            drawSlot(graphics, slot.x, slot.y);
        }

        graphics.pose().popPose();
    }

    private void drawRuneSlot(GuiGraphics graphics, int index, int x, int y) {
        if (index < menu.slotCapacity) {
            drawSlot(graphics, x, y);
            if (menu.embedded() && !TrueNames.name(menu.getSlot(index).getItem()).isEmpty()) {
                graphics.fill(x,y,x+16,y+16,0xff682a3e);
                graphics.fill(x,y+15,x+16,y+16,0xffffbe6b);
            }
            if (menu.roll.fixed(index)) {
                graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xfff8c450);
                graphics.fill(x, y, x + 16, y + 16, 0xff674924);
            }
        } else {
            graphics.blitSprite(DISABLED_SLOT, x - 1, y - 1, SLOT_SIZE, SLOT_SIZE);
        }
    }

    private static void drawPanel(GuiGraphics graphics, int x, int y, int imageWidth, int imageHeight) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        int right = imageWidth - BORDER;
        int bottom = imageHeight - BORDER;
        int sourceRight = CONTAINER_WIDTH - BORDER;
        int sourceBottom = CONTAINER_HEIGHT - BORDER;
        graphics.fill(BORDER, BORDER, right, bottom, PANEL_COLOR);
        graphics.blit(CONTAINER, 0, 0, 0, 0, BORDER, BORDER);
        graphics.blit(CONTAINER, right, 0, sourceRight, 0, BORDER, BORDER);
        graphics.blit(CONTAINER, 0, bottom, 0, sourceBottom, BORDER, BORDER);
        graphics.blit(CONTAINER, right, bottom, sourceRight, sourceBottom, BORDER, BORDER);
        graphics.blit(CONTAINER, BORDER, 0, imageWidth - 2 * BORDER, BORDER, BORDER, 0, 1, BORDER, 256, 256);
        graphics.blit(CONTAINER, BORDER, bottom, imageWidth - 2 * BORDER, BORDER, BORDER, sourceBottom, 1, BORDER, 256, 256);
        graphics.blit(CONTAINER, 0, BORDER, BORDER, imageHeight - 2 * BORDER, 0, BORDER, BORDER, 1, 256, 256);
        graphics.blit(CONTAINER, right, BORDER, BORDER, imageHeight - 2 * BORDER, sourceRight, BORDER, BORDER, 1, 256, 256);
        graphics.pose().popPose();
    }

    private static void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.blit(CONTAINER, x - 1, y - 1, 7, 17, SLOT_SIZE, SLOT_SIZE);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = StaffEditMenu.GRID_X;
        int right = imageWidth - left;
        Component mode = Component.translatable(KEY + (menu.stats.shuffleRunes() ? "shuffle" : "ordered"));
        int modeX = right - font.width(mode);
        int headerY = STAFF_SLOT_Y + 4;
        label(graphics, mode, modeX, headerY);

        int nameX = STAFF_SLOT_X + 22;
        var staffName = Language.getInstance().getVisualOrder(font.substrByWidth(title, modeX - nameX - 5));
        graphics.drawString(font, staffName, nameX, headerY, TEXT_COLOR, false);

        int sequenceY = StaffEditMenu.GRID_Y - 11;
        label(graphics, Component.translatable(KEY + "sequence"), left, sequenceY);
        int fixed = menu.roll.count();
        var count = Component.translatable(KEY + "filled", menu.filled() - fixed, menu.slotCapacity - fixed);
        if (fixed > 0) count.append(Component.literal(" +" + fixed).withColor(0x855400));
        label(graphics, count, right - font.width(count), sequenceY);

        int statsY = StaffEditMenu.GRID_Y + menu.rows * StaffEditMenu.PITCH + 5;
        Component castLimit = Component.translatable(KEY + "limit", menu.castLimit);
        Component seconds = Component.translatable(KEY + "seconds", menu.baseCooldownSeconds);
        Component cooldown = Component.translatable(KEY + "cooldown", seconds);
        label(graphics, Component.translatable(KEY + "mana", menu.embedded()?"∞":menu.maxMana), left, statsY);
        label(graphics, castLimit, (imageWidth - font.width(castLimit)) / 2, statsY);
        label(graphics, cooldown, right - font.width(cooldown), statsY);
    }

    private void label(GuiGraphics graphics, Component text, int x, int y) {
        graphics.drawString(font, text, x, y, TEXT_COLOR, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        if (selected >= 0) {
            var fields = fields();
            if (!fields.isEmpty() && typing < fields.size()) {
                var panel = layout(fields.size());
                if (panel.stacked) renderTransparentBackground(graphics);
                else {
                    leftPos = panel.gridX - StaffEditMenu.GRID_X;
                    super.render(graphics, -1, -1, partial);
                }
                inspector(graphics, panel, fields, mouseX, mouseY, partial);
                return;
            }
            select(-1);
        }
        super.render(graphics, mouseX, mouseY, partial);
        if (menu.embedded() && onStaff(mouseX,mouseY)) {
            graphics.renderTooltip(font,Component.translatable(OP+"remove"),mouseX,mouseY);
            return;
        }
        pages = 0;
        if (!hasShiftDown() || hoveredSlot == null || hoveredSlot.index != previewIndex) page = 0;
        renderTooltip(graphics, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;

        int x = mouseX - leftPos - StaffEditMenu.GRID_X;
        int y = mouseY - topPos - StaffEditMenu.GRID_Y;
        int pitch = StaffEditMenu.PITCH;
        if (x < 0 || y < 0 || x >= menu.columns * pitch || y >= menu.rows * pitch
                || x % pitch >= 16 || y % pitch >= 16) return;
        int index = y / pitch * menu.columns + x / pitch;
        if (index >= menu.slotCapacity) {
            graphics.renderTooltip(font, Component.translatable(KEY + "locked"), mouseX, mouseY);
        }
    }
}

