package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class AutomaticStaffGameTests {
    @GameTest(template = "survival_qa_room")
    public static void recipeAndEnchantments(GameTestHelper h) {
        var level = h.getLevel();
        var quartz = Items.QUARTZ;
        var repeater = Items.REPEATER;
        var input = CraftingInput.of(3, 3, List.of(quartz, repeater, quartz, repeater, ModItems.BLANK_RUNE.get(),
                repeater, quartz, repeater, quartz).stream().map(ItemStack::new).toList());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value();
        h.assertTrue(recipe.assemble(input, level.registryAccess()).is(ContentFixtures.RUNE_AUTO_CAST.get()), "auto recipe");
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var stack = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        for (var key : List.of(Enchantments.POWER, Enchantments.EFFICIENCY, Enchantments.QUICK_CHARGE,
                Enchantments.INFINITY, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.VANISHING_CURSE,
                Enchantments.FLAME, Enchantments.PUNCH, Enchantments.MULTISHOT, Enchantments.PIERCING)) {
            var holder = registry.getHolderOrThrow(key);
            h.assertTrue(stack.supportsEnchantment(holder) && stack.isPrimaryItemFor(holder), "support " + key);
        }
        h.assertTrue(!Enchantment.areCompatible(registry.getHolderOrThrow(Enchantments.MULTISHOT),
                registry.getHolderOrThrow(Enchantments.PIERCING)), "crossbow exclusivity");
        h.assertTrue(!Enchantment.areCompatible(registry.getHolderOrThrow(Enchantments.INFINITY),
                registry.getHolderOrThrow(Enchantments.MENDING)), "exclusive");
        var staff = (StaffItem) stack.getItem();
        int now = (int)level.getGameTime();
        var data = new StaffData(0, now - 200, 0, 0, List.of(ContentFixtures.RUNE_AUTO_CAST.getId(),
                ContentFixtures.SPELL_RUNE.getId(), ContentFixtures.RUNE_AUTO_CAST.getId()));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        h.assertTrue(StaffCasting.getManaCost(data) == 55 && staff.chantDurationTicks(stack) == 5, "both slots priced, minimum chant");
        stack.enchant(registry.getHolderOrThrow(Enchantments.QUICK_CHARGE), 3);
        stack.enchant(registry.getHolderOrThrow(Enchantments.EFFICIENCY), 1);
        stack.enchant(registry.getHolderOrThrow(Enchantments.INFINITY), 1);
        h.assertTrue(staff.chantDurationTicks(stack) == 5 && StaffEnchantments.cooldownTicks(stack, 100) == 70,
                "Efficiency I rounds 4.5 up, Quick Charge III cuts cooldown");
        h.assertTrue(staff.resolveData(stack, level).mana() == 22, "fractional regeneration");
        h.assertTrue(StaffEnchantments.preservesRunes(stack) && StaffCasting.getManaCost(data) == 55, "infinity");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void separateChantAndCooldown(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var stack = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        var staff = (StaffItem) stack.getItem();
        var key = ModDataComponents.STAFF_DATA.get();
        int now = (int) level.getGameTime();
        var data = new StaffData(100, now, 0, 0, List.of(ContentFixtures.RUNE_COOLDOWN_REDUCE.getId(), ContentFixtures.SPELL_RUNE.getId()));
        stack.set(key, data);
        h.assertTrue(staff.chantDurationTicks(stack) == 19 && staff.baseCooldownSeconds(stack).equals("5"), "base");
        var efficient = stack.copy();
        efficient.enchant(registry.getHolderOrThrow(Enchantments.EFFICIENCY), 5);
        h.assertTrue(staff.chantDurationTicks(efficient) == 10 && staff.baseCooldownSeconds(efficient).equals("5"),
                "Efficiency V affects only the chant timer");
        stack.enchant(registry.getHolderOrThrow(Enchantments.QUICK_CHARGE), 3);
        h.assertTrue(staff.chantDurationTicks(stack) == 19 && staff.baseCooldownSeconds(stack).equals("3.5"),
                "Quick Charge III affects only the cooldown timer");
        stack.enchant(registry.getHolderOrThrow(Enchantments.EFFICIENCY), 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var editor = new com.hkin.programmable_staff.menu.StaffEditMenu(1, player.getInventory(), stack, 0);
        h.assertTrue(editor.baseCooldownSeconds.equals("3.5") && staff.chantDurationTicks(stack) == 10, "timers stack");
        staff.use(level, player, InteractionHand.MAIN_HAND);
        staff.releaseUsing(stack, level, player, staff.getUseDuration(stack, player) - 10);
        h.assertTrue(stack.get(key).cooldownUntilTick() == now + 50 && stack.getDamageValue() == 1,
                "100 ticks reduced to 70, then 20 off for the rune");
        player.stopUsingItem();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void enchantedAutomaticInterval(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(h.absoluteVec(new Vec3(3, 12, 3)));
        var stack = new ItemStack(ContentFixtures.GALE_STAFF.get());
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        stack.enchant(registry.getHolderOrThrow(Enchantments.QUICK_CHARGE), 3);
        stack.enchant(registry.getHolderOrThrow(Enchantments.EFFICIENCY), 5);
        var key = ModDataComponents.STAFF_DATA.get();
        stack.set(key, new StaffData(160, (int)level.getGameTime(), 0, 0,
                List.of(ContentFixtures.RUNE_AUTO_CAST.getId(), ContentFixtures.SPELL_RUNE.getId())));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var staff = (StaffItem) stack.getItem();
        h.assertTrue(staff.chantDurationTicks(stack) == 2 && staff.baseCooldownSeconds(stack).equals("0.7"),
                "Gale: 2 ticks chant, 14 ticks cooldown");
        staff.use(level, player, InteractionHand.MAIN_HAND);
        for (int tick = 1; tick <= 21; tick++) h.runAfterDelay(tick, player::tick);
        h.runAfterDelay(5, () -> {
            var data = stack.get(key);
            h.assertTrue(stack.getDamageValue() == 1 && data.cooldownUntilTick() - data.lastRegenTick() == 14,
                    "automatic cooldown saved once");
        });
        h.runAfterDelay(16, () -> h.assertTrue(stack.getDamageValue() == 1, "no early repeat"));
        h.runAfterDelay(21, () -> {
            h.assertTrue(stack.getDamageValue() == 2, "second shot after cooldown and new chant");
            player.releaseUsingItem();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void tableAndAnvil(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var registry = h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var stack = new ItemStack(ContentFixtures.GALE_STAFF.get());
        var data = new StaffData(70, 10, 15, 0, List.of(ContentFixtures.RUNE_AUTO_CAST.getId(), ContentFixtures.SPELL_RUNE.getId()));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        var infinity = registry.getHolderOrThrow(Enchantments.INFINITY);
        var mending = registry.getHolderOrThrow(Enchantments.MENDING);
        var candidates = EnchantmentHelper.getAvailableEnchantmentResults(30, stack,
                java.util.stream.Stream.of(infinity, registry.getHolderOrThrow(Enchantments.FORTUNE)));
        h.assertTrue(candidates.size() == 1 && candidates.getFirst().enchantment.equals(infinity), "table eligibility");
        var menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(0).set(stack);
        menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(infinity, 1)));
        menu.createResult();
        var result = menu.getSlot(2).getItem().copy();
        h.assertTrue(result.getEnchantmentLevel(infinity) == 1 && data.equals(result.get(ModDataComponents.STAFF_DATA.get())),
                "book must preserve staff data");
        h.assertTrue(((StaffItem) result.getItem()).maxMana(result) == 210, "Infinity adds 50 without refilling");
        menu.getSlot(0).set(result);
        menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(mending, 1)));
        menu.createResult();
        var both = menu.getSlot(2).getItem();
        h.assertTrue(both.getEnchantmentLevel(infinity) == 1 && both.getEnchantmentLevel(mending) == 1
                && data.equals(both.get(ModDataComponents.STAFF_DATA.get()))
                && ((StaffItem) both.getItem()).maxMana(both) == 260, "Both bonuses preserve staff data");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void capacityFollowsEnchantments(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var stack = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        var staff = (StaffItem) stack.getItem();
        var key = ModDataComponents.STAFF_DATA.get();
        int now = (int) level.getGameTime();
        h.assertTrue(staff.maxMana(stack) == 800, "base capacity");
        stack.enchant(registry.getHolderOrThrow(Enchantments.POWER), 5);
        stack.enchant(registry.getHolderOrThrow(Enchantments.UNBREAKING), 3);
        h.assertTrue(staff.maxMana(stack) == 1200 && staff.resolveData(stack, level).mana() == 1200,
                "Power V + Unbreaking III adds 400 on initialization");
        stack.set(key, new StaffData(1195, now - 10, now + 20, 1, List.of(ContentFixtures.SPELL_RUNE.getId())));
        h.assertTrue(staff.resolveData(stack, level).mana() == 1200, "regen up to the enchanted cap");
        var grindstone = new GrindstoneMenu(1, player.getInventory());
        grindstone.getSlot(0).set(stack);
        var stripped = grindstone.getSlot(2).getItem().copy();
        h.assertTrue(stripped.is(stack.getItem()) && staff.maxMana(stripped) == 800, "grindstone removes bonus");
        staff.inventoryTick(stripped, level, player, 0, true);
        var data = stripped.get(key);
        h.assertTrue(data.mana() == 800 && data.cooldownUntilTick() == now + 20 && data.upgradeCount() == 1
                && data.runes().equals(stack.get(key).runes()), "immediate clamp without losing program");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void autoCanWaitAboveBaseMana(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var stack = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        var staff = (StaffItem) stack.getItem();
        var slots = List.of(ContentFixtures.RUNE_AUTO_CAST.getId(), ContentFixtures.RUNE_HARMLESS.getId(), ContentFixtures.SPELL_RUNE.getId());
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(100, (int) level.getGameTime(), 0, 0, slots));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        staff.use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(StaffCasting.getManaCost(slots) == 135 && !player.isUsingItem(), "100 cap cannot pay 135");
        stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.MENDING), 1);
        staff.use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.isUsingItem() && staff.maxMana(stack) == 150 && stack.get(ModDataComponents.STAFF_DATA.get()).mana() == 100,
                "automatic cast may wait for 135 without an instant refill");
        player.stopUsingItem();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void zeroCooldownStopsAtExhaustion(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var level = h.getLevel();
        player.setNoGravity(true);
        player.setPos(h.absoluteVec(new Vec3(3, 12, 3)));
        var stack = new ItemStack(ContentFixtures.GALE_STAFF.get());
        stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.INFINITY), 1);
        stack.setDamageValue(stack.getMaxDamage() - 3);
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(160, (int)level.getGameTime(), 0, 0,
                List.of(ContentFixtures.RUNE_AUTO_CAST.getId(), ContentFixtures.RUNE_COOLDOWN_REDUCE.getId(),
                        ContentFixtures.SPELL_RUNE.getId(), ContentFixtures.RUNE_AUTO_CAST.getId())));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var staff = (StaffItem) stack.getItem();
        int chant = staff.chantDurationTicks(stack);
        staff.use(level, player, InteractionHand.MAIN_HAND);
        for (int tick = 1; tick <= 3 * chant; tick++) h.runAfterDelay(tick, player::tick);
        h.runAfterDelay(chant + 3, () -> h.assertTrue(stack.getDamageValue() == stack.getMaxDamage() - 2,
                "no stacked automatic cast"));
        h.runAfterDelay(3 * chant + 1, () -> {
            h.assertTrue(!player.isUsingItem() && !stack.isEmpty() && StaffItem.isExhausted(stack), "stop before break");
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", timeoutTicks = 130)
    public static void holdWaitRepeatAndRelease(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(h.absoluteVec(new Vec3(3, 12, 3)));
        var stack = new ItemStack(ContentFixtures.GALE_STAFF.get());
        var staff = (StaffItem)stack.getItem();
        var key = ModDataComponents.STAFF_DATA.get();
        stack.set(key, new StaffData(0, (int)level.getGameTime(), 0, 0,
                List.of(ContentFixtures.SPELL_RUNE.getId(), ContentFixtures.RUNE_AUTO_CAST.getId())));
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        staff.use(level, player, InteractionHand.OFF_HAND);
        h.assertTrue(player.isUsingItem(), "hold while empty");
        // A detached mock has no network connection to tick its held item.
        for (int tick = 1; tick <= 111; tick++) h.runAfterDelay(tick, player::tick);
        h.runAfterDelay(40, () -> h.assertTrue(stack.getDamageValue() == 0, "no precharge while waiting"));
        h.runAfterDelay(47, () -> h.assertTrue(stack.getDamageValue() == 1, "first shot " + stack.getDamageValue() + " held=" + player.getTicksUsingItem() + " data=" + stack.get(key)));
        h.runAfterDelay(75, () -> h.assertTrue(stack.getDamageValue() == 1, "cooldown then chant"));
        h.runAfterDelay(88, () -> {
            h.assertTrue(stack.getDamageValue() == 2, "second shot " + stack.getDamageValue());
            player.releaseUsingItem();
            h.assertTrue(stack.getDamageValue() == 2, "no extra shot");
        });
        h.runAfterDelay(112, () -> {
            h.assertTrue(stack.getDamageValue() == 2, "stopped");
            staff.use(level, player, InteractionHand.OFF_HAND);
            player.releaseUsingItem();
            h.assertTrue(stack.getDamageValue() == 2, "cancel chant");
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void manualPowerAndCost(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(h.absoluteVec(new Vec3(2, 12, 2)));
        player.setYRot(0);
        player.setXRot(0);
        var victim = EntityType.COW.create(level);
        victim.setPos(player.position().add(0, .5, 3));
        victim.setNoAi(true);
        victim.setNoGravity(true);
        level.addFreshEntity(victim);
        var stack = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        var enchants = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        stack.enchant(enchants.getHolderOrThrow(Enchantments.POWER), 5);
        stack.enchant(enchants.getHolderOrThrow(Enchantments.INFINITY), 1);
        var staff = (StaffItem)stack.getItem();
        var key = ModDataComponents.STAFF_DATA.get();
        stack.set(key, new StaffData(800, (int)level.getGameTime(), 0, 0, List.of(ContentFixtures.SPELL_RUNE.getId())));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        staff.use(level, player, InteractionHand.MAIN_HAND);
        int remaining = staff.getUseDuration(stack, player) - staff.chantDurationTicks(stack);
        staff.onUseTick(level, player, stack, remaining);
        h.assertTrue(stack.getDamageValue() == 0, "manual waits for release");
        float before = victim.getHealth();
        staff.releaseUsing(stack, level, player, remaining);
        h.assertTrue(stack.get(key).mana() == 785 && stack.getDamageValue() == 1, "one manual payment");
        h.assertTrue(before - victim.getHealth() == 4.5f, "power damage " + (before - victim.getHealth()));
        player.stopUsingItem();
        h.succeed();
    }
}
