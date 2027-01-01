package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.ContentFixtures;
import com.hkin.programmable_staff.spell.ManaTide;
import com.hkin.programmable_staff.spell.ModEffects;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.network.payload.AdvancedOpenScreenPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ManaTideGameTests {
    private static BlockPos setup(GameTestHelper h, Player p) {
        var table = h.absolutePos(new BlockPos(4, 12, 4));
        p.setNoGravity(true);
        p.setPos(Vec3.atCenterOf(table).add(0, 0, 1));
        var level = h.getLevel();
        level.setBlockAndUpdate(table, Blocks.ENCHANTING_TABLE.defaultBlockState());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz : List.of(-2, 2)) {
                level.setBlockAndUpdate(table.offset(dx, 0, dz), Blocks.BOOKSHELF.defaultBlockState());
            }
            level.setBlockAndUpdate(table.offset(dx, 1, -2), Blocks.BOOKSHELF.defaultBlockState());
        }
        return table;
    }

    private static int thirdCost(Player p, BlockPos table) {
        var menu = new EnchantmentMenu(9, p.getInventory(), ContainerLevelAccess.create(p.level(), table));
        menu.getSlot(0).set(new ItemStack(Items.BOOK));
        return menu.costs[2];
    }

    private static void tick(Player p, int ticks) {
        for (int i = 0; i < ticks; i++) {
            p.tickCount++;
            p.tick();
        }
    }

    @GameTest(template = "survival_qa_room")
    public static void vanillaPowerAndDistance(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var level = h.getLevel();
        var table = setup(h, p);
        var last = table.offset(0, 1, -2);
        level.setBlockAndUpdate(last, Blocks.AIR.defaultBlockState());
        h.assertTrue(thirdCost(p, table) < 30 && !ManaTide.canOpenEditor(p), "14 bookshelves");
        level.setBlockAndUpdate(last, Blocks.BOOKSHELF.defaultBlockState());
        var gap = table.offset(0, 1, -1);
        level.setBlockAndUpdate(gap, Blocks.STONE.defaultBlockState());
        h.assertTrue(thirdCost(p, table) < 30 && !ManaTide.canOpenEditor(p), "Blocked upper shelf");
        level.setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
        p.setPos(Vec3.atCenterOf(table).add(4.01, 0, 0));
        h.assertTrue(!ManaTide.canOpenEditor(p), "Outside range");
        p.setPos(Vec3.atCenterOf(table).add(4, 0, 0));
        h.assertTrue(p.experienceLevel == 0 && thirdCost(p, table) == 30 && ManaTide.canOpenEditor(p)
                && p.hasEffect(ModEffects.MANA_TIDE), "Real third offer, no XP required");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void passiveTideAndPortableDuration(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var table = setup(h, p);
        tick(p, 11);
        h.assertTrue(p.hasEffect(ModEffects.MANA_TIDE), "automatic grant");
        tick(p, 37);
        h.assertTrue(p.hasEffect(ModEffects.MANA_TIDE), "stays active");
        p.setPos(p.position().add(0, 7, 0));
        tick(p, 21);
        h.assertTrue(!p.hasEffect(ModEffects.MANA_TIDE), "expires away from table");
        p.setPos(Vec3.atCenterOf(table).add(1, 0, 0));
        tick(p, 11);
        var bottle = new ItemStack(ModItems.MANA_BOTTLE.get());
        var empty = bottle.finishUsingItem(h.getLevel(), p);
        h.assertTrue(empty.is(Items.GLASS_BOTTLE) && p.getEffect(ModEffects.MANA_TIDE).getDuration() == 1200,
                "drink overrides aura");
        tick(p, 20);
        h.getLevel().setBlockAndUpdate(table, Blocks.AIR.defaultBlockState());
        tick(p, 30);
        h.assertTrue(p.getEffect(ModEffects.MANA_TIDE).getDuration() == 1150, "aura never shortens drink");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void bothHandsAndRevocation(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        // Embedded GameTest clients skip the NeoForge channel negotiation.
        ChannelAttributes.getOrCreateAdHocChannels(p.connection.getConnection()).add(AdvancedOpenScreenPayload.TYPE.id());
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(h.absoluteVec(new Vec3(4, 6, 4)));
        p.setShiftKeyDown(true);
        for (var hand : InteractionHand.values()) {
            var staff = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
            p.setItemInHand(hand, staff);
            h.assertTrue(staff.use(h.getLevel(), p, hand).getResult() == InteractionResult.FAIL
                    && p.containerMenu == p.inventoryMenu && !p.isUsingItem(), "locked " + hand);
            p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE, 20));
            staff.use(h.getLevel(), p, hand);
            h.assertTrue(p.containerMenu instanceof StaffEditMenu && p.containerMenu.stillValid(p), "open " + hand);
            var menu = (StaffEditMenu) p.containerMenu;
            menu.setCarried(new ItemStack(ContentFixtures.SPELL_RUNE.get()));
            menu.clicked(0, 0, ClickType.PICKUP, p);
            h.assertTrue(staff.get(ModDataComponents.STAFF_DATA.get()).filledRuneCount() == 1, "save " + hand);
            p.removeEffect(ModEffects.MANA_TIDE);
            menu.clicked(0, 0, ClickType.PICKUP, p);
            h.assertTrue(!menu.stillValid(p) && menu.quickMoveStack(p, 0).isEmpty()
                    && menu.getSlot(0).hasItem() && menu.getCarried().isEmpty(), "blocked after loss " + hand);
            p.doTick();
            h.assertTrue(p.containerMenu == p.inventoryMenu, "server closes invalid menu " + hand);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void statusRuneCraftingGrid(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        var raw = CraftingInput.of(2, 1, List.of(new ItemStack(Items.QUARTZ), new ItemStack(Items.AMETHYST_SHARD)));
        var blank = recipes.getRecipeFor(RecipeType.CRAFTING, raw, level).orElseThrow().value().assemble(raw, level.registryAccess());
        h.assertTrue(blank.is(ModItems.BLANK_RUNE.get()) && blank.getCount() == 1 && !ModItems.isRuneItem(blank.getItem())
                && ModItems.creativeItems().anyMatch(blank::is), "one blank, crafting material only");
        var bottle = new ItemStack(ModItems.MANA_BOTTLE.get());
        var spark = new ItemStack(ContentFixtures.SPELL_RUNE.get());
        var old = CraftingInput.of(2, 1, List.of(bottle, spark));
        h.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, old, level).isEmpty(), "reject old shortcut");
        var grid = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 4 ? blank : i % 2 == 0 ? new ItemStack(Items.DRAGON_BREATH) : bottle.copy());
        }
        var input = CraftingInput.of(3, 3, List.copyOf(grid));
        var recipe = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
        var result = recipe.assemble(input, level.registryAccess());
        h.assertTrue(result.is(ModItems.ref("rune_effect_mana_tide").get()) && result.getCount() == 1, "one tide rune");
        var remaining = recipe.getRemainingItems(input);
        for (int i = 0; i < 9; i++) {
            var rest = remaining.get(i);
            h.assertTrue(i == 4 ? rest.isEmpty() : rest.is(Items.GLASS_BOTTLE) && rest.getCount() == 1, "return glass " + i);
            var saved = grid.set(i, ItemStack.EMPTY);
            h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, List.copyOf(grid)), level), "requires slot " + i);
            grid.set(i, saved);
        }
        java.util.Collections.swap(grid, 0, 1);
        h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, List.copyOf(grid)), level), "corner and edge swapped");
        java.util.Collections.swap(grid, 0, 1);
        grid.set(4, spark);
        h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, List.copyOf(grid)), level), "center requires blank");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void craftDrinkAndApplyRune(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var mix = CraftingInput.of(3, 1, List.of(new ItemStack(Items.GLASS_BOTTLE),
                new ItemStack(Items.AMETHYST_SHARD), new ItemStack(Items.LAPIS_LAZULI)));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, mix, level).orElseThrow().value();
        var bottle = recipe.assemble(mix, level.registryAccess());
        h.assertTrue(bottle.is(ModItems.MANA_BOTTLE.get()) && bottle.getUseAnimation() == UseAnim.DRINK
                && ModItems.creativeItems().anyMatch(bottle::is), "bottle recipe and tab");
        var rune = ModItems.ref("rune_effect_mana_tide");
        StaffCasting.applyHitEffects(new StaffData(100, 0, 0, 0, List.of(rune.getId())), p, 0);
        h.assertTrue(p.getEffect(ModEffects.MANA_TIDE).getDuration() == 1200 && ManaTide.canOpenEditor(p), "hit effect");
        var stack = bottle.copyWithCount(2).finishUsingItem(level, p);
        h.assertTrue(stack.getCount() == 1 && p.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "stack returns glass");
        var creative = h.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(creative.getAbilities());
        h.assertTrue(bottle.finishUsingItem(level, creative).is(ModItems.MANA_BOTTLE.get())
                && creative.getInventory().countItem(Items.GLASS_BOTTLE) == 0 && creative.hasEffect(ModEffects.MANA_TIDE),
                "creative drink");
        h.succeed();
    }
}
