package com.hkin.programmable_staff.menu;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

public final class StaffEditMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ProgrammableStaff.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<StaffEditMenu>> TYPE =
            MENUS.register("staff_editor", () -> IMenuTypeExtension.create(StaffEditMenu::fromNetwork));

    public static final int GRID_X = 8;
    public static final int GRID_Y = 42;
    private static final int INVENTORY_COLUMNS = 9;
    public static final int PITCH = 18;
    public final ItemStack staff;
    public final StaffItem.StaffStats stats;
    public final int slotCapacity;
    public final int columns;
    public final int rows;
    public final int imageWidth;
    public final int inventoryX;
    public final int inventoryY;
    private final SimpleContainer runes;
    private final int staffIndex;

    private static StaffEditMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new StaffEditMenu(id, inv, ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt());
    }

    public StaffEditMenu(int id, Inventory inv, ItemStack staff, int staffIndex) {
        super(TYPE.get(), id);
        this.staff = staff;
        this.staffIndex = staffIndex;
        StaffItem staffItem = (StaffItem) staff.getItem();
        this.stats = staffItem.stats();
        this.slotCapacity = staffItem.slotCapacity(staff);
        this.columns = slotCapacity > 45 ? 13 : 9;
        this.rows = (slotCapacity + columns - 1) / columns;
        this.imageWidth = columns * PITCH + GRID_X * 2 - 2;
        this.inventoryX = GRID_X + (columns - INVENTORY_COLUMNS) * PITCH / 2;
        this.inventoryY = GRID_Y + rows * PITCH + 26;
        this.runes = new SimpleContainer(slotCapacity);
        StaffData data = staff.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        for (int i = 0; i < slotCapacity; i++) {
            if (i < data.runes().size()) {
                Item item = BuiltInRegistries.ITEM.get(data.runes().get(i));
                if (ModItems.isRuneItem(item)) runes.setItem(i, new ItemStack(item));
            }
            addSlot(new RuneSlot(runes, i, GRID_X + (i % columns) * PITCH, GRID_Y + (i / columns) * PITCH));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addInventorySlot(inv, 9 + row * 9 + col, col, inventoryY + row * PITCH);
            }
        }
        for (int col = 0; col < 9; col++) addInventorySlot(inv, col, col, inventoryY + 58);
        if (!inv.player.level().isClientSide()) runes.addListener(container -> saveRunes());
    }

    private void addInventorySlot(Inventory inv, int index, int col, int y) {
        int x = inventoryX + col * PITCH;
        if (index == staffIndex) {
            addSlot(new Slot(inv, index, x, y) {
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        } else {
            addSlot(new Slot(inv, index, x, y));
        }
    }

    public int filled() {
        int count = 0;
        for (int i = 0; i < runes.getContainerSize(); i++) {
            if (!runes.getItem(i).isEmpty()) count++;
        }
        return count;
    }

    private void saveRunes() {
        List<ResourceLocation> ids = new ArrayList<>(slotCapacity);
        for (int i = 0; i < slotCapacity; i++) {
            ResourceLocation id = ModItems.getRuneId(runes.getItem(i).getItem());
            ids.add(id == null ? StaffData.EMPTY_SLOT : id);
        }
        StaffData current = staff.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        staff.set(ModDataComponents.STAFF_DATA.get(), new StaffData(current.mana(), current.lastRegenTick(),
                current.cooldownUntilTick(), current.upgradeCount(), List.copyOf(ids)));
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().isClientSide() || player.getInventory().getItem(staffIndex) == staff;
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        // A number key or offhand swap could otherwise move the staff out from under its editor.
        if (type == ClickType.SWAP && button == staffIndex) return;
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot source = slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem();
        ItemStack before = stack.copy();
        int end = slotCapacity;
        boolean moved = index < end ? moveItemStackTo(stack, end, slots.size(), true)
                : ModItems.isRuneItem(stack.getItem()) && moveItemStackTo(stack, 0, end, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, stack);
        return before;
    }

    private static final class RuneSlot extends Slot {
        RuneSlot(SimpleContainer runes, int index, int x, int y) { super(runes, index, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return ModItems.isRuneItem(stack.getItem()); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public int getMaxStackSize(ItemStack stack) { return 1; }
    }
}
