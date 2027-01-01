package com.hkin.programmable_staff;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.hkin.programmable_staff.item.ModItems.*;
import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class StaffEnchantmentGameTests {
    private static final Vec3 AIM = new Vec3(0, 0, 1);

    private static Player player(GameTestHelper h, ResourceLocation... slots) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new Vec3(4, 15, 1)), 0, 0);
        player.setNoGravity(true);
        var stack = new ItemStack(MASTER_STAFF.get());
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(800, (int) h.getLevel().getGameTime(), 0, 0, List.of(slots)));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player;
    }

    private static void add(Player p, ResourceKey<Enchantment> key, int level) {
        var holder = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
        p.getMainHandItem().enchant(holder, level);
    }

    private static ItemStack book(Player p, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        var holder = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
        var menu = new AnvilMenu(1, p.getInventory());
        menu.getSlot(0).set(stack.copy());
        menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, level)));
        menu.createResult();
        return menu.getSlot(2).getItem().copy();
    }

    @GameTest(template = "survival_qa_room")
    public static void distinctEnchantmentsOnlyOnStaff(GameTestHelper h) {
        var p = player(h);
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var multi = registry.getHolderOrThrow(Enchantments.MULTISHOT);
        var pierce = registry.getHolderOrThrow(Enchantments.PIERCING);
        boolean rolledBoth = false;
        for (int seed = 0; seed < 128; ++seed) {
            List<net.minecraft.core.Holder<Enchantment>> pool = List.of(multi, pierce);
            var rolls = EnchantmentHelper.selectEnchantment(net.minecraft.util.RandomSource.create(seed),
                    new ItemStack(APPRENTICE_STAFF.get()), 25, pool.stream());
            h.assertTrue(rolls.stream().map(e -> e.enchantment).distinct().count() == rolls.size(), "Duplicate table roll");
            rolledBoth |= rolls.size() == 2;
            var vanilla = EnchantmentHelper.selectEnchantment(net.minecraft.util.RandomSource.create(seed),
                    new ItemStack(Items.CROSSBOW), 25, pool.stream());
            h.assertTrue(vanilla.size() <= 1, "Ordinary crossbow must respect exclusions");
        }
        h.assertTrue(rolledBoth, "Enchantment table never offered both");
        var bow = book(p, new ItemStack(Items.BOW), Enchantments.INFINITY, 1);
        h.assertTrue(!bow.isEmpty() && book(p, bow, Enchantments.MENDING, 1).isEmpty(), "Vanilla bow");
        var enchantedBook = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(multi, 1));
        h.assertTrue(book(p, enchantedBook, Enchantments.PIERCING, 1).isEmpty(), "Vanilla books");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void registeredStaffsCombineAndUpgrade(GameTestHelper h) {
        var p = player(h);
        for (var item : com.hkin.programmable_staff.item.ModItems.registeredStaffs().toList()) {
            var left = book(p, new ItemStack(item), Enchantments.PIERCING, 1);
            var right = book(p, new ItemStack(item), Enchantments.MULTISHOT, 1);
            var menu = new AnvilMenu(1, p.getInventory());
            menu.getSlot(0).set(left);
            menu.getSlot(1).set(right);
            menu.createResult();
            var both = menu.getSlot(2).getItem();
            h.assertTrue(!both.isEmpty() && menu.getCost() > 0
                    && both.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST, 0) == 0,
                    "Staff merge " + item);
            var upgraded = book(p, both, Enchantments.PIERCING, 1);
            h.assertTrue(StaffEnchantments.level(upgraded, Enchantments.PIERCING) == 2
                    && StaffEnchantments.level(upgraded, Enchantments.MULTISHOT) == 1
                    && item.maxMana(upgraded) == item.stats().maxMana() + 150, "Upgrade " + item);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void enchantCommandIsScopedToStaff(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        var source = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        for (var item : List.of(APPRENTICE_STAFF.get(), Items.BOW)) {
            var stack = new ItemStack(item);
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            for (var name : List.of("infinity", "mending")) {
                h.getLevel().getServer().getCommands().performPrefixedCommand(source, "enchant @s minecraft:" + name);
            }
            h.assertTrue(StaffEnchantments.level(stack, Enchantments.INFINITY) == 1
                    && StaffEnchantments.level(stack, Enchantments.MENDING) == (item instanceof StaffItem ? 1 : 0),
                    "Command scope " + item);
        }
        h.succeed();
    }

    private static void fire(GameTestHelper h, Player p) {
        var stack = p.getMainHandItem();
        var data = stack.get(ModDataComponents.STAFF_DATA.get());
        int cd = StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack, data,
                data.runes(), 60, ((StaffItem) stack.getItem()).stats().castLimit(), AIM);
        h.assertTrue(cd == 60 && stack.getDamageValue() == 1, "one cast");
    }

    private static List<Entity> shots(Player p) {
        return p.level().getEntities(p, p.getBoundingBox().inflate(12),
                e -> e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID()));
    }

    private static LivingEntity target(Player p, double distance) {
        var cow = EntityType.COW.create(p.level());
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        cow.setHealth(40);
        cow.setPos(p.position().add(0, .6, distance));
        p.level().addFreshEntity(cow);
        return cow;
    }

    private static LivingEntity victim(Player player, EntityType<? extends net.minecraft.world.entity.Mob> type, double z) {
        var mob = type.create(player.level());
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(80);
        mob.setHealth(80);
        mob.setPos(player.position().add(0, 1.1, z));
        player.level().addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "survival_qa_room")
    public static void nonMeleeStaffSlayers(GameTestHelper h) {
        var p = player(h, SPELL_RUNE.getId());
        var stack = p.getMainHandItem();
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (var key : List.of(Enchantments.SMITE, Enchantments.BANE_OF_ARTHROPODS)) {
            var holder = registry.getHolderOrThrow(key);
            h.assertTrue(stack.isPrimaryItemFor(holder) && stack.supportsEnchantment(holder)
                    && !EnchantmentHelper.getAvailableEnchantmentResults(20, stack,
                    java.util.stream.Stream.of(holder)).isEmpty(), "Plain staff table " + key);
        }
        var both = book(p, book(p, stack, Enchantments.SMITE, 2), Enchantments.BANE_OF_ARTHROPODS, 3);
        h.assertTrue(!both.isEmpty() && ((StaffItem) both.getItem()).maxMana(both) == 1050
                && book(p, both, Enchantments.SHARPNESS, 1).isEmpty(), "Slayer books without melee runes");
        p.setItemInHand(InteractionHand.MAIN_HAND, both);
        add(p, Enchantments.PIERCING, 2);
        var skeleton = victim(p, EntityType.SKELETON, 2);
        var spider = victim(p, EntityType.SPIDER, 4);
        var cow = victim(p, EntityType.COW, 6);
        fire(h, p);
        h.assertTrue(skeleton.getHealth() == 72 && spider.getHealth() == 69.5f && cow.getHealth() == 77,
                "Spark damage " + skeleton.getHealth() + "/" + spider.getHealth() + "/" + cow.getHealth());
        var slow = spider.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        h.assertTrue(slow != null && slow.getAmplifier() == 3 && slow.getDuration() >= 30 && slow.getDuration() <= 50
                && !cow.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Bane slowdown");
        List.of(skeleton, spider, cow).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void triggeredSlayerAfterSwap(GameTestHelper h) {
        var p = player(h, RUNE_MINI_MAGIC_BOLT_TIMER.getId(), RUNE_MAGIC_BOLT.getId());
        add(p, Enchantments.POWER, 5);
        add(p, Enchantments.SMITE, 3);
        add(p, Enchantments.BANE_OF_ARTHROPODS, 5);
        fire(h, p);
        var carrier = shots(p).getFirst();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        StaffCasting.releaseStoredSpell(carrier);
        carrier.discard();
        var shot = shots(p).getFirst();
        var skeleton = victim(p, EntityType.SKELETON, 2);
        for (int i = 0; i < 5 && shot.isAlive(); i++) shot.tick();
        h.assertTrue(skeleton.getHealth() == 57.5f, "Power V on base damage plus Smite III " + skeleton.getHealth());
        skeleton.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void blackHoleSlayers(GameTestHelper h) {
        var p = player(h, RUNE_BLACK_HOLE.getId());
        add(p, Enchantments.SMITE, 2);
        add(p, Enchantments.BANE_OF_ARTHROPODS, 1);
        fire(h, p);
        var shot = (com.hkin.programmable_staff.entity.ElementalProjectile) shots(p).getFirst();
        var a = victim(p, EntityType.SKELETON, 2);
        var b = victim(p, EntityType.SPIDER, 3);
        var c = victim(p, EntityType.COW, 4);
        com.hkin.programmable_staff.spell.BlackHole.contact(h.getLevel(), shot, a);
        h.assertTrue(a.getHealth() == 73, "Smite core contact " + a.getHealth());
        com.hkin.programmable_staff.spell.BlackHole.collapse(h.getLevel(), shot, b.position());
        h.assertTrue(a.getHealth() == 60 && b.getHealth() == 69.5f && c.getHealth() == 72
                && b.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                "Implosion " + a.getHealth() + "/" + b.getHealth() + "/" + c.getHealth());
        List.of(a,b,c,shot).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void harmlessBaneNoBonus(GameTestHelper h) {
        var p = player(h, RUNE_HARMLESS.getId(), SPELL_RUNE.getId());
        add(p, Enchantments.BANE_OF_ARTHROPODS, 5);
        var spider = victim(p, EntityType.SPIDER, 2);
        fire(h, p);
        h.assertTrue(spider.getHealth() == 80 && !spider.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                "Harmless hit must not activate Bane");
        spider.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void shardsKeepSlayerDamage(GameTestHelper h) {
        var p = player(h, RUNE_ICICLE.getId());
        add(p, Enchantments.SMITE, 2);
        add(p, Enchantments.BANE_OF_ARTHROPODS, 4);
        fire(h, p);
        var shot = shots(p).getFirst();
        var front = victim(p, EntityType.SKELETON, 3.2);
        var back = victim(p, EntityType.SPIDER, 5.7);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (int i = 0; i < 3 && shot.isAlive(); i++) shot.tick();
        var shards = shots(p);
        h.assertTrue(shards.size() == 3 && front.getHealth() == 69, "Icicle and Smite II " + front.getHealth());
        for (var shard : shards) for (int i = 0; i < 5 && shard.isAlive(); i++) shard.tick();
        h.assertTrue(back.getHealth() == 68 && back.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                .getAmplifier() == 3, "Shard damage plus Bane IV " + back.getHealth());
        shots(p).forEach(Entity::discard);
        front.discard();
        back.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void meleeSmiteAppliedOnce(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setNoGravity(true);
        p.moveTo(h.absoluteVec(new Vec3(4, 15, 1)), 0, 0);
        var stack = new ItemStack(MASTER_STAFF.get());
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(800, 0, 0, 0, List.of(tool("sword"))));
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        add(p, Enchantments.SMITE, 3);
        for (int i = 0; i < 25; i++) p.doTick();
        var skeleton = victim(p, EntityType.SKELETON, 1.5);
        p.attack(skeleton);
        h.assertTrue(skeleton.getHealth() == 65.5f, "Diamond sword 7 plus one Smite III " + skeleton.getHealth());
        skeleton.discard();
        h.succeed();
    }

    private static ResourceLocation tool(String kind) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_tool_" + kind + "_diamond");
    }

    @GameTest(template = "survival_qa_room")
    public static void miningAndLootTables(GameTestHelper h) {
        var p = player(h, tool("pickaxe"), tool("shovel"));
        var stack = p.getMainHandItem();
        var level = h.getLevel();
        var pos = p.blockPosition();
        var silk = book(p, stack, Enchantments.SILK_TOUCH, 1);
        var fortune = book(p, stack, Enchantments.FORTUNE, 3);
        var combined = book(p, silk, Enchantments.FORTUNE, 3);
        h.assertTrue(!combined.isEmpty() && StaffEnchantments.level(combined, Enchantments.FORTUNE) == 3
                && StaffEnchantments.level(combined, Enchantments.SILK_TOUCH) == 1
                && ((StaffItem) combined.getItem()).maxMana(combined) == 1000
                && Block.getDrops(Blocks.DIAMOND_ORE.defaultBlockState(), level, pos, null, p, combined)
                        .getFirst().is(Items.DIAMOND_ORE), "Silk Touch takes precedence on diamond ore");
        h.assertTrue(book(p, new ItemStack(MASTER_STAFF.get()), Enchantments.FORTUNE, 3).isEmpty(),
                "Still requires a suitable tool rune");
        h.assertTrue(silk.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState())
                && Block.getDrops(Blocks.DIAMOND_ORE.defaultBlockState(), level, pos, null, p, silk)
                .getFirst().is(Items.DIAMOND_ORE), "silk diamond ore");
        for (int i = 0; i < 16; ++i) {
            h.assertTrue(Block.getDrops(Blocks.GRAVEL.defaultBlockState(), level, pos, null, p, fortune)
                    .getFirst().is(Items.FLINT), "Fortune III always drops flint");
        }
        var data = silk.get(ModDataComponents.STAFF_DATA.get());
        silk.set(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        var holder = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SILK_TOUCH);
        h.assertTrue(silk.getTagEnchantments().getLevel(holder) == 1 && silk.getEnchantmentLevel(holder) == 0
                && ((StaffItem) silk.getItem()).maxMana(silk) == 850
                && Block.getDrops(Blocks.DIAMOND_ORE.defaultBlockState(), level, pos, null, p, silk)
                .getFirst().is(Items.DIAMOND), "stored but dormant");
        silk.set(ModDataComponents.STAFF_DATA.get(), data);
        h.assertTrue(silk.getEnchantmentLevel(holder) == 1, "restored");
        add(p, Enchantments.EFFICIENCY, 3);
        p.tick();
        p.setOnGround(true);
        float speed = p.getDigSpeed(Blocks.STONE.defaultBlockState(), pos);
        h.assertTrue(speed == 18, "diamond pickaxe 8 plus efficiency III 10, got " + speed);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void meleeRunes(GameTestHelper h) {
        // Only ServerPlayer applies vanilla enchantment damage in getEnchantedDamage.
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setNoGravity(true);
        p.moveTo(h.absoluteVec(new Vec3(4, 15, 1)), 0, 0);
        var sword = new ItemStack(MASTER_STAFF.get());
        sword.set(ModDataComponents.STAFF_DATA.get(), new StaffData(800, 0, 0, 0, List.of(tool("sword"))));
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        var stack = p.getMainHandItem();
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (var key : List.of(Enchantments.SMITE, Enchantments.BANE_OF_ARTHROPODS, Enchantments.FIRE_ASPECT,
                Enchantments.KNOCKBACK, Enchantments.SHARPNESS, Enchantments.LOOTING, Enchantments.SWEEPING_EDGE)) {
            h.assertTrue(stack.isPrimaryItemFor(registry.getHolderOrThrow(key)) && !book(p, stack, key, 1).isEmpty(),
                    "sword support " + key.location());
        }
        add(p, Enchantments.SHARPNESS, 5);
        add(p, Enchantments.FIRE_ASPECT, 2);
        add(p, Enchantments.KNOCKBACK, 2);
        add(p, Enchantments.LOOTING, 3);
        add(p, Enchantments.SWEEPING_EDGE, 3);
        var allDamage = book(p, book(p, stack, Enchantments.SMITE, 1), Enchantments.BANE_OF_ARTHROPODS, 2);
        h.assertTrue(!allDamage.isEmpty() && allDamage.getEnchantmentLevel(registry.getHolderOrThrow(Enchantments.SHARPNESS)) == 5
                && allDamage.getEnchantmentLevel(registry.getHolderOrThrow(Enchantments.SMITE)) == 1
                && allDamage.getEnchantmentLevel(registry.getHolderOrThrow(Enchantments.BANE_OF_ARTHROPODS)) == 2,
                "All three melee bonuses are active");
        for (int i = 0; i < 25; i++) p.doTick();
        h.assertTrue(stack.canPerformAction(ItemAbilities.SWORD_SWEEP)
                && p.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO) > .7
                && EnchantmentHelper.getEnchantmentLevel(registry.getHolderOrThrow(Enchantments.LOOTING), p) == 3,
                "sweeping and looting");
        var cow = target(p, 1.5);
        p.attack(cow);
        h.assertTrue(cow.getHealth() == 30 && cow.getRemainingFireTicks() > 100
                && cow.getDeltaMovement().z > .8 && stack.getDamageValue() == 1,
                "melee " + cow.getHealth() + " fire " + cow.getRemainingFireTicks() + " push " + cow.getDeltaMovement());
        cow.discard();
        stack.set(ModDataComponents.STAFF_DATA.get(), StaffData.EMPTY);
        h.assertTrue(!stack.canPerformAction(ItemAbilities.SWORD_SWEEP)
                && stack.getEnchantmentLevel(registry.getHolderOrThrow(Enchantments.SHARPNESS)) == 0,
                "no sword, no melee effects");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void multishotReadsMoreSlots(GameTestHelper h) {
        var p = player(h);
        var key = ModDataComponents.STAFF_DATA.get();
        for (int count : List.of(1, 4)) {
            var stack = new ItemStack(APPRENTICE_STAFF.get());
            var program = List.of(RUNE_MINI_MAGIC_BOLT.getId(), RUNE_ICICLE.getId(),
                    RUNE_ARROW.getId(), RUNE_MAGIC_BOLT.getId()).subList(0, count);
            stack.set(key, new StaffData(100, (int) h.getLevel().getGameTime(), 0, 0, program));
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack = book(p, book(p, stack, Enchantments.MULTISHOT, 1), Enchantments.PIERCING, 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var edit = new com.hkin.programmable_staff.menu.StaffEditMenu(3, p.getInventory(), stack, 0);
            h.assertTrue(edit.castLimit == 3 && edit.maxMana == 250, "editor reads 1 + 2");
            fire(h, p);
            var fired = shots(p);
            h.assertTrue(fired.size() == Math.min(count, 3)
                    && fired.stream().filter(e -> e.getType() == com.hkin.programmable_staff.entity.ModEntities.MINI_MAGIC_BOLT.get()).count() == 1,
                    "no side copies " + fired);
            if (count == 4) {
                h.assertTrue(fired.stream().anyMatch(e -> e instanceof Arrow arrow && arrow.getPierceLevel() == 2)
                        && fired.stream().anyMatch(e -> e.getType() == com.hkin.programmable_staff.entity.ModEntities.ICICLE.get()),
                        "first three distinct spells");
            }
            h.assertTrue(stack.get(key).mana() == (count == 1 ? 90 : 40), "one payment per installed slot");
            fired.forEach(Entity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void enchantedCarrierKeepsImpact(GameTestHelper h) {
        var p = player(h, RUNE_MINI_MAGIC_BOLT_TIMER.getId(), RUNE_MAGIC_BOLT.getId());
        add(p, Enchantments.POWER, 5);
        add(p, Enchantments.PUNCH, 2);
        add(p, Enchantments.FLAME, 1);
        fire(h, p);
        var carrier = shots(p).getFirst();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        StaffCasting.releaseStoredSpell(carrier);
        carrier.discard();
        var shot = shots(p).getFirst();
        var cow = target(p, 2);
        for (int i = 0; i < 4 && shot.isAlive(); ++i) shot.tick();
        h.assertTrue(cow.getHealth() == 25 && cow.isOnFire() && cow.getDeltaMovement().z > .5,
                "payload after swap " + cow.getHealth() + " fire " + cow.getRemainingFireTicks() + " push " + cow.getDeltaMovement());
        cow.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void piercingStopsAfterOneExtraTarget(GameTestHelper h) {
        var p = player(h, RUNE_MINI_MAGIC_BOLT.getId());
        add(p, Enchantments.PIERCING, 1);
        var a = target(p, 2);
        var b = target(p, 4);
        var c = target(p, 6);
        fire(h, p);
        var shot = shots(p).getFirst();
        for (int i = 0; i < 6 && shot.isAlive(); ++i) shot.tick();
        h.assertTrue(a.getHealth() == 38 && b.getHealth() == 38 && c.getHealth() == 40 && shot.isRemoved(),
                "pierce I " + a.getHealth() + "/" + b.getHealth() + "/" + c.getHealth());
        List.of(a,b,c).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void instantSpellsRespectWalls(GameTestHelper h) {
        var p = player(h, SPELL_RUNE.getId());
        add(p, Enchantments.PIERCING, 4);
        add(p, Enchantments.FLAME, 1);
        add(p, Enchantments.PUNCH, 2);
        var a = target(p, 2);
        var b = target(p, 4);
        var c = target(p, 7);
        var wall = BlockPos.containing(p.getEyePosition().add(0, 0, 5));
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        fire(h, p);
        h.getLevel().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
        h.assertTrue(a.getHealth() == 37 && b.getHealth() == 37 && b.isOnFire() && a.getDeltaMovement().z > .5
                && c.getHealth() == 40 && !c.isOnFire(), "ray enchantments stop at walls");
        List.of(a,b,c).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void vanillaArrowPiercesAndCurseRemains(GameTestHelper h) {
        var p = player(h, RUNE_ARROW.getId());
        add(p, Enchantments.PIERCING, 1);
        add(p, Enchantments.VANISHING_CURSE, 1);
        h.assertTrue(EnchantmentHelper.has(p.getMainHandItem(),
                net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP),
                "vanishing still marks the staff for removal on death");
        var a = target(p, 2);
        var b = target(p, 4);
        var c = target(p, 6);
        fire(h, p);
        var arrow = (Arrow) shots(p).getFirst();
        h.assertTrue(arrow.getPierceLevel() == 1, "native arrow pierce level");
        for (int i = 0; i < 5 && arrow.isAlive(); i++) arrow.tick();
        h.assertTrue(a.getHealth() < 40 && b.getHealth() < 40 && c.getHealth() == 40,
                "arrow " + a.getHealth() + "/" + b.getHealth() + "/" + c.getHealth());
        List.of(a, b, c, arrow).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void durabilityAndMending(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        var stack = new ItemStack(MASTER_STAFF.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        add(p, Enchantments.UNBREAKING, 3);
        stack = book(p, book(p, stack, Enchantments.INFINITY, 1), Enchantments.MENDING, 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(!stack.isEmpty() && StaffEnchantments.preservesRunes(stack) && StaffEnchantments.level(stack, Enchantments.MENDING) == 1, "Infinity with Mending");
        stack.hurtAndBreak(400, p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        int wear = stack.getDamageValue();
        h.assertTrue(wear > 10 && wear < 400, "vanilla unbreaking " + wear);
        var orb = new ExperienceOrb(h.getLevel(), p.getX(), p.getY(), p.getZ(), 5);
        orb.playerTouch(p);
        h.assertTrue(stack.getDamageValue() == wear - 10, "mending from orb " + (wear - stack.getDamageValue()));
        h.succeed();
    }
}
