package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.component.Exploration;
import com.hkin.programmable_staff.content.ExplorationLoot;
import com.hkin.programmable_staff.content.StaffCatalog;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.tab.ModTabs;
import net.minecraft.world.item.CreativeModeTab;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.spell.SurvivalSummons;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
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
    public static void hasteUsesStatusModifiers(GameTestHelper helper) {
        var level = helper.getLevel();
        var caster = helper.makeMockPlayer(GameType.SURVIVAL);
        var center = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        caster.moveTo(center.x, center.y, center.z, 0, 0);
        var stack = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        var data = new StaffData(100, 0, 0, 4, List.of(ContentFixtures.RUNE_POTENT.getId(),
                ContentFixtures.RUNE_PERSISTENT.getId(), ContentFixtures.RUNE_TRIGGER_HASTE.getId(),
                ContentFixtures.RUNE_TRIGGER_BURN.getId(), ContentFixtures.RUNE_MAGIC_BOLT.getId()));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        caster.setItemInHand(InteractionHand.MAIN_HAND, stack);
        StaffCasting.performCast(level, caster, InteractionHand.MAIN_HAND, stack, data, data.runes(), 100, 1);
        var shots = level.getEntities((Entity) null, new AABB(center, center).inflate(4),
                e -> e.getTags().contains(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "haste"));
        helper.assertTrue(shots.size() == 1, "Missing haste projectile");
        var shot = shots.getFirst();
        var target = helper.makeMockPlayer(GameType.SURVIVAL);
        StaffCasting.applyHitEffectsFromTags(shot, target);
        var haste = target.getEffect(MobEffects.DIG_SPEED);
        helper.assertTrue(haste != null && haste.getAmplifier() == 1 && haste.getDuration() == 2400, "Expected Haste II for 120s");
        helper.assertTrue(target.getRemainingFireTicks() > 0, "Ignite failed");
        target.removeAllEffects();
        shot.removeTag(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "haste");
        shot.addTag(StaffCasting.TAG_TRIGGER_HASTE);
        StaffCasting.applyHitEffectsFromTags(shot, target);
        helper.assertTrue(target.hasEffect(MobEffects.DIG_SPEED), "Legacy haste tag failed");
        shot.discard();
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void starterAndHiddenRoutes(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        var starter = CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.IRON_INGOT),
                ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY,
                new ItemStack(Items.STICK), ItemStack.EMPTY, ItemStack.EMPTY));
        var starterRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, starter, level).orElseThrow().value();
        helper.assertTrue(starterRecipe.assemble(starter, level.registryAccess()).is(ContentFixtures.APPRENTICE_STAFF.get()), "Starter recipe");
        var dust = Items.REDSTONE;
        var lapis = Items.LAPIS_LAZULI;
        var oldSpark = CraftingInput.of(2, 1, List.of(new ItemStack(lapis), new ItemStack(dust)));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.CRAFTING, oldSpark, level).isEmpty(), "Reject old spark shortcut");
        var spark = CraftingInput.of(3, 3, List.of(dust, lapis, dust, lapis, ModItems.BLANK_RUNE.get(),
                lapis, dust, lapis, dust).stream().map(ItemStack::new).toList());
        var sparkRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, spark, level).orElseThrow().value();
        var sparkOutput = sparkRecipe.assemble(spark, level.registryAccess());
        helper.assertTrue(sparkOutput.is(ContentFixtures.SPELL_RUNE.get()) && sparkOutput.getCount() == 1, "Spark recipe");
        var collision = CraftingInput.of(2, 1, List.of(sparkOutput.copyWithCount(1), new ItemStack(Items.FLINT)));
        var hitRecipe = recipes.getRecipeFor(RecipeType.CRAFTING, collision, level).orElseThrow().value();
        helper.assertTrue(hitRecipe.assemble(collision, level.registryAccess()).is(RUNE_SPARK_COLLISION.get()), "Collision recipe");
        var compass = Items.COMPASS;
        var pair = CraftingInput.of(3, 3, List.of(lapis, compass, lapis, compass, ModItems.BLANK_RUNE.get(),
                compass, lapis, compass, lapis).stream().map(ItemStack::new).toList());
        var frontBack = recipes.getRecipeFor(RecipeType.CRAFTING, pair, level).orElseThrow().value()
                .assemble(pair, level.registryAccess());
        helper.assertTrue(frontBack.is(ModItems.ref("rune_cast_front_back").get()) && frontBack.getCount() == 1,
                "Front and back recipe");
        var tab = ModTabs.UPGRADABLE_STAFF_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        helper.assertTrue(tab.getDisplayItems().stream().anyMatch(stack -> stack.is(frontBack.getItem())),
                "Front and back rune in creative tab");
        var visible = tab.getDisplayItems().stream().map(ItemStack::getItem).filter(StaffItem.class::isInstance).toList();
        helper.assertTrue(visible.equals(List.of(ContentFixtures.APPRENTICE_STAFF.get(), ContentFixtures.SORCERER_STAFF.get(),
                ContentFixtures.EXPERT_STAFF.get(), ContentFixtures.MASTER_STAFF.get())), "Exact creative staff selection and order");
        for (var holder : ModItems.ITEMS.getEntries()) {
            if (!holder.getId().getPath().startsWith("material_staff_")) continue;
            helper.assertTrue(recipes.byKey(holder.getId()).isEmpty(), "Hidden material staff has no recipe");
        }
        for (var holder : List.of(ContentFixtures.GALE_STAFF, ContentFixtures.WEAVER_STAFF, ContentFixtures.SIEGE_STAFF,
                ContentFixtures.CONDUIT_STAFF, ContentFixtures.CHAOS_STAFF, ContentFixtures.TEST_STAFF)) {
            helper.assertTrue(recipes.byKey(holder.getId()).isEmpty(), "Hidden specialty staff has no recipe");
        }
        int summons = 0;
        for (var rune : ModItems.registeredRunes().toList()) {
            if (!(rune instanceof com.hkin.programmable_staff.item.SpellRuneItem spell)
                    || spell.definition().creature() == null || !spell.available()) continue;
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(spell);
            helper.assertTrue(recipes.byKey(id).isEmpty() && !rune.recipe().craftable(), "Craftable summon " + id);
            summons++;
        }
        helper.assertTrue(summons >= 80, "Summon drop coverage");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void smithingPreservesProgram(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var staff = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        staff.setDamageValue(125);
        staff.set(DataComponents.CUSTOM_NAME, Component.literal("Legacy Staff"));
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), 3);
        StaffData saved = new StaffData(240, 15, 200,
                0, List.of(ContentFixtures.SPELL_RUNE.getId(), StaffData.EMPTY_SLOT, RUNE_SPARK_COLLISION.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), saved);
        var smith = new SmithingMenu(1, player.getInventory());
        smith.getSlot(1).set(staff);
        smith.getSlot(2).set(new ItemStack(Items.DIAMOND));
        helper.assertTrue(!smith.getSlot(3).hasItem(), "Template is required");
        smith.getSlot(0).set(new ItemStack(ModItems.SLOT_UPGRADE.get()));
        ItemStack once = smith.getSlot(3).getItem().copy();
        helper.assertTrue(once.is(ContentFixtures.APPRENTICE_STAFF.get()), "First smithing result");
        helper.assertTrue(((StaffItem) once.getItem()).slotCapacity(once) == 5 && once.getDamageValue() == 125, "First expansion");
        smith.getSlot(1).set(once);
        ItemStack twice = smith.getSlot(3).getItem().copy();
        helper.assertTrue(((StaffItem) twice.getItem()).slotCapacity(twice) == 6, "Second expansion");
        var edit = new StaffEditMenu(2, player.getInventory(), twice, 0);
        helper.assertTrue(edit.slotCapacity == 6 && edit.maxMana == 250 && !edit.getSlot(1).hasItem(), "Editor capacity or empty slot lost");
        edit.getSlot(5).set(new ItemStack(ContentFixtures.RUNE_SPEED_BOOST.get()));
        helper.assertTrue(twice.get(ModDataComponents.STAFF_DATA.get()).runes().get(5).equals(ContentFixtures.RUNE_SPEED_BOOST.getId()),
                "Expanded slot did not save");
        smith.getSlot(1).set(twice);
        helper.assertTrue(smith.getSlot(3).hasItem(), "Old twice-expanded staffs can continue");
        var after = twice.get(ModDataComponents.STAFF_DATA.get());
        helper.assertTrue(twice.getHoverName().getString().equals("Legacy Staff") && twice.getDamageValue() == 125
                && after.cooldownUntilTick() == 200 && after.mana() == 240 && after.upgradeCount() == 2
                && after.runes().subList(0, 3).equals(saved.runes()), "Program or state lost");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void expandAllStaffsWithoutPromotion(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var removed = List.of(Items.GOLD_INGOT, Items.NETHERITE_INGOT, Items.NETHER_STAR, Items.AMETHYST_SHARD);
        var random = net.minecraft.util.RandomSource.create(43);
        var staffs = new java.util.ArrayList<ItemStack>();
        // Check the shipped catalog, including hidden legacy items. Test-only probes have no data pack recipes.
        StaffCatalog.entries().forEach(entry -> staffs.add(ModItems.ref(entry.id()).toStack()));
        int registered = staffs.size();
        ExplorationLoot.pools().values().stream().flatMap(List::stream).distinct()
                .forEach(design -> staffs.add(design.roll(random)));
        h.assertTrue(registered >= 27 && staffs.size() == registered + 32, "Legacy and exploration staffs");
        for (var original : staffs) {
            var roll = Exploration.of(original);
            var current = original.copy();
            int start = ((StaffItem) original.getItem()).slotCapacity(original);
            var smith = new SmithingMenu(1, player.getInventory());
            smith.getSlot(0).set(ModItems.SLOT_UPGRADE.toStack());
            smith.getSlot(1).set(current);
            for (var invalid : removed) {
                smith.getSlot(2).set(new ItemStack(invalid));
                h.assertTrue(!smith.getSlot(3).hasItem(), "Old promotion " + invalid);
            }
            for (int count = 1; count <= 10; count++) {
                smith.getSlot(0).set(ModItems.SLOT_UPGRADE.toStack());
                smith.getSlot(1).set(current);
                smith.getSlot(2).set(new ItemStack(Items.DIAMOND));
                var expanded = smith.getSlot(3).remove(1);
                h.assertTrue(expanded.is(original.getItem()), "Missing expansion " + count + " for " + original);
                var data = current.getOrDefault(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
                var expected = current.copy();
                expected.set(ModDataComponents.STAFF_DATA.get(), data.withUpgradeCount(count));
                h.assertTrue(ItemStack.isSameItemSameComponents(expanded, expected), "Lost staff components");
                smith.getSlot(3).onTake(player, expanded);
                h.assertTrue(!smith.getSlot(0).hasItem() && !smith.getSlot(1).hasItem()
                        && !smith.getSlot(2).hasItem(), "Smithing inputs must be consumed");
                current = expanded;
            }
            var editor = new StaffEditMenu(2, player.getInventory(), current, 0);
            h.assertTrue(editor.slotCapacity == start + 10, "Expected ten new slots");
            for (int i = 0; i < editor.slotCapacity; i++) {
                h.assertTrue(editor.getSlot(i).mayPickup(player) != roll.fixed(i), "Unexpected lock at " + i);
            }
            editor.getSlot(start + 9).set(new ItemStack(ContentFixtures.RUNE_SPEED_BOOST.get()));
            h.assertTrue(current.get(ModDataComponents.STAFF_DATA.get()).runes().get(start + 9)
                    .equals(ContentFixtures.RUNE_SPEED_BOOST.getId()), "Last slot did not save");
            var access = h.getLevel().registryAccess();
            var loaded = ItemStack.parse(access, current.save(access)).orElseThrow();
            h.assertTrue(ItemStack.matches(current, loaded), "Expanded program failed to reload");
            smith.getSlot(0).set(ModItems.SLOT_UPGRADE.toStack());
            smith.getSlot(1).set(loaded);
            smith.getSlot(2).set(new ItemStack(Items.DIAMOND));
            h.assertTrue(!smith.getSlot(3).hasItem(), "Eleventh expansion");
        }
        System.out.println("Slot expansion: " + staffs.size() + " staffs x 10, fixed slots, save/reload and cap verified");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", timeoutTicks = 350, batch = "real_summons")
    public static void survivalSummonsAreOrdinaryMobs(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var center = helper.absoluteVec(new Vec3(4.5, 2, 4.5));
        player.moveTo(center.x - 2, center.y, center.z, 0, 0);
        player.setNoGravity(true);
        var area = new AABB(center, center).inflate(4);
        var spare = new ItemStack(ModItems.ref("rune_spawn_pig").get(), 2);
        player.getInventory().setItem(0, spare);
        for (int i = 0; i < 8; ++i) {
            SurvivalSummons.summon(level, player.getUUID(), "pig", center.add(i % 4 - 1, 0, i / 4));
        }
        var pigs = level.getEntities(EntityType.PIG, area, Entity::isAlive);
        helper.assertTrue(pigs.size() == 8 && spare.getCount() == 2, "No six-projection cap or spare cost");
        for (var pig : pigs) {
            helper.assertTrue(!pig.isInvulnerable() && !pig.isNoAi() && !pig.isNoGravity()
                    && !pig.noPhysics && !SurvivalSummons.isProjection(pig), "Normal pig physics and AI");
        }
        var victim = pigs.getFirst();
        victim.hurt(level.damageSources().playerAttack(player), 100);
        helper.assertTrue(victim.isDeadOrDying() && !level.getEntitiesOfClass(ItemEntity.class, area,
                e -> e.getItem().is(Items.PORKCHOP)).isEmpty(), "Summoned pig must die and drop pork");
        var survivor = pigs.getLast();
        pigs.stream().filter(pig -> pig != survivor).forEach(Entity::discard);
        SurvivalSummons.summon(level, player.getUUID(), "skeleton", center);
        var skeletons = level.getEntities(EntityType.SKELETON, area, Entity::isAlive);
        helper.assertTrue(skeletons.size() == 1 && skeletons.getFirst().getMainHandItem().is(Items.BOW),
                "Normal spawn initialization must equip the skeleton");
        skeletons.forEach(Entity::discard);
        player.discard();
        helper.runAfterDelay(310, () -> {
            helper.assertTrue(survivor.isAlive() && survivor.tickCount > 300, "Mob must tick independently past 15s");
            survivor.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "real_summons")
    public static void bossSummonsUseRealEntitiesAfterMilestone(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var center = helper.absoluteVec(new Vec3(4.5, 6, 4.5));
        player.moveTo(center, 0, 0);
        var area = new AABB(center, center).inflate(3);
        for (String key : List.of("wither", "ender_dragon")) {
            var boss = key.equals("wither") ? EntityType.WITHER : EntityType.ENDER_DRAGON;
            var id = key.equals("wither") ? "nether/create_beacon" : "end/kill_dragon";
            var milestone = level.getServer().getAdvancements().get(ResourceLocation.withDefaultNamespace(id));
            SurvivalSummons.summon(level, player.getUUID(), key, center);
            helper.assertTrue(level.getEntities((Entity) null, area, e -> e.getType() == boss).isEmpty(),
                    "Boss must respect advancement " + id);
            for (String criterion : milestone.value().criteria().keySet()) {
                player.getAdvancements().award(milestone, criterion);
            }
            SurvivalSummons.summon(level, player.getUUID(), key, center);
            var found = level.getEntities((Entity) null, area, e -> e.getType() == boss);
            helper.assertTrue(found.size() == 1 && !SurvivalSummons.isProjection(found.getFirst())
                    && level.getEntities(EntityType.ARMOR_STAND, area, Entity::isAlive).isEmpty(), "Real boss " + key);
            found.forEach(Entity::discard);
        }
        player.discard();
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void exhaustedStaffSurvivesCast(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var item = (StaffItem) ContentFixtures.APPRENTICE_STAFF.get();
        var stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - 2);
        var data = new StaffData(100, 0, 0, 0, List.of(ContentFixtures.SPELL_RUNE.getId()));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        StaffCasting.performCast(level, player, InteractionHand.MAIN_HAND, stack, data, data.runes(), 100, 1);
        helper.assertTrue(stack.getCount() == 1 && StaffItem.isExhausted(stack), "Staff broke");
        helper.assertTrue(item.use(level, player, InteractionHand.MAIN_HAND).getResult() == net.minecraft.world.InteractionResult.FAIL, "Exhausted staff cast");
        helper.assertTrue(item.isValidRepairItem(stack, new ItemStack(Items.COPPER_INGOT)), "Repair material");
        helper.succeed();
    }
}

