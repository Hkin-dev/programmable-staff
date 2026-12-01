package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class SurvivalGameTests {
    @GameTest(template = "survival_qa_room")
    public static void starterAndHiddenRoutes(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        var starter = CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.IRON_INGOT),
                ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
                new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY));
        var starterRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, starter, level).orElseThrow().value();
        helper.assertTrue(starterRecipe.assemble(starter, level.registryAccess()).is(ModItems.APPRENTICE_STAFF.get()), "Starter recipe");
        var spark = CraftingInput.of(2, 1, List.of(new ItemStack(Items.LAPIS_LAZULI), new ItemStack(Items.REDSTONE)));
        var sparkRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, spark, level).orElseThrow().value();
        var sparkOutput = sparkRecipe.assemble(spark, level.registryAccess());
        helper.assertTrue(sparkOutput.is(ModItems.SPELL_RUNE.get()) && sparkOutput.getCount() == 3, "Spark recipe");
        var collision = CraftingInput.of(2, 1, List.of(sparkOutput.copyWithCount(1), new ItemStack(Items.FLINT)));
        var hitRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, collision, level).orElseThrow().value();
        helper.assertTrue(hitRecipe.assemble(collision, level.registryAccess()).is(ModItems.RUNE_SPARK_COLLISION.get()), "Collision recipe");
        helper.assertTrue(ModItems.CREATIVE_ITEMS.stream().filter(x -> x.get() instanceof StaffItem).count() == 4, "Four visible staffs");
        for (var holder : ModItems.NUMBERED_STAFFS) {
            helper.assertTrue(recipes.byKey(holder.getId()).isEmpty(), "Hidden material staff has no recipe");
        }
        for (var holder : List.of(ModItems.GALE_STAFF, ModItems.WEAVER_STAFF, ModItems.SIEGE_STAFF,
                ModItems.CONDUIT_STAFF, ModItems.CHAOS_STAFF, ModItems.TEST_STAFF)) {
            helper.assertTrue(recipes.byKey(holder.getId()).isEmpty(), "Hidden specialty staff has no recipe");
        }
        int summons = 0;
        for (int index = 0; index < ModItems.SPAWN_RUNES.size(); index++) {
            if (!ModItems.isAvailableSpawnRune(ModItems.SPAWN_RUNE_DEFS.get(index).entityKey())) continue;
            helper.assertTrue(recipes.byKey(ModItems.SPAWN_RUNES.get(index).getId()).isPresent(), "Summon recipe missing");
            summons++;
        }
        helper.assertTrue(summons == 80, "Summon recipe coverage");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void smithingPreservesProgram(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var staff = new ItemStack(ModItems.APPRENTICE_STAFF.get());
        staff.setDamageValue(125);
        staff.set(DataComponents.CUSTOM_NAME, Component.literal("Legacy Staff"));
        StaffData saved = new StaffData(33, 15, 200,
                0, List.of(ModItems.SPELL_RUNE.getId(), StaffData.EMPTY_SLOT, ModItems.RUNE_SPARK_COLLISION.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), saved);
        var smith = new SmithingMenu(1, player.getInventory());
        smith.getSlot(1).set(staff);
        smith.getSlot(2).set(new ItemStack(Items.AMETHYST_SHARD));
        helper.assertTrue(!smith.getSlot(3).hasItem(), "Template is required");
        smith.getSlot(0).set(new ItemStack(ModItems.SLOT_UPGRADE.get()));
        ItemStack once = smith.getSlot(3).getItem().copy();
        helper.assertTrue(once.is(ModItems.APPRENTICE_STAFF.get()), "First smithing result");
        helper.assertTrue(((StaffItem) once.getItem()).slotCapacity(once) == 5 && once.getDamageValue() == 125, "First expansion");
        smith.getSlot(1).set(once);
        helper.assertTrue(!smith.getSlot(3).hasItem(), "First expansion cannot repeat");
        smith.getSlot(2).set(new ItemStack(Items.DIAMOND));
        ItemStack twice = smith.getSlot(3).getItem().copy();
        helper.assertTrue(((StaffItem) twice.getItem()).slotCapacity(twice) == 6, "Second expansion");
        var edit = new StaffEditMenu(2, player.getInventory(), twice, 0);
        helper.assertTrue(edit.slotCapacity == 6 && !edit.getSlot(1).hasItem(), "Editor capacity or empty slot lost");
        edit.getSlot(5).set(new ItemStack(ModItems.RUNE_SPEED_BOOST.get()));
        helper.assertTrue(twice.get(ModDataComponents.STAFF_DATA.get()).runes().get(5).equals(ModItems.RUNE_SPEED_BOOST.getId()),
                "Expanded slot did not save");
        smith.getSlot(1).set(twice);
        helper.assertTrue(!smith.getSlot(3).hasItem(), "Second expansion cannot repeat");
        smith.getSlot(2).set(new ItemStack(Items.GOLD_INGOT));
        ItemStack sorcerer = smith.getSlot(3).getItem().copy();
        helper.assertTrue(sorcerer.is(ModItems.SORCERER_STAFF.get()), "Sorcerer upgrade");
        helper.assertTrue(sorcerer.getHoverName().getString().equals("Legacy Staff") && sorcerer.getDamageValue() == 175, "Name or wear");
        StaffData after = sorcerer.get(ModDataComponents.STAFF_DATA.get());
        helper.assertTrue(after.cooldownUntilTick() == 200 && after.mana() == 33 && after.upgradeCount() == 2
                && after.runes().equals(twice.get(ModDataComponents.STAFF_DATA.get()).runes()), "Program or state lost");
        smith.getSlot(1).set(sorcerer);
        smith.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
        ItemStack expert = smith.getSlot(3).getItem().copy();
        helper.assertTrue(expert.is(ModItems.EXPERT_STAFF.get()), "Expert upgrade");
        smith.getSlot(1).set(expert);
        smith.getSlot(2).set(new ItemStack(Items.NETHER_STAR));
        ItemStack master = smith.getSlot(3).getItem().copy();
        helper.assertTrue(master.is(ModItems.MASTER_STAFF.get()) && after.runes().equals(master.get(ModDataComponents.STAFF_DATA.get()).runes()),
                "Master upgrade lost program");
        smith.getSlot(3).onTake(player, master);
        helper.assertTrue(!smith.getSlot(0).hasItem() && !smith.getSlot(1).hasItem()
                && !smith.getSlot(2).hasItem(), "Smithing inputs must be consumed");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room", timeoutTicks = 350)
    public static void summonChargesAndExpires(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var center = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        player.moveTo(center.x - 2, center.y, center.z, 0, 0);
        player.setNoGravity(true);
        var reserve = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_spawn_zombie")), 2);
        player.getInventory().setItem(0, reserve);
        for (int i = 0; i < 3; i++) SurvivalSummons.summon(level, player.getUUID(), "zombie", center);
        helper.assertTrue(reserve.isEmpty(), "Charges must be spent once per successful summon");
        var area = new AABB(center, center).inflate(3);
        helper.assertTrue(level.getEntities((Entity) null, area, SurvivalSummons::isProjection).size() == 2, "Unfunded summons or missing projections");
        var bossReserve = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_spawn_ender_dragon")));
        player.getInventory().setItem(1, bossReserve);
        SurvivalSummons.summon(level, player.getUUID(), "ender_dragon", center);
        helper.assertTrue(bossReserve.getCount() == 1, "Boss ritual must respect advancement");
        helper.runAfterDelay(310, () -> {
            helper.assertTrue(level.getEntities((Entity) null, area, SurvivalSummons::isProjection).isEmpty(), "Projection leaked");
            helper.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void exhaustedStaffSurvivesCast(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var item = (StaffItem) ModItems.APPRENTICE_STAFF.get();
        var stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - 2);
        var data = new StaffData(100, 0, 0, 0, List.of(ModItems.SPELL_RUNE.getId()));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        StaffCasting.performCast(level, player, InteractionHand.MAIN_HAND, stack, data, data.runes(), 100, 1);
        helper.assertTrue(stack.getCount() == 1 && StaffItem.isExhausted(stack), "Staff broke");
        helper.assertTrue(item.use(level, player, InteractionHand.MAIN_HAND).getResult() == net.minecraft.world.InteractionResult.FAIL, "Exhausted staff cast");
        helper.assertTrue(item.isValidRepairItem(stack, new ItemStack(Items.COPPER_INGOT)), "Repair material");
        helper.succeed();
    }
}

