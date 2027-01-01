package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import com.hkin.programmable_staff.item.SpellRuneItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class RuneRegistryGameTests {
    @GameTest(template = "survival_qa_room")
    public static void toolRuneInteractionsMatchTheirDescriptions(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var pos = h.absolutePos(new BlockPos(2, 1, 2));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        record Use(String kind, Block before, Block after) {}
        for (var use : List.of(new Use("axe", Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG),
                new Use("axe", Blocks.WAXED_COPPER_BLOCK, Blocks.COPPER_BLOCK),
                new Use("axe", Blocks.EXPOSED_COPPER, Blocks.COPPER_BLOCK),
                new Use("shovel", Blocks.DIRT, Blocks.DIRT_PATH),
                new Use("hoe", Blocks.DIRT, Blocks.FARMLAND))) {
            var staff = ModItems.ref("master_staff").get().getDefaultInstance();
            var rune = ModItems.ref("rune_tool_" + use.kind() + "_diamond").getId();
            staff.set(ModDataComponents.STAFF_DATA.get(), new StaffData(100, 0, 0, 0, List.of(rune)));
            player.setItemInHand(InteractionHand.MAIN_HAND, staff);
            level.setBlockAndUpdate(pos, use.before().defaultBlockState());
            for (boolean sneak : new boolean[]{false, true}) {
                player.setShiftKeyDown(sneak);
                var event = new LeftClickBlock(player, pos, Direction.UP, LeftClickBlock.Action.START);
                NeoForge.EVENT_BUS.post(event);
                h.assertTrue(event.isCanceled() == sneak && level.getBlockState(pos).is(sneak ? use.after() : use.before()),
                        "Tool interaction " + use + ", sneaking=" + sneak + ", got " + level.getBlockState(pos));
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void runeRecipeBasesAndUniqueOutputs(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        int checked = 0;
        for (var holder : recipes) {
            var recipe = holder.value();
            var stack = recipe.getResultItem(level.registryAccess());
            if (!(stack.getItem() instanceof RuneItem rune)) continue;
            var spec = rune.recipe();
            var grid = new java.util.ArrayList<ItemStack>();
            for (var ingredient : recipe.getIngredients()) {
                grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copyWithCount(1));
            }
            while (grid.size() < 9) grid.add(ItemStack.EMPTY);
            var base = switch (spec.shape()) {
                case DERIVED -> spec.ingredients().getFirst();
                case RING -> spec.ingredients().size() >= 3 ? spec.ingredients().get(2) : ModItems.BLANK_RUNE.get();
                case BASE, STATUS -> ModItems.BLANK_RUNE.get();
                default -> throw new AssertionError("Unexpected recipe " + holder.id());
            };
            var key = base.asItem();
            boolean shaped = recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe;
            h.assertTrue(shaped ? grid.get(4).is(key) : grid.stream().anyMatch(s -> s.is(key)),
                    "Wrong rune base " + holder.id());
            if (rune instanceof ModifierRuneItem) {
                h.assertTrue(shaped && grid.stream().noneMatch(ItemStack::isEmpty) && stack.getCount() == 1,
                        "Modifier must fill nine slots and yield one rune " + holder.id());
            }
            var input = CraftingInput.of(3, 3, grid);
            h.assertTrue(recipe.matches(input, level) && recipes.stream().filter(r -> r.value().matches(input, level)).count() == 1,
                    "Missing or ambiguous recipe " + holder.id());
            checked++;
        }
        h.assertTrue(checked == ModItems.registeredRunes().filter(r -> r.recipe().craftable()).count(), "Recipe coverage");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void toolRunesUseOneToolInTopCenter(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        int checked = 0;
        for (var rune : ModItems.registeredRunes().toList()) {
            if (!(rune instanceof ToolRuneItem tool)) continue;
            var vanilla = tool.referenceStack();
            var blank = new ItemStack(ModItems.BLANK_RUNE.get());
            var old = CraftingInput.of(2, 1, List.of(blank.copy(), vanilla.copy()));
            h.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, old, level).isEmpty(), "Old tool recipe " + rune);
            var gem = Items.AMETHYST_SHARD;
            var blue = Items.LAPIS_LAZULI;
            var grid = new java.util.ArrayList<>(List.of(new ItemStack(gem), vanilla, new ItemStack(gem),
                    new ItemStack(blue), blank, new ItemStack(blue),
                    new ItemStack(gem), new ItemStack(blue), new ItemStack(gem)));
            var input = CraftingInput.of(3, 3, grid);
            var recipe = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
            var result = recipe.assemble(input, level.registryAccess());
            h.assertTrue(result.is(tool) && result.getCount() == 1
                    && recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty), "Tool result " + rune);
            java.util.Collections.swap(grid, 1, 7);
            h.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, grid), level).isEmpty(),
                    "Accepted upside-down tool " + rune);
            java.util.Collections.swap(grid, 1, 7);
            for (int slot = 0; slot < grid.size(); slot++) {
                var saved = grid.set(slot, ItemStack.EMPTY);
                h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, grid), level), "Missing slot " + slot + " for " + rune);
                grid.set(slot, saved);
            }
            checked++;
        }
        h.assertTrue(checked > 0, "No tool runes registered");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void upgradeMaterialsFollowChainDepth(GameTestHelper h) {
        var level = h.getLevel();
        var steps = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.NETHERITE_SCRAP);
        int checked = 0;
        for (var rune : ModItems.registeredRunes().toList()) {
            if (!(rune instanceof ModifierRuneItem)) continue;
            var parts = rune.recipe().ingredients();
            if (parts.size() < 3 || !(parts.get(2).asItem() instanceof ModifierRuneItem previous)) continue;
            int step = 0;
            var parent = previous;
            while (parent.recipe().ingredients().size() >= 3
                    && parent.recipe().ingredients().get(2).asItem() instanceof ModifierRuneItem next) {
                parent = next;
                step++;
                h.assertTrue(step < steps.size(), "Invalid upgrade chain " + rune);
            }
            var gem = Items.AMETHYST_SHARD;
            var metal = steps.get(step);
            var grid = new java.util.ArrayList<>(List.of(gem, metal, gem, metal, previous, metal, gem, metal, gem)
                    .stream().map(ItemStack::new).toList());
            var input = CraftingInput.of(3, 3, grid);
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .orElseThrow().value();
            var result = recipe.assemble(input, level.registryAccess());
            h.assertTrue(result.is(rune) && result.getCount() == 1, "Wrong upgrade " + rune);
            grid.set(4, new ItemStack(ModItems.BLANK_RUNE.get()));
            h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, grid), level), "Skipped previous tier " + rune);
            grid.set(4, new ItemStack(previous));
            grid.set(0, new ItemStack(Items.QUARTZ));
            h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, grid), level), "Accepted quartz " + rune);
            checked++;
        }
        h.assertTrue(checked > 0, "Missing upgrade recipes");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void symbolRunesCreativeAndCommandsOnly(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockServerPlayerInLevel();
        var commands = level.getServer().getCommands();
        var source = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        var creative = ModItems.creativeItems().toList();
        var paths = new java.util.ArrayList<String>();
        for (var prefix : List.of("rune_digit_", "rune_digit_reverse_")) {
            for (int i = 1; i <= 10; i++) paths.add(prefix + i);
        }
        for (var letter : List.of("alpha", "gamma", "tau", "omega", "mu", "phi", "sigma", "zeta")) {
            paths.add("rune_" + letter);
        }
        var crafting = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING);
        for (var path : paths) {
            var id = ModItems.ref(path).getId();
            var rune = (ModifierRuneItem) ModItems.ref(path).get();
            h.assertTrue(rune.available() && !rune.acquisitionPaused() && creative.contains(rune)
                    && !rune.recipe().craftable() && level.getRecipeManager().byKey(id).isEmpty()
                    && crafting.stream().noneMatch(r -> r.value().getResultItem(level.registryAccess()).is(rune)),
                    "Creative and command access only " + id);
            commands.performPrefixedCommand(source, "give @s " + id);
            h.assertTrue(player.getInventory().countItem(rune) == 1, "Give " + id);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            commands.performPrefixedCommand(source, "item replace entity @s weapon.mainhand with " + id);
            h.assertTrue(player.getMainHandItem().is(rune), "Item replace " + id);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void majorSpellsRemainUsableWithoutRecipes(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        var crafting = manager.getAllRecipesFor(RecipeType.CRAFTING);
        var creative = ModItems.creativeItems().toList();
        for (var ref : List.of(ContentFixtures.RUNE_HEAVEN_GATE, ContentFixtures.RUNE_SCARLET_WASTES,
                ContentFixtures.RUNE_SUPERNOVA, ContentFixtures.RUNE_TIME_STOP)) {
            var spell = SpellRuneItem.resolve(ref.getId());
            h.assertTrue(spell != null && spell.isExperimental() && !spell.acquisitionPaused()
                    && creative.contains(spell) && StaffCasting.hasSpellRune(List.of(ref.getId())),
                    "Keep major spell available " + ref.getId());
            h.assertTrue(!spell.recipe().craftable() && manager.byKey(ref.getId()).isEmpty()
                    && crafting.stream().noneMatch(r -> r.value().getResultItem(level.registryAccess()).is(spell)),
                    "Major spell still craftable " + ref.getId());
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void uncraftableModifiersStayUsable(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getRecipeManager();
        var crafting = recipes.getAllRecipesFor(RecipeType.CRAFTING);
        for (var path : List.of("rune_true_strike", "rune_magic_eater", "rune_alpha")) {
            var rune = ModItems.ref(path);
            h.assertTrue(rune.get() instanceof ModifierRuneItem modifier && modifier.available()
                    && !modifier.recipe().craftable() && ModifierRuneItem.ruleOf(rune.getId()) != null
                    && ModItems.creativeItems().anyMatch(item -> item == rune.get()), "Usable modifier " + path);
            h.assertTrue(recipes.byKey(rune.getId()).isEmpty() && crafting.stream().noneMatch(r ->
                    r.value().getResultItem(level.registryAccess()).is(rune.get())), "Unexpected recipe " + path);
        }
        var spark = new ItemStack(ContentFixtures.SPELL_RUNE.get());
        var crystal = CraftingInput.of(2, 1, List.of(spark, new ItemStack(Items.END_CRYSTAL)));
        h.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, crystal, level).isEmpty(), "Old end crystal recipe");
        var arrow = CraftingInput.of(2, 1, List.of(spark, new ItemStack(Items.SPECTRAL_ARROW)));
        h.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, arrow, level).isEmpty(), "Old spectral arrow recipe");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void registeredRuneCoverage(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var visible = ModItems.creativeItems().filter(ModItems::isRuneItem).toList();
        helper.assertTrue(visible.stream().distinct().count() == visible.size(), "Duplicate creative rune");
        var unavailable = java.util.Set.of("rune_spawn_happy_ghast", "rune_spawn_copper_golem",
                "rune_spawn_nautilus", "rune_spawn_zombie_nautilus", "rune_spawn_creaking");
        for (var path : unavailable) {
            var summon = registry.get(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path));
            helper.assertTrue(summon instanceof SpellRuneItem spell && spell.definition().creature() != null
                    && !spell.available(), "Keep reserved creature " + path);
        }
        for (var item : registry) {
            var id = registry.getKey(item);
            if (!id.getNamespace().equals(ProgrammableStaff.MODID) || !ModItems.isRuneItem(item)) continue;
            var rune = (RuneItem) item;
            helper.assertTrue(visible.contains(item) == (!unavailable.contains(id.getPath()) && !rune.acquisitionPaused()),
                    "Creative selection " + id);
            helper.assertTrue(StaffCasting.hasSpellRune(List.of(id)) == (item instanceof SpellRuneItem && visible.contains(item)),
                    "Staff reader disagrees with rune type " + id);
        }
        for (var id : List.of("rune_effect_amp", "rune_orbit")) {
            helper.assertTrue(!registry.containsKey(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id)),
                    "Obsolete item registered " + id);
        }
        helper.succeed();
    }
}
