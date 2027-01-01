package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class AnvilCostGameTests {
    private static int penalty(ItemStack stack) {
        return stack.getOrDefault(DataComponents.REPAIR_COST, 0);
    }

    private static ItemStack book(Player player, ResourceKey<Enchantment> enchantment, int level) {
        var key = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment);
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(key, level));
    }

    private static AnvilMenu anvil(Player player, ItemStack left, ItemStack right) {
        var menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
        menu.createResult();
        return menu;
    }

    private static ItemStack result(AnvilMenu menu) {
        return menu.getSlot(2).getItem().copy();
    }
    @GameTest(template = "survival_qa_room")
    public static void repeatedBooksChargeOnlyTheirOwnCost(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.giveExperienceLevels(30);
        var staff = new ItemStack(APPRENTICE_STAFF.get());
        for (int level = 1; level <= 5; level++) {
            var menu = anvil(player, staff, book(player, Enchantments.POWER, level));
            var slot = menu.getSlot(2);
            h.assertTrue(slot.mayPickup(player) && menu.getCost() == level, "Power book price " + level);
            int before = player.experienceLevel;
            staff = slot.remove(1);
            slot.onTake(player, staff);
            h.assertTrue(player.experienceLevel == before - level && penalty(staff) == 0
                    && menu.getSlot(1).getItem().isEmpty(), "Actual payment and next penalty " + level);
            h.assertTrue(((StaffItem) staff.getItem()).maxMana(staff) == 100 + level * 50, "Mana bonus " + level);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void oldStaffAndCombinedBook(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var book = book(player, Enchantments.UNBREAKING, 3);
        book.set(DataComponents.REPAIR_COST, 63);
        int checked = 0;
        for (var item : com.hkin.programmable_staff.item.ModItems.registeredStaffs().toList()) {
            var staff = new ItemStack(item);
            staff.set(DataComponents.REPAIR_COST, 127);
            var menu = anvil(player, staff, book);
            h.assertTrue(menu.getCost() == 3 && !result(menu).isEmpty() && penalty(result(menu)) == 0,
                    "Old anvil history still charged on " + item);
            h.assertTrue(penalty(menu.getSlot(0).getItem()) == 127 && penalty(menu.getSlot(1).getItem()) == 63,
                    "Preview changed inputs");
            checked++;
        }
        h.assertTrue(checked > 0, "Staff registry empty");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void repairsRenameAndRunes(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var staff = new ItemStack(APPRENTICE_STAFF.get());
        staff.set(DataComponents.REPAIR_COST, 63);
        staff.setDamageValue(40);
        var repair = anvil(player, staff, new ItemStack(Items.COPPER_INGOT));
        h.assertTrue(repair.getCost() == 1 && !result(repair).isEmpty() && result(repair).getDamageValue() == 0
                && penalty(result(repair)) == 0, "Material repair");
        var merge = anvil(player, staff, staff);
        h.assertTrue(merge.getCost() == 2 && !result(merge).isEmpty() && penalty(result(merge)) == 0, "Staff repair");
        var rename = anvil(player, staff, ItemStack.EMPTY);
        rename.setItemName("Willow");
        h.assertTrue(rename.getCost() == 1 && result(rename).getHoverName().getString().equals("Willow")
                && penalty(result(rename)) == 0, "Rename");
        var rune = anvil(player, staff, new ItemStack(RUNE_ICICLE.get()));
        h.assertTrue(rune.getCost() == 1 && penalty(result(rune)) == 0
                && result(rune).getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY)
                .runes().contains(RUNE_ICICLE.getId()), "Rune installation");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void ordinaryItemsKeepVanillaPenalty(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var bow = new ItemStack(Items.BOW);
        var power = book(player, Enchantments.POWER, 1);
        bow.set(DataComponents.REPAIR_COST, 7);
        power.set(DataComponents.REPAIR_COST, 3);
        var menu = anvil(player, bow, power);
        h.assertTrue(menu.getCost() == 11 && penalty(result(menu)) == 15, "Vanilla bow prior work");
        bow.set(DataComponents.REPAIR_COST, 63);
        h.assertTrue(result(anvil(player, bow, power)).isEmpty(), "Vanilla survival cap");
        var books = anvil(player, power, power);
        h.assertTrue(!result(books).isEmpty() && penalty(result(books)) == 7, "Book combining history");
        h.succeed();
    }
}
