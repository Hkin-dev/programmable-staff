package com.hkin.programmable_staff.menu;

import com.hkin.programmable_staff.event.StaffProgress;
import com.hkin.programmable_staff.network.Inscription;
import net.minecraft.nbt.CompoundTag;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.ModEffects;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.spell.TrueNames;
import com.hkin.programmable_staff.alchemy.OpusStep;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.StaffEnchantments;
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
    public final int maxMana;
    public final int castLimit;
    public final String baseCooldownSeconds;
    public final int slotCapacity;
    public final Exploration roll;
    public final int columns;
    public final int rows;
    public final int imageWidth;
    public final int inventoryX;
    public final int inventoryY;
    private final SimpleContainer runes;
    private final int staffIndex;
    private final net.minecraft.world.inventory.DataSlot embedded = net.minecraft.world.inventory.DataSlot.standalone();
    public boolean embedded() { return embedded.get()!=0; }

    private record Undo(int slot, Item item, CompoundTag before, CompoundTag after) {}
    private Undo undo;

    public boolean inscribe(Player player, Inscription p) {
        if (player.containerMenu != this || p.menu() != containerId || !stillValid(player)
                || player.level().isClientSide() || !TrueNames.active(staff) || !getCarried().isEmpty()
                || p.slot() < 0 || p.slot() >= slotCapacity) return false;
        var rune = runes.getItem(p.slot()).copy();
        var fields = TrueNames.fields(rune);
        if (fields.isEmpty() || !p.rune().equals(ModItems.getRuneId(rune.getItem()))) return false;
        var before = TrueNames.name(rune);
        switch (p.action()) {
            case Inscription.RESET -> TrueNames.setName(rune, new CompoundTag());
            case Inscription.UNDO -> {
                if (undo == null || undo.slot != p.slot() || undo.item != rune.getItem()
                        || !before.equals(undo.after)) return false;
                TrueNames.setName(rune, undo.before);
            }
            case Inscription.COPY -> {
                if (p.value() < 0 || p.value() >= slotCapacity || p.slot() == p.value()) return false;
                var other = runes.getItem(p.value());
                if (!other.is(rune.getItem())) return false;
                TrueNames.setName(rune, TrueNames.name(other));
            }
            default -> {
                int row = 0;
                while (row < fields.size() && !fields.get(row).key().equals(p.key())) row++;
                if (row == fields.size()) return false;
                boolean ok = p.action() == Inscription.SET ? TrueNames.input(rune, row, p.value())
                        : TrueNames.edit(rune, row, p.action());
                if (!ok) return false;
            }
        }
        var after = TrueNames.name(rune);
        if (before.equals(after)) return true;
        runes.setItem(p.slot(), rune);
        undo = new Undo(p.slot(), rune.getItem(), before, after);
        if (!after.isEmpty() && p.action() != Inscription.UNDO) OpusStep.TRUE_NAME.award(player);
        broadcastChanges();
        return true;
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player) || player.level().isClientSide() || id<0) return false;
        undo = null;
        if (id==0) {
            boolean previouslyEmbedded = TrueNames.active(staff);
            setCarried(TrueNames.socket(player,staff,getCarried()));
            if (!previouslyEmbedded && TrueNames.active(staff)) OpusStep.SOCKET.award(player);
            embedded.set(TrueNames.active(staff)?1:0);
        } else {
            if (!TrueNames.active(staff) || !getCarried().isEmpty()) return false;
            boolean absolute=id>=1_000_000;
            int slot=absolute?(id-1_000_000)/800_000:(id-1)/32, command=(id-1)%32;
            if (slot>=slotCapacity) return false;
            var rune=runes.getItem(slot).copy();
            var before = TrueNames.name(rune);
            if (absolute) {
                int row=(id-1_000_000)/200_000%4, value=(id-1_000_000)%200_000-80_000;
                if (!TrueNames.input(rune,row,value)) return false;
            } else if (!TrueNames.edit(rune,command/5,command%5)) return false;
            runes.setItem(slot,rune);
            var after = TrueNames.name(rune);
            if (!after.isEmpty() && !after.equals(before)) OpusStep.TRUE_NAME.award(player);
        }
        broadcastChanges();
        return true;
    }

    private static StaffEditMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        return new StaffEditMenu(id, inv, ItemStack.STREAM_CODEC.decode(buf), buf.readVarInt());
    }

    public StaffEditMenu(int id, Inventory inv, ItemStack staff, int staffIndex) {
        super(TYPE.get(), id);
        this.staff = staff;
        this.staffIndex = staffIndex;
        embedded.set(TrueNames.active(staff)?1:0);
        addDataSlot(embedded);
        StaffItem staffItem = (StaffItem) staff.getItem();
        this.stats = staffItem.stats();
        this.maxMana = staffItem.maxMana(staff);
        this.baseCooldownSeconds = staffItem.baseCooldownSeconds(staff);
        this.castLimit = StaffEnchantments.castLimit(staff, stats.castLimit());
        this.roll = Exploration.of(staff);
        this.slotCapacity = staffItem.slotCapacity(staff);
        this.columns = slotCapacity > 45 ? 13 : 9;
        this.rows = (slotCapacity + columns - 1) / columns;
        this.imageWidth = columns * PITCH + GRID_X * 2 - 2;
        this.inventoryX = GRID_X + (columns - INVENTORY_COLUMNS) * PITCH / 2;
        this.inventoryY = GRID_Y + rows * PITCH + 26;
        this.runes = new SimpleContainer(slotCapacity);
        StaffData data = staff.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        var names = TrueNames.slots(staff);
        for (int i = 0; i < slotCapacity; i++) {
            if (i < data.runes().size()) {
                Item item = BuiltInRegistries.ITEM.get(data.runes().get(i));
                if (ModItems.isRuneItem(item)) {
                    var rune = new ItemStack(item);
                    if (names.contains(""+i)) TrueNames.setName(rune,names.getCompound(""+i));
                    runes.setItem(i,rune);
                }
            }
            addSlot(new RuneSlot(runes, i, roll.fixed(i), GRID_X + (i % columns) * PITCH, GRID_Y + (i / columns) * PITCH));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addInventorySlot(inv, 9 + row * 9 + col, col, inventoryY + row * PITCH);
            }
        }
        for (int col = 0; col < 9; col++) addInventorySlot(inv, col, col, inventoryY + 58);
        if (!inv.player.level().isClientSide()) runes.addListener(container -> saveRunes(inv.player));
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

    private void saveRunes(Player player) {
        StaffData current = staff.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        List<ResourceLocation> ids = new ArrayList<>(slotCapacity);
        var edits = new net.minecraft.nbt.CompoundTag();
        for (int i = 0; i < slotCapacity; i++) {
            var name = TrueNames.name(runes.getItem(i));
            if (!name.isEmpty()) edits.put(""+i,name);
            ResourceLocation id = ModItems.getRuneId(runes.getItem(i).getItem());
            ids.add(roll.fixed(i) && i < current.runes().size() ? current.runes().get(i)
                    : id == null ? StaffData.EMPTY_SLOT : id);
        }
        TrueNames.save(staff,edits);
        staff.set(ModDataComponents.STAFF_DATA.get(), new StaffData(current.mana(), current.lastRegenTick(),
                current.cooldownUntilTick(), current.upgradeCount(), List.copyOf(ids)));
        for (int i = 0; i < ids.size(); i++) {
            if (!roll.fixed(i) && !StaffData.isEmptySlot(ids.get(i))
                    && (i >= current.runes().size() || !ids.get(i).equals(current.runes().get(i)))) {
                if (player.hasEffect(ModEffects.MANA_TIDE)) StaffProgress.give(player,"install");
                break;
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().isClientSide() || (player.hasEffect(ModEffects.MANA_TIDE)
                && player.getInventory().getItem(staffIndex) == staff);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (!stillValid(player) || roll.fixed(slotId)) return;
        // A number key or offhand swap could otherwise move the staff out from under its editor.
        if (type == ClickType.SWAP && button == staffIndex) return;
        undo = null;
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player)) return ItemStack.EMPTY;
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
        private final boolean fixed;
        RuneSlot(SimpleContainer runes, int index, boolean fixed, int x, int y) {
            super(runes, index, x, y);
            this.fixed = fixed;
        }
        @Override public boolean mayPickup(Player player) { return !fixed; }
        @Override public boolean mayPlace(ItemStack stack) { return !fixed && ModItems.isRuneItem(stack.getItem()); }
        @Override public int getMaxStackSize() { return 1; }
        @Override public int getMaxStackSize(ItemStack stack) { return 1; }
    }
}
