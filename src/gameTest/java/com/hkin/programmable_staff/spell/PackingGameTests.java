package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.hkin.programmable_staff.item.ModItems.*;
import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class PackingGameTests {
    private static final ResourceLocation HIT = RUNE_SPARK_COLLISION.getId(), TIMER = RUNE_SPARK_TIMER.getId(),
            DOUBLE = RUNE_CAST_DOUBLE.getId(), FIRE = RUNE_FIREBALL.getId(), ARROW = RUNE_ARROW.getId(),
            BOLT = RUNE_MAGIC_BOLT.getId(), SIX = RUNE_DIGIT_6.getId();

    private static Player cast(GameTestHelper h, int limit, List<ResourceLocation> slots) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var stack = new ItemStack(MASTER_STAFF.get());
        if (StaffCasting.getManaCost(slots) > 800) {
            stack.enchant(h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        }
        int capacity = ((StaffItem) stack.getItem()).maxMana(stack);
        var data = new StaffData(capacity, (int)h.getLevel().getGameTime(), 0, 0, slots);
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        int cd = StaffCasting.performCast(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                data, slots, 60, limit, new Vec3(0, 0, 1));
        h.assertTrue(cd == 60 && stack.getDamageValue() == 1, "single payment");
        return player;
    }

    private static List<Entity> shots(Player player) {
        return player.level().getEntities(player, player.getBoundingBox().inflate(12),
                e -> e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + player.getUUID()));
    }

    private static String payload(Entity shot) {
        return StaffCasting.tagValue(shot, StaffCasting.TAG_PAYLOAD_RUNES_PREFIX, "missing");
    }

    @GameTest(template = "survival_qa_room")
    public static void consumesOnlySelectedSlots(GameTestHelper h) {
        var tnt = RUNE_TNT.getId();
        var hole = RUNE_BLACK_HOLE.getId();
        var empty = StaffData.EMPTY_SLOT;
        var p = cast(h, 1, List.of(RUNE_SPLIT_TWO.getId(), tnt, tnt, hole));
        h.assertTrue(shots(p).size() == 2 && p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).runes()
                .equals(List.of(RUNE_SPLIT_TWO.getId(), empty, tnt, hole)), "split consumes just the selected slot");
        shots(p).forEach(Entity::discard);

        var access = h.getLevel().registryAccess();
        var saved = ItemStack.parse(access, p.getMainHandItem().save(access)).orElseThrow();
        p.setItemInHand(InteractionHand.MAIN_HAND, saved);
        var editor = new com.hkin.programmable_staff.menu.StaffEditMenu(1, p.getInventory(), saved, 0);
        h.assertTrue(editor.filled() == 3 && editor.getSlot(1).getItem().isEmpty()
                && editor.getSlot(2).getItem().is(RUNE_TNT.get()) && editor.getSlot(3).getItem().is(RUNE_BLACK_HOLE.get()),
                "save and reopen with the original slot positions");
        editor.getSlot(1).set(new ItemStack(RUNE_TNT.get()));
        h.assertTrue(saved.get(ModDataComponents.STAFF_DATA.get()).runes().subList(0, 4)
                .equals(List.of(RUNE_SPLIT_TWO.getId(), tnt, tnt, hole)), "refill the vacated slot");

        var digit = RUNE_DIGIT_3.getId();
        p = cast(h, 3, List.of(digit, BOLT, hole, tnt, hole));
        h.assertTrue(p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).runes()
                .equals(List.of(digit, BOLT, empty, empty, empty)), "all selected slots including copies");
        shots(p).forEach(Entity::discard);
        p = cast(h, 3, List.of(digit, BOLT, tnt));
        h.assertTrue(shots(p).size() == 3 && p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).runes()
                .equals(List.of(digit, BOLT, empty)), "two reads pay for one installed rune");
        shots(p).forEach(Entity::discard);

        for (int seed = 0; seed < 20; seed++) {
            var order = net.minecraft.util.RandomSource.create(seed);
            int selected = order.nextInt(2) == 0 ? 1 : 0;
            var plan = RuneProgram.root(List.of(tnt, tnt), 1, net.minecraft.util.RandomSource.create(seed));
            h.assertTrue(plan.remainingSlots().get(selected).equals(empty)
                    && plan.remainingSlots().get(1 - selected).equals(tnt), "shuffled duplicate " + seed);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void packedConsumablesPaidAtLaunch(GameTestHelper h) {
        var tnt = RUNE_TNT.getId();
        var empty = StaffData.EMPTY_SLOT;
        for (var trigger : List.of(RUNE_BLACK_HOLE_COLLISION, RUNE_BLACK_HOLE_TIMER, RUNE_BLACK_HOLE_EXPIRE,
                RUNE_TNT_COLLISION, RUNE_TNT_TIMER, RUNE_TNT_EXPIRE)) {
            var p = cast(h, 1, List.of(trigger.getId(), tnt, tnt));
            var stack = p.getMainHandItem();
            var data = stack.get(ModDataComponents.STAFF_DATA.get());
            var carrier = shots(p).getFirst();
            h.assertTrue(data.runes().equals(List.of(empty, empty, tnt)) && payload(carrier).equals(tnt.toString()),
                    "carrier and payload paid, reserve intact " + trigger.getId());
            StaffCasting.releaseStoredSpell(carrier);
            h.assertTrue(shots(p).stream().anyMatch(e -> e != carrier && e instanceof net.minecraft.world.entity.item.PrimedTnt)
                    && data.equals(stack.get(ModDataComponents.STAFF_DATA.get())), "release without repaying");
            shots(p).forEach(Entity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void infinityProtectsRunesAtFullCost(GameTestHelper h) {
        var slots = List.of(RUNE_TNT.getId(), RUNE_BLACK_HOLE.getId());
        var key = ModDataComponents.STAFF_DATA.get();
        var level = h.getLevel();
        for (var mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
            var p = h.makeMockPlayer(mode);
            mode.updatePlayerAbilities(p.getAbilities());
            p.setPos(h.absoluteVec(new Vec3(4, 12, 4)));
            var stack = new ItemStack(MASTER_STAFF.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            if (mode == GameType.SURVIVAL) {
                stack.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
                var shortfall = new StaffData(84, (int) level.getGameTime(), 0, 0, slots);
                stack.set(key, shortfall);
                h.assertTrue(StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, shortfall, slots, 60, 2) == 0
                        && shortfall.equals(stack.get(key)) && shots(p).isEmpty(), "no mana discount");
            }
            var full = new StaffData(85, (int) level.getGameTime(), 0, 1, slots);
            stack.set(key, full);
            StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, full, slots, 60, 2);
            h.assertTrue(shots(p).size() == 2 && stack.get(key).runes().equals(slots)
                    && stack.get(key).mana() == (mode == GameType.CREATIVE ? 85 : 0), "protected slots " + mode);
            shots(p).forEach(Entity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void cancelAndAutoConsume(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setNoGravity(true);
        p.setPos(h.absoluteVec(new Vec3(4, 12, 4)));
        var stack = new ItemStack(MASTER_STAFF.get());
        var staff = (StaffItem) stack.getItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var key = ModDataComponents.STAFF_DATA.get();
        int now = (int) h.getLevel().getGameTime();
        var single = List.of(RUNE_TNT.getId());
        var low = new StaffData(34, now, 0, 0, single);
        stack.set(key, low);
        StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack, low, single, 60, 1);
        h.assertTrue(low.equals(stack.get(key)) && shots(p).isEmpty(), "failed cast preserves rune");
        var ready = new StaffData(800, now, 0, 0, single);
        stack.set(key, ready);
        stack.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        p.releaseUsingItem();
        h.assertTrue(ready.equals(stack.get(key)) && shots(p).isEmpty(), "cancel preserves rune");
        var auto = RUNE_AUTO_CAST.getId();
        stack.set(key, new StaffData(800, now, 0, 1, List.of(auto, RUNE_BLACK_HOLE.getId())));
        stack.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        int chant = staff.chantDurationTicks(stack);
        for (int tick = 1; tick <= chant + 2; tick++) h.runAfterDelay(tick, p::tick);
        h.runAfterDelay(chant + 3, () -> {
            var result = stack.get(key);
            h.assertTrue(!p.isUsingItem() && result.runes().equals(List.of(auto, StaffData.EMPTY_SLOT))
                    && result.upgradeCount() == 1 && stack.getDamageValue() == 1, "stop when the last spell is spent");
            shots(p).forEach(Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void triggerChargesOnceAtLaunch(GameTestHelper h) {
        var slots = List.of(RUNE_ICICLE_COLLISION.getId(), BOLT);
        var player = cast(h, 1, slots);
        var stack = player.getMainHandItem();
        h.assertTrue(stack.get(ModDataComponents.STAFF_DATA.get()).mana() == 755, "25 carrier + 20 payload");
        var carrier = shots(player).getFirst();
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(shots(player).stream().anyMatch(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT))
                && stack.get(ModDataComponents.STAFF_DATA.get()).mana() == 755, "no second payment");
        shots(player).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void copyWholePack(GameTestHelper h) {
        var p = cast(h, 1, List.of(DOUBLE, RUNE_DIGIT_3.getId(), HIT, FIRE));
        var carriers = shots(p);
        h.assertTrue(carriers.size() == 2 && carriers.stream().allMatch(e -> payload(e).equals(FIRE.toString())), "two packs");
        StaffCasting.releaseStoredSpell(carriers.getFirst());
        StaffCasting.releaseStoredSpell(carriers.getFirst());
        h.assertTrue(shots(p).stream().filter(LargeFireball.class::isInstance).count() == 1, "only one collision");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void copyInsidePack(GameTestHelper h) {
        var p = cast(h, 1, List.of(HIT, DOUBLE, RUNE_DIGIT_4.getId(), FIRE));
        var carriers = shots(p);
        h.assertTrue(carriers.size() == 1 && payload(carriers.getFirst()).equals(DOUBLE+"|"+FIRE+"|"+FIRE), "one pack");
        StaffCasting.releaseStoredSpell(carriers.getFirst());
        h.assertTrue(shots(p).stream().filter(LargeFireball.class::isInstance).count() == 2, "two fireballs");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void timerThenCollision(GameTestHelper h) {
        var p = cast(h, 1, List.of(TIMER, DOUBLE, HIT, RUNE_DIGIT_5.getId(), ARROW));
        var timer = shots(p).getFirst();
        timer.setDeltaMovement(Vec3.ZERO);
        h.runAfterDelay(27, () -> {
            var nested = shots(p).stream().filter(e -> e.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)).findFirst().orElseThrow();
            h.assertTrue(payload(nested).equals(ARROW.toString()), "inner pack");
            h.assertTrue(shots(p).stream().filter(Arrow.class::isInstance).count() == 1, "timer arrow");
            StaffCasting.releaseStoredSpell(nested);
            h.assertTrue(shots(p).stream().filter(Arrow.class::isInstance).count() == 2, "collision arrow");
            shots(p).forEach(Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void mutualReference(GameTestHelper h) {
        var slots = List.of(RUNE_DIGIT_3.getId(), DOUBLE, HIT, RUNE_DIGIT_1.getId(), FIRE, ARROW);
        var expected = List.of(HIT, DOUBLE, HIT, FIRE, ARROW, FIRE, ARROW, DOUBLE, HIT, FIRE, ARROW);
        for (int i = 0; i < 2; i++) h.assertTrue(RuneProgram.root(slots, 4, null).runes().equals(expected), "reset digits");
        var p = cast(h, 4, slots);
        var roots = shots(p);
        h.assertTrue(roots.size() == 5, "five outer spells");
        h.assertTrue(roots.stream().anyMatch(e -> payload(e).equals(DOUBLE+"|"+HIT+"|"+FIRE+"|"+ARROW))
                && roots.stream().anyMatch(e -> payload(e).equals(FIRE.toString())), "independent siblings");
        roots.forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void fourPacksEightyBolts(GameTestHelper h) {
        var slots = List.of(RUNE_TRUE_STRIKE.getId(), RUNE_HOMING.getId(), SIX, SIX, SIX,
                HIT, DOUBLE, RUNE_SPLIT_TEN.getId(), BOLT, BOLT);
        h.assertTrue(RuneProgram.root(slots, 4, null).runes().size() == 22, "three separate copies");
        var p = cast(h, 4, slots);
        var carriers = shots(p);
        h.assertTrue(carriers.size() == 4, "four carriers");
        int count = 0;
        for (var carrier : carriers) {
            StaffCasting.releaseStoredSpell(carrier);
            count += 20;
            h.assertTrue(shots(p).stream().filter(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                    && e.getTags().contains(StaffCasting.TAG_TRUE_STRIKE)
                    && e.getTags().contains(StaffCasting.TAG_HOMING)).count() == count, "inherited effects " + count);
        }
        var data = p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get());
        h.assertTrue(StaffCasting.getManaCost(slots) == 845 && data.mana() == 5 && data.runes().equals(slots),
                "845 from 850 with Infinity, untouched slots");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    private static void wall(GameTestHelper h) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 11; y <= 15; y++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, y, 7)), Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static void observeBolts(GameTestHelper h, Player p, int delay, int expected) {
        var spawned = new ArrayList<Entity>();
        Consumer<EntityJoinLevelEvent> listener = event -> {
            var e = event.getEntity();
            if (e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                    && e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID())) spawned.add(e);
        };
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, listener);
        h.runAfterDelay(delay, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            shots(p).forEach(Entity::discard);
            spawned.forEach(Entity::discard);
            h.assertTrue(spawned.size() == expected, "expected " + expected + " spawned bolts, saw " + spawned.size());
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void naturalFourPackCollision(GameTestHelper h) {
        wall(h);
        var p = cast(h, 4, List.of(RUNE_TRUE_STRIKE.getId(), RUNE_HOMING.getId(), SIX, SIX, SIX,
                HIT, DOUBLE, RUNE_SPLIT_TEN.getId(), BOLT, BOLT));
        observeBolts(h, p, 10, 80);
    }

    @GameTest(template = "survival_qa_room")
    public static void lightBeamPacks(GameTestHelper h) {
        wall(h);
        var p = cast(h, 3, List.of(RUNE_LIGHTSABER_COLLISION.getId(), BOLT,
                RUNE_LIGHTSABER_TIMER.getId(), BOLT, RUNE_LIGHTSABER_EXPIRE.getId(), BOLT));
        observeBolts(h, p, 24, 3);
    }

    @GameTest(template = "survival_qa_room")
    public static void tntPacks(GameTestHelper h) {
        wall(h);
        var p = cast(h, 3, List.of(RUNE_HARMLESS.getId(), RUNE_TNT_COLLISION.getId(), BOLT,
                RUNE_TNT_TIMER.getId(), BOLT, RUNE_TNT_EXPIRE.getId(), BOLT));
        for (var e : shots(p)) e.setNoGravity(true);
        observeBolts(h, p, 65, 3);
    }

    @GameTest(template = "survival_qa_room")
    public static void autoRestartsAtFirstSlot(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        player.setNoGravity(true);
        var expensive = List.of(RUNE_AUTO_CAST.getId(), DOUBLE, RUNE_DIGIT_4.getId(), BOLT, ARROW);
        var gale = new ItemStack(GALE_STAFF.get());
        var full = new StaffData(160, (int)h.getLevel().getGameTime(), 0, 0, expensive);
        gale.set(ModDataComponents.STAFF_DATA.get(), full);
        player.setItemInHand(InteractionHand.MAIN_HAND, gale);
        h.assertTrue(StaffCasting.getManaCost(expensive) == 240
                && StaffCasting.performCast(h.getLevel(), player, InteractionHand.MAIN_HAND, gale,
                        full, expensive, 20, 1, new Vec3(0, 0, 1)) == 0
                && gale.getDamageValue() == 0 && shots(player).isEmpty(), "cannot pay for the digit on Gale");

        // Two spell slots per cast. Restart at the digit each time, including after cooldown.
        var stack = new ItemStack(CONDUIT_STAFF.get());
        var slots = List.of(RUNE_AUTO_CAST.getId(), RUNE_DIGIT_3.getId(), BOLT, ARROW);
        stack.enchant(h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        stack.enchant(h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), 2);
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(450, (int)h.getLevel().getGameTime(), 0, 0, slots));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        for (int tick = 1; tick <= 86; tick++) h.runAfterDelay(tick, player::tick);
        h.runAfterDelay(86, () -> {
            player.releaseUsingItem();
            h.assertTrue(stack.getDamageValue() == 2, "two payments");
        });
        observeBolts(h, player, 90, 2);
    }

    @GameTest(template = "survival_qa_room")
    public static void truncatedAndMissingPayload(GameTestHelper h) {
        var p = cast(h, 1, List.of(HIT, RUNE_HOMING.getId(), ARROW, BOLT));
        var root = shots(p).getFirst();
        h.assertTrue(payload(root).equals(RUNE_HOMING.getId()+"|"+ARROW), "stop at first counted spell");
        StaffCasting.releaseStoredSpell(root);
        h.assertTrue(shots(p).size() == 2 && shots(p).stream().anyMatch(e -> e instanceof Arrow
                && e.getTags().contains(StaffCasting.TAG_HOMING)), "modifiers in child");
        shots(p).forEach(Entity::discard);
        var empty = cast(h, 1, List.of(HIT, RUNE_DIGIT_10.getId()));
        var carrier = shots(empty).getFirst();
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(!carrier.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED), "no synthetic spell");
        carrier.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void limitsAndEmptySlots(GameTestHelper h) {
        var copy = List.of(RUNE_DIGIT_3.getId(), StaffData.EMPTY_SLOT, ARROW, BOLT);
        h.assertTrue(RuneProgram.root(copy, 3, null).runes().equals(List.of(ARROW, BOLT, ARROW)), "physical index");
        h.assertTrue(RuneProgram.root(List.of(RUNE_DIGIT_10.getId(), FIRE, BOLT), 1, null).runes().equals(List.of(FIRE)), "out of range");
        h.assertTrue(RuneProgram.root(List.of(HIT, DOUBLE, FIRE, ARROW, BOLT), 1, null).runes().equals(List.of(HIT, DOUBLE, FIRE, ARROW)), "no spill");
        var runes = new ArrayList<>(Collections.nCopies(80, ARROW));
        runes.addFirst(RUNE_CAST_EXHAUST.getId());
        h.assertTrue(RuneProgram.root(runes, 1, null).runes().size() == 81, "exhaust beyond 64");
        runes.set(0, DOUBLE);
        runes.addFirst(RUNE_CAST_TRIPLE.getId());
        runes.addFirst(RUNE_CAST_QUAD.getId());
        runes.addFirst(RUNE_CAST_OCTAL.getId());
        h.assertTrue(RuneProgram.root(runes, 1, null).runes().size() == 18, "1+1+2+3+7 plus four modifiers");
        var p = cast(h, 1, List.of(DOUBLE, ARROW));
        h.assertTrue(shots(p).size() == 1, "no repetition");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void frontBackOrderedPair(GameTestHelper h) {
        var pair = ref("rune_cast_front_back").getId();
        var slots = List.of(pair, BOLT, StaffData.EMPTY_SLOT, ARROW, FIRE);
        var p = cast(h, 1, slots);
        var fired = shots(p);
        var data = p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get());
        h.assertTrue(fired.size() == 2 && fired.stream().anyMatch(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                && e.getDeltaMovement().z > 0) && fired.stream().anyMatch(e -> e instanceof Arrow
                && e.getDeltaMovement().z < 0), "Forward bolt and rear arrow on the same tick");
        h.assertTrue(data.mana() == 800 - StaffCasting.getManaCost(slots) && data.runes().equals(slots)
                && StaffCasting.getManaCost(List.of(pair)) == 20, "One payment and reusable pair");
        fired.forEach(Entity::discard);

        p = cast(h, 1, List.of(pair, ARROW));
        h.assertTrue(shots(p).size() == 1 && shots(p).getFirst().getDeltaMovement().z > 0, "No free duplicate");
        shots(p).forEach(Entity::discard);
        p = cast(h, 1, List.of(pair, pair, ARROW, BOLT, ARROW, FIRE));
        h.assertTrue(shots(p).size() == 3 && shots(p).stream().filter(e -> e instanceof Arrow
                && e.getDeltaMovement().z > 0).count() == 2 && shots(p).stream().anyMatch(e ->
                e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT) && e.getDeltaMovement().z < 0), "Stacked pair");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void frontBackLayersAndSplit(GameTestHelper h) {
        var pair = ref("rune_cast_front_back").getId();
        var p = cast(h, 1, List.of(pair, RUNE_SPLIT_TWO.getId(), RUNE_REVERSE.getId(), ARROW, BOLT));
        var split = shots(p);
        h.assertTrue(split.size() == 4 && split.stream().filter(e -> e instanceof Arrow && e.getDeltaMovement().z < 0).count() == 2
                && split.stream().filter(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                && e.getDeltaMovement().z > 0).count() == 2, "Reverse swaps both complete split groups");
        split.forEach(Entity::discard);

        p = cast(h, 1, List.of(pair, ARROW, HIT, pair, BOLT, ARROW, FIRE));
        var carrier = shots(p).stream().filter(e -> !(e instanceof Arrow)).findFirst().orElseThrow();
        h.assertTrue(shots(p).size() == 2 && carrier.getDeltaMovement().z < 0, "Rear trigger is one position");
        shots(p).stream().filter(e -> e instanceof Arrow).forEach(Entity::discard);
        StaffCasting.releaseStoredSpell(carrier);
        var children = shots(p).stream().filter(e -> e != carrier).toList();
        h.assertTrue(children.size() == 2 && children.stream().anyMatch(e -> e instanceof Arrow && e.getDeltaMovement().z > 0)
                && children.stream().anyMatch(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                && e.getDeltaMovement().z < 0), "New pair relative to the carrier");
        shots(p).forEach(Entity::discard);
        String[] order = {"cast_front_back", "spark_collision", "magic_bolt", "arrow", "fireball"};
        h.assertTrue(preview(2, 2, order).equals(List.of(List.of()))
                && preview(3, 2, order).equals(List.of(List.of("cast_front_back")))
                && preview(4, 2, order).equals(List.of(List.of())), "Only the paired layer and positions");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void frontBackHitsBothSides(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var front = net.minecraft.world.entity.EntityType.COW.create(level);
        var rear = net.minecraft.world.entity.EntityType.COW.create(level);
        var center = p.getEyePosition().subtract(0, .6, 0);
        front.setPos(center.add(0, 0, 3));
        rear.setPos(center.add(0, 0, -3));
        for (var target : List.of(front, rear)) {
            target.setNoGravity(true);
            target.setNoAi(true);
            level.addFreshEntity(target);
        }
        var slots = List.of(ref("rune_cast_front_back").getId(), SPELL_RUNE.getId(), SPELL_RUNE.getId());
        var stack = new ItemStack(MASTER_STAFF.get());
        stack.set(ModDataComponents.STAFF_DATA.get(), new StaffData(800, (int)level.getGameTime(), 0, 0, slots));
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.setNoGravity(true);
        stack.use(level, p, InteractionHand.MAIN_HAND);
        int chant = ((StaffItem)stack.getItem()).chantDurationTicks(stack);
        for (int tick = 1; tick <= chant; tick++) h.runAfterDelay(tick, p::tick);
        h.runAfterDelay(chant + 1, () -> {
            h.assertTrue(front.getHealth() == 10 && rear.getHealth() == 10, "No damage before release");
            p.releaseUsingItem();
            h.assertTrue(front.getHealth() == 7 && rear.getHealth() == 7 && stack.getDamageValue() == 1,
                    "One charged release hits both targets, health " + front.getHealth() + "/" + rear.getHealth());
            front.discard();
            rear.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void frontBackAssistedAim(GameTestHelper h) {
        var slots = List.of(ref("rune_cast_front_back").getId(), BOLT, ARROW);
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var stack = new ItemStack(MASTER_STAFF.get());
        var data = new StaffData(800, (int) h.getLevel().getGameTime(), 0, 0, slots);
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var lock = java.util.UUID.randomUUID();
        var forward = new Vec3(0, .6, .8);
        var aimed = new Vec3(.1, .6, .8).normalize();
        StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack, data, slots, 60, 1,
                forward, List.of(new StaffTargeting.Aim(lock, aimed)), 32);
        var fired = shots(p);
        h.assertTrue(fired.size() == 2 && fired.stream().anyMatch(e -> lock.equals(Homing.target(e))
                && e.getDeltaMovement().normalize().dot(aimed) > .9999)
                && fired.stream().anyMatch(e -> e instanceof Arrow && Homing.target(e) == null
                && e.getDeltaMovement().normalize().dot(forward) < -.9999), "Rear shot ignores forward lock and reverses pitch");
        fired.forEach(Entity::discard);
        h.succeed();
    }

    private static List<List<String>> preview(int slot, int limit, String... types) {
        var ids = java.util.Arrays.stream(types).map(type -> type.isEmpty() ? StaffData.EMPTY_SLOT
                : type.equals("spark") ? SPELL_RUNE.getId() : ref("rune_" + type).getId()).toList();
        return ProjectileModifiers.forSlot(ids, limit, slot).stream()
                .map(mods -> mods.stream().map(m -> m.getModifierType()).toList()).toList();
    }

    @GameTest(template = "survival_qa_room")
    public static void projectileTooltipPhysicalSlots(GameTestHelper h) {
        String[] runes = {"damage_boost", "magic_arrow", "", "tool_pickaxe_diamond", "homing", "homing_5",
                "damage_boost", "magic_arrow", "speed_boost"};
        h.assertTrue(preview(1, 2, runes).equals(List.of(List.of("damage_boost"))), "First occurrence");
        h.assertTrue(preview(7, 2, runes).equals(List.of(List.of("damage_boost","homing_5","damage_boost"))), "Second occurrence");
        h.assertTrue(preview(7, 1, runes).isEmpty(), "Cast limit");
        h.assertTrue(preview(3, 1, "cast_double", "spark", "wave", "icicle").equals(List.of(List.of("wave"))), "Multicast");
        h.assertTrue(preview(2, 2, "digit_2", "damage_boost", "magic_arrow").equals(
                List.of(List.of("damage_boost"), List.of("damage_boost","damage_boost"))), "Repeated digit read");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void projectileTooltipTriggerScope(GameTestHelper h) {
        String[] runes = {"damage_boost", "wave", "homing", "magic_arrow_collision", "speed_boost", "icicle", "magic_arrow"};
        h.assertTrue(preview(3, 2, runes).equals(List.of(List.of("damage_boost","wave","homing"))), "Carrier");
        h.assertTrue(preview(5, 2, runes).equals(List.of(List.of("homing","speed_boost"))), "Payload tags only");
        h.assertTrue(preview(6, 2, runes).equals(preview(3, 2, runes)), "Resume parent");
        h.assertTrue(preview(4, 1, "eternal","periodic","spark","split_two","magic_arrow").equals(
                List.of(List.of("split_two"))), "Periodic payload");
        h.assertTrue(preview(5, 1, "wave","spark_collision","split_two","magic_arrow_timer","gravity","icicle")
                .equals(List.of(List.of("gravity"))), "Nested payload");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void projectileTooltipEffectiveModifiers(GameTestHelper h) {
        h.assertTrue(preview(6, 1, "split_two","split_ten","orbit_2","orbit_5","delegate","delegate_3","magic_arrow")
                .equals(List.of(List.of("split_ten","orbit_5","delegate_3"))), "Strongest group");
        h.assertTrue(preview(6, 1, "speed_boost","wave","periodic","gravity","cooldown_reduce","auto_cast","lightsaber")
                .equals(List.of(List.of("wave"))), "Instant saber");
        h.assertTrue(preview(4, 1, "no_gravity","gravity","charge_reduce","extra_mana","icicle")
                .equals(List.of(List.of("gravity"))), "Last gravity and staff-only effects");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void inventoryShotGroups(GameTestHelper h) {
        var slots = List.of(ref("rune_damage_boost").getId(), ARROW, StaffData.EMPTY_SLOT,
                ref("rune_homing_5").getId(), ARROW, HIT, ref("rune_speed_boost").getId(), BOLT, FIRE);
        var groups = ProjectileModifiers.forCast(slots, 3);
        h.assertTrue(groups.size() == 4, "Two arrows, a carrier and its child, no spare fireball");
        h.assertTrue(groups.get(0).spell() == groups.get(1).spell() && groups.get(0).modifiers().size() == 1
                && groups.get(1).modifiers().size() == 2, "Separate launches of the same spell");
        h.assertTrue(groups.get(2).spell().isTrigger() && groups.get(3).modifiers().stream()
                .map(m -> m.getModifierType()).toList().equals(List.of("homing_5", "speed_boost")), "Inherited modifiers");
        h.succeed();
    }

    private static ResourceLocation reverseDigit(int n) {
        return ref("rune_digit_reverse_" + n).getId();
    }

    @GameTest(template = "survival_qa_room")
    public static void reverseDigitPhysicalRead(GameTestHelper h) {
        for (int n = 1; n <= 10; n++) {
            var slots = List.of(reverseDigit(n), BOLT, ARROW, FIRE, BOLT, ARROW, FIRE, BOLT, ARROW, FIRE);
            var sources = new ArrayList<Integer>();
            RuneProgram.orderedReads(slots, 30, sources);
            var expected = new ArrayList<Integer>();
            for (int i = 10 - n; i > 0; i--) expected.add(i);
            for (int i = 1; i < 10; i++) expected.add(i);
            h.assertTrue(sources.equals(expected) && StaffCasting.getManaCost(List.of(reverseDigit(n)))
                    == StaffCasting.getManaCost(List.of(ref("rune_digit_" + n).getId())), "reverse " + n);
        }
        h.assertTrue(RuneProgram.expand(List.of(reverseDigit(2), BOLT, StaffData.EMPTY_SLOT, ARROW, FIRE), null)
                .equals(List.of(ARROW, BOLT, BOLT, ARROW, FIRE)), "count empty slots");
        h.assertTrue(RuneProgram.expand(List.of(reverseDigit(4), FIRE, ARROW), null)
                .equals(List.of(FIRE, ARROW)), "out of bounds");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void mixedDigitReadersResumeAndReset(GameTestHelper h) {
        var slots = List.of(reverseDigit(1), BOLT, RUNE_DIGIT_1.getId(), ARROW);
        for (int n = 0; n < 2; n++) {
            h.assertTrue(RuneProgram.expand(slots, null).equals(List.of(ARROW, BOLT, ARROW, BOLT, BOLT, ARROW)),
                    "restore direction after mutually referencing digits");
        }
        h.assertTrue(RuneProgram.expand(List.of(reverseDigit(1), reverseDigit(1), FIRE), null)
                .equals(List.of(FIRE, FIRE, FIRE)), "distinct identical reverse slots");
        for (int seed = 0; seed < 12; seed++) {
            var reads = RuneProgram.expand(List.of(reverseDigit(1), BOLT, FIRE, ARROW),
                    net.minecraft.util.RandomSource.create(seed));
            h.assertTrue(reads.size() == 6 && Collections.indexOfSubList(reads, List.of(ARROW, FIRE, BOLT)) >= 0,
                    "shuffle preserves physical reverse order");
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void reverseUsesCapacityAndTriggerPayload(GameTestHelper h) {
        // The master staff has ten slots even when the saved list omits six empty ones.
        var tnt = RUNE_TNT.getId();
        var slots = List.of(reverseDigit(7), tnt, HIT, BOLT);
        var p = cast(h, 2, slots);
        var stack = p.getMainHandItem();
        var after = stack.get(ModDataComponents.STAFF_DATA.get());
        h.assertTrue(after.runes().get(1).equals(StaffData.EMPTY_SLOT) && after.runes().get(2).equals(HIT)
                && after.mana() == 800 - StaffCasting.getManaCost(slots), "only pay for original slots");
        var shots = shots(p);
        h.assertTrue(shots.size() == 2 && shots.stream().anyMatch(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT))
                && shots.stream().anyMatch(e -> payload(e).equals(tnt.toString())), "bolt then carrier with TNT");
        var staff = (StaffItem) stack.getItem();
        var full = staff.physicalSlots(stack, slots);
        var view = ProjectileModifiers.forCast(full, 2);
        h.assertTrue(view.size() == 3 && view.get(0).spell() == com.hkin.programmable_staff.item.SpellRuneItem.resolve(BOLT)
                && view.get(1).spell().isTrigger() && view.get(2).spell().definition().kind().equals("tnt"),
                "inventory preview and live cast agree");
        stack.set(ModDataComponents.STAFF_DATA.get(), after.withUpgradeCount(1));
        h.assertTrue(staff.physicalSlots(stack, slots).size() == 11, "upgrade includes new empty slot");
        shots.forEach(Entity::discard);
        h.succeed();
    }

    private static ResourceLocation letter(String name) {
        return ref("rune_" + name).getId();
    }

    @GameTest(template = "survival_qa_room")
    public static void greekAlphaAndInactiveSigma(GameTestHelper h) {
        var sigma = letter("sigma");
        h.assertTrue(RuneProgram.expand(List.of(sigma), null).isEmpty()
                && StaffCasting.getManaCost(List.of(sigma)) == 0, "Sigma reserved");
        var slots = List.of(sigma, letter("alpha"), StaffData.EMPTY_SLOT, ARROW, BOLT);
        var p = cast(h, 1, slots);
        h.assertTrue(shots(p).size() == 2 && shots(p).stream().allMatch(Arrow.class::isInstance),
                "Alpha can copy the first spell before it fires");
        shots(p).forEach(Entity::discard);
        h.assertTrue(preview(2, 1, "damage_boost","alpha","arrow").equals(
                List.of(List.of("damage_boost","damage_boost"))), "Alpha copies a leading modifier");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void gammaCopyAndNormalConsumption(GameTestHelper h) {
        var gamma = letter("gamma");
        var hole = RUNE_BLACK_HOLE.getId();
        var key = ModDataComponents.STAFF_DATA.get();
        var slots = List.of(gamma, FIRE, hole);
        var p = cast(h, 1, slots);
        var data = p.getMainHandItem().get(key);
        h.assertTrue(shots(p).size() == 2 && shots(p).stream().anyMatch(LargeFireball.class::isInstance)
                && shots(p).stream().anyMatch(e -> e.getType() == com.hkin.programmable_staff.entity.ModEntities.BLACK_HOLE.get())
                && data.runes().equals(slots) && data.mana() == 800 - StaffCasting.getManaCost(slots),
                "Gamma + fireball + hole pays the entire loadout but keeps the copied hole");
        shots(p).forEach(Entity::discard);
        p = cast(h, 2, slots);
        h.assertTrue(shots(p).size() == 3 && p.getMainHandItem().get(key).runes()
                .equals(List.of(gamma, FIRE, StaffData.EMPTY_SLOT)), "normal read spends the original once");
        shots(p).forEach(Entity::discard);
        p = cast(h, 1, List.of(gamma, hole));
        h.assertTrue(shots(p).size() == 2 && p.getMainHandItem().get(key).runes().equals(List.of(gamma, StaffData.EMPTY_SLOT)),
                "copy does not consume the real shot budget");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void gammaRequiresFullManaEvenWithInfinity(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var key = ModDataComponents.STAFF_DATA.get();
        var stack = new ItemStack(MASTER_STAFF.get());
        stack.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var slots = List.of(letter("gamma"), FIRE, RUNE_TNT.getId());
        int now = (int) level.getGameTime();
        int cost = StaffCasting.getManaCost(slots);
        h.assertTrue(cost == StaffCasting.getManaCost(List.of(FIRE)) + 35 + 5, "whole installed cost");
        var low = new StaffData(cost - 1, now, 0, 0, slots);
        stack.set(key, low);
        h.assertTrue(StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, low, slots, 60, 1) == 0
                && low.equals(stack.get(key)) && stack.getDamageValue() == 0 && shots(p).isEmpty(), "one mana short");
        var ready = new StaffData(cost, now, 0, 0, slots);
        stack.set(key, ready);
        StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, ready, slots, 60, 2);
        h.assertTrue(shots(p).size() == 3 && stack.get(key).runes().equals(slots)
                && stack.get(key).mana() == 0 && stack.getDamageValue() == 1, "Infinity protects normal reads too");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void tauCopiesTwoWithoutStealingPayload(GameTestHelper h) {
        var slots = List.of(letter("tau"), StaffData.EMPTY_SLOT, HIT, BOLT, FIRE);
        var p = cast(h, 1, slots);
        var list = shots(p);
        h.assertTrue(list.size() == 2 && list.stream().filter(e -> payload(e).equals(BOLT.toString())).count() == 1
                && list.stream().noneMatch(LargeFireball.class::isInstance),
                "copied spark is a ray, copied bolt and real carrier fire, real bolt is packed");
        var carrier = list.stream().filter(e -> payload(e).equals(BOLT.toString())).findFirst().orElseThrow();
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(shots(p).size() == 3, "original trigger still releases its own bolt");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void muPhiOmegaHaveSeparateTargets(GameTestHelper h) {
        var split = RUNE_SPLIT_TWO.getId();
        for (var name : List.of("mu", "phi", "omega")) {
            var slots = List.of(letter(name), ARROW, split, BOLT);
            var p = cast(h, 1, slots);
            var list = shots(p);
            int arrows = switch (name) { case "mu","phi" -> 2; default -> 3; };
            int bolts = switch (name) { case "mu" -> 0; case "phi" -> 1; default -> 2; };
            h.assertTrue(list.stream().filter(Arrow.class::isInstance).count() == arrows
                    && list.stream().filter(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)).count() == bolts
                    && list.size() == arrows + bolts, "wrong target set " + name + " shots=" + list.size());
            h.assertTrue(ProjectileModifiers.forCast(slots, 1).stream().mapToInt(ProjectileModifiers.Shot::count).sum()
                    == list.size(), "preview matches launch " + name);
            shots(p).forEach(Entity::discard);
        }
        var field = ref("rune_supernova").getId();
        h.assertTrue(RuneProgram.root(List.of(letter("phi"), BOLT, field), 1, null).runes().size() == 2,
                "Phi excludes major spells");
        h.assertTrue(RuneProgram.root(List.of(letter("omega"), BOLT, field), 1, null).runes().stream()
                .anyMatch(id -> GreekCopies.isCopy(id) && GreekCopies.spell(id).isExperimental()),
                "Omega includes major spells");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void zetaOffhandBorrowAndManualCast(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var key = ModDataComponents.STAFF_DATA.get();
        var staff = new ItemStack(APPRENTICE_STAFF.get());
        var source = new ItemStack(APPRENTICE_STAFF.get());
        var slots = List.of(letter("zeta"));
        int tick = (int) h.getLevel().getGameTime();
        var ready = new StaffData(100, tick, 0, 0, slots);
        staff.set(key, ready);
        p.setItemInHand(InteractionHand.MAIN_HAND, staff);
        h.assertTrue(StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, staff, ready, slots, 60, 1) == 0
                && ready.equals(staff.get(key)) && staff.getDamageValue() == 0, "no source, no payment");
        source.set(key, new StaffData(2, tick, tick + 80, 0, List.of(RUNE_TNT.getId())));
        source.setDamageValue(12);
        var before = source.copy();
        p.setItemInHand(InteractionHand.OFF_HAND, source);
        var item = (StaffItem) staff.getItem();
        staff.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.isUsingItem(), "Zeta alone may begin a chant");
        item.releaseUsing(staff, h.getLevel(), p, item.getUseDuration(staff, p) - item.chantDurationTicks(staff));
        p.stopUsingItem();
        h.assertTrue(shots(p).size() == 1 && shots(p).getFirst() instanceof net.minecraft.world.entity.item.PrimedTnt
                && ItemStack.matches(source, before) && staff.getDamageValue() == 1
                && staff.get(key).mana() == 100 - StaffCasting.getManaCost(slots), "Zeta preserves the entire other staff");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void zetaSnapshotsAtLaunch(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var key = ModDataComponents.STAFF_DATA.get();
        var held = new ItemStack(MASTER_STAFF.get());
        var slots = List.of(HIT, letter("zeta"), BOLT);
        var data = new StaffData(800, (int)h.getLevel().getGameTime(), 0, 0, slots);
        held.set(key, data);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        var source = new ItemStack(MASTER_STAFF.get());
        source.set(key, new StaffData(0, 0, 0, 0, List.of(ARROW)));
        p.getInventory().setItem(15, source);
        StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, held, data, slots, 60, 1);
        var carrier = shots(p).getFirst();
        source.set(key, new StaffData(0, 0, 0, 0, List.of(FIRE)));
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(shots(p).stream().anyMatch(Arrow.class::isInstance)
                && shots(p).stream().noneMatch(LargeFireball.class::isInstance)
                && shots(p).stream().anyMatch(e -> e.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)),
                "borrowed copy and original payload survive switching the donor");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void lettersShareOneReadAcrossDigits(GameTestHelper h) {
        var first = RUNE_DIGIT_1.getId();
        for (var name : List.of("alpha", "gamma", "tau", "phi", "omega")) {
            var slots = List.of(first, letter(name), reverseDigit(1), ARROW);
            var program = RuneProgram.expand(slots, null);
            h.assertTrue(program.size() == 4 && GreekCopies.isCopy(program.getFirst())
                    && program.subList(1, 4).equals(List.of(ARROW, ARROW, ARROW)), "first visit wins " + name);
            h.assertTrue(ProjectileModifiers.forCast(slots, 3).size() == 4, "preview " + name);
            for (int seed = 0; seed < 8; seed++) {
                var shuffled = RuneProgram.expand(slots, net.minecraft.util.RandomSource.create(seed));
                h.assertTrue(shuffled.size() == 4 && shuffled.stream().filter(GreekCopies::isCopy).count() == 1,
                        "shuffled outer reader " + name);
            }
        }
        var mu = preview(3, 2, "digit_1", "mu", "damage_boost", "arrow");
        h.assertTrue(mu.equals(List.of(List.of("damage_boost", "damage_boost"),
                List.of("damage_boost", "damage_boost", "damage_boost"))), "only the original modifier repeats");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void identicalLetterSlotsResetEachCast(GameTestHelper h) {
        var omega = letter("omega");
        var slots = List.of(omega, RUNE_DIGIT_1.getId(), omega, ARROW);
        for (int round = 0; round < 2; round++) {
            var p = cast(h, 2, slots);
            h.assertTrue(shots(p).size() == 4 && shots(p).stream().allMatch(Arrow.class::isInstance),
                    "two different Omega slots and two ordinary arrows, round " + round);
            shots(p).forEach(Entity::discard);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void packedLetterIsNotReplayedOnReturn(GameTestHelper h) {
        var slots = List.of(HIT, RUNE_DIGIT_3.getId(), letter("gamma"), ARROW);
        var p = cast(h, 2, slots);
        var carrier = shots(p).stream().filter(e -> !(e instanceof Arrow)).findFirst().orElseThrow();
        h.assertTrue(shots(p).size() == 2, "Gamma already packed, resume with one ordinary arrow");
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(shots(p).stream().filter(Arrow.class::isInstance).count() == 3,
                "one packed copy, one packed original, one resumed original");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void digitsBorrowOnlyOncePerZetaSlot(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        var key = ModDataComponents.STAFF_DATA.get();
        var source = new ItemStack(APPRENTICE_STAFF.get());
        source.set(key, new StaffData(0, 0, 0, 0, List.of(RUNE_TNT.getId())));
        var before = source.copy();
        p.setItemInHand(InteractionHand.OFF_HAND, source);
        var staff = new ItemStack(MASTER_STAFF.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, staff);
        var slots = List.of(RUNE_DIGIT_1.getId(), letter("zeta"), reverseDigit(7), ARROW);
        var data = new StaffData(800, (int)h.getLevel().getGameTime(), 0, 0, slots);
        staff.set(key, data);
        StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, staff, data, slots, 60, 3);
        h.assertTrue(shots(p).size() == 4 && shots(p).stream()
                .filter(net.minecraft.world.entity.item.PrimedTnt.class::isInstance).count() == 1
                && ItemStack.matches(source, before), "Zeta borrows once and keeps its donor intact");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "greek_copies")
    public static void greekCopiesDoNotRecurse(GameTestHelper h) {
        var slots = List.of(letter("alpha"), letter("gamma"), letter("tau"), letter("omega"),
                letter("phi"), letter("mu"), letter("zeta"), letter("sigma"), ARROW);
        var p = cast(h, 1, slots);
        h.assertTrue(shots(p).size() == 6 && shots(p).stream().allMatch(Arrow.class::isInstance),
                "copies exclude letters and Zeta ignores its own wand");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void inventoryCopyAndSplit(GameTestHelper h) {
        var slots = List.of(ARROW, ref("rune_split_three").getId(), ref("rune_alpha").getId(), BOLT);
        var groups = ProjectileModifiers.forCast(slots, 2);
        h.assertTrue(groups.size() == 3 && groups.get(0).count() == 1 && groups.get(1).count() == 3
                && groups.get(1).spell() == groups.get(0).spell() && groups.get(2).count() == 3, "Split and Alpha");
        h.assertTrue(ProjectileModifiers.forCast(List.of(ref("rune_damage_boost").getId()), 1).isEmpty(), "No projectile");
        h.succeed();
    }
}
