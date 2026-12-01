package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.menu.StaffEditMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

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

    public StaffEditScreen(StaffEditMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.imageWidth;
        imageHeight = menu.inventoryY + 82;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        drawContainer(graphics);

        drawSlot(graphics, STAFF_SLOT_X, STAFF_SLOT_Y);
        graphics.renderItem(menu.staff, STAFF_SLOT_X, STAFF_SLOT_Y);
        for (int index = 0; index < menu.rows * menu.columns; index++) {
            int x = StaffEditMenu.GRID_X + index % menu.columns * StaffEditMenu.PITCH;
            int y = StaffEditMenu.GRID_Y + index / menu.columns * StaffEditMenu.PITCH;
            if (index < menu.slotCapacity) {
                drawSlot(graphics, x, y);
            } else {
                graphics.blitSprite(DISABLED_SLOT, x - 1, y - 1, SLOT_SIZE, SLOT_SIZE);
            }
        }
        for (int index = menu.slotCapacity; index < menu.slots.size(); index++) {
            var slot = menu.getSlot(index);
            drawSlot(graphics, slot.x, slot.y);
        }

        graphics.pose().popPose();
    }

    private void drawContainer(GuiGraphics graphics) {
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
        Component count = Component.translatable(KEY + "filled", menu.filled(), menu.slotCapacity);
        label(graphics, count, right - font.width(count), sequenceY);

        int statsY = StaffEditMenu.GRID_Y + menu.rows * StaffEditMenu.PITCH + 5;
        Component castLimit = Component.translatable(KEY + "limit", menu.stats.castLimit());
        Component seconds = Component.translatable(KEY + "seconds", menu.stats.cooldownSeconds());
        Component cooldown = Component.translatable(KEY + "cooldown", seconds);
        label(graphics, Component.translatable(KEY + "mana", menu.stats.maxMana()), left, statsY);
        label(graphics, castLimit, (imageWidth - font.width(castLimit)) / 2, statsY);
        label(graphics, cooldown, right - font.width(cooldown), statsY);
    }

    private void label(GuiGraphics graphics, Component text, int x, int y) {
        graphics.drawString(font, text, x, y, TEXT_COLOR, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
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

