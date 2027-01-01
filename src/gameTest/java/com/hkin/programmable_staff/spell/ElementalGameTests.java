package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

import static com.hkin.programmable_staff.item.ModItems.*;
import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public class ElementalGameTests {
    private static BlockPos guarded;
    private static int denials;

    @SubscribeEvent
    public static void denyRemoval(BlockEvent.BreakEvent event) {
        if (event.getPos().equals(guarded)) {
            ++denials;
            event.setCanceled(true);
        }
    }

    private record Family(List<DeferredItem<Item>> runes, List<Item> recipe, EntityType<?> type,
                          int mana, int chant, int lifetime, int damage, double speed) {}

    private static List<Item> ring(Item corner, Item side) {
        return List.of(corner, side, corner, side, BLANK_RUNE.get(), side, corner, side, corner);
    }

    private static List<Family> families() {
        return List.of(
                new Family(List.of(RUNE_MINI_MAGIC_BOLT, RUNE_MINI_MAGIC_BOLT_COLLISION,
                        RUNE_MINI_MAGIC_BOLT_TIMER, RUNE_MINI_MAGIC_BOLT_EXPIRE),
                        ring(Items.PAPER, Items.LAPIS_LAZULI), ModEntities.MINI_MAGIC_BOLT.get(), 10, 5, 50, 2, 1.85),
                new Family(List.of(RUNE_ICICLE, RUNE_ICICLE_COLLISION, RUNE_ICICLE_TIMER, RUNE_ICICLE_EXPIRE),
                        ring(Items.SNOWBALL, Items.AMETHYST_SHARD),
                        ModEntities.ICICLE.get(), 20, 5, 40, 6, 2.1),
                new Family(List.of(RUNE_BLACK_HOLE, RUNE_BLACK_HOLE_COLLISION, RUNE_BLACK_HOLE_TIMER, RUNE_BLACK_HOLE_EXPIRE),
                        ring(Items.ENDER_PEARL, Items.OBSIDIAN),
                        ModEntities.BLACK_HOLE.get(), 50, 10, 60, 8, .36));
    }

    private static Player caster(GameTestHelper h, int y) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4.5, y, 3.5)), 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MASTER_STAFF.get()));
        return p;
    }

    private static List<ElementalProjectile> shots(Player p) {
        return p.level().getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(18),
                e -> e.isAlive() && e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID()));
    }

    private static ElementalProjectile cast(GameTestHelper h, Player p, ResourceLocation... runes) {
        var slots = List.of(runes);
        var stack = p.getMainHandItem();
        var data = new StaffData(800, (int) h.getLevel().getGameTime(), 0, 0, slots);
        int cooldown = StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack,
                data, slots, 60, 1, new Vec3(0, 0, 1));
        h.assertTrue(cooldown == 60 && stack.get(ModDataComponents.STAFF_DATA.get()).mana()
                == 800 - StaffCasting.getManaCost(slots), "one mana payment for " + slots);
        return shots(p).getFirst();
    }

    private static Cow target(GameTestHelper h, Vec3 feet) {
        Cow cow = EntityType.COW.create(h.getLevel());
        cow.moveTo(feet);
        cow.setNoAi(true);
        cow.setNoGravity(true);
        h.getLevel().addFreshEntity(cow);
        return cow;
    }

    @GameTest(template = "survival_qa_room")
    public static void twelveRecipesAndSpellStats(GameTestHelper h) {
        var level = h.getLevel();
        var catalysts = List.of(Items.FLINT, Items.CLOCK, Items.SCULK);
        for (var f : families()) {
            var p = caster(h, 18);
            for (int i = 0; i < 4; ++i) {
                var rune = f.runes.get(i);
                List<Item> items = i == 0 ? f.recipe : List.of(f.runes.getFirst().get(), catalysts.get(i - 1));
                var input = CraftingInput.of(i == 0 ? 3 : 2, i == 0 ? 3 : 1, items.stream().map(ItemStack::new).toList());
                var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
                var stack = recipe.value().assemble(input, level.registryAccess());
                String id = rune.getId().getPath();
                h.assertTrue(stack.is(rune.get()) && stack.getCount() == 1 && creativeItems().anyMatch(item -> item == rune.get()), "recipe/tab " + id);
                var slots = List.of(rune.getId());
                h.assertTrue(StaffCasting.getManaCost(slots) == f.mana + (i == 0 ? 0 : 5) && StaffCasting.getChantTicks(slots, 1) == 10 + f.chant,
                        "cost and chant " + id);
                var lines = new ArrayList<Component>();
                rune.get().appendHoverText(stack, Item.TooltipContext.of(level), lines, TooltipFlag.NORMAL);
                if (f.type == ModEntities.BLACK_HOLE.get()) h.assertTrue(lines.getLast().getStyle().getColor() != null,
                        "all black hole variants warn about terrain");
                ElementalProjectile shot = cast(h, p, rune.getId());
                h.assertTrue(shot.getType() == f.type && Math.abs(shot.getDeltaMovement().length() - f.speed) < .001
                        && shot.isNoGravity() != shot.isIce(), "flight " + id);
                h.assertTrue(StaffCasting.intTagValue(shot, StaffCasting.TAG_EXTRA_DAMAGE_PREFIX, -1) == f.damage
                        && StaffCasting.intTagValue(shot, StaffCasting.TAG_LIFETIME_PREFIX, -1) == f.lifetime, "stats " + id);
                h.assertTrue(((com.hkin.programmable_staff.item.SpellRuneItem) rune.get()).isTrigger() == (i != 0), "trigger " + id);
                shot.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void miniBoltTravelsAndSplits(GameTestHelper h) {
        var p = caster(h, 22);
        var shot = cast(h, p, RUNE_MINI_MAGIC_BOLT.getId());
        Cow mob = target(h, shot.position().add(0, -.6, 3));
        float hp = mob.getHealth();
        shot.tick();
        h.assertTrue(shot.isAlive() && mob.getHealth() == hp, "not an instant beam");
        shot.tick();
        h.assertTrue(shot.isRemoved() && mob.getHealth() == hp - 2, "two damage on impact");
        mob.discard();
        cast(h, p, RUNE_SPLIT_TEN.getId(), RUNE_HOMING.getId(), RUNE_MINI_MAGIC_BOLT.getId());
        var split = shots(p);
        h.assertTrue(split.size() == 10 && split.stream().allMatch(e -> e.getTags().contains(StaffCasting.TAG_HOMING)),
                "ten guided shots");
        split.forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void iceFanReachesSecondRow(GameTestHelper h) {
        var p = caster(h, 26);
        var shot = cast(h, p, RUNE_ICICLE.getId());
        Cow front = target(h, shot.position().add(0, -.60, 2.7));
        Cow back = target(h, shot.position().add(0, -.60, 5.2));
        shot.tick();
        h.assertTrue(shot.getDeltaMovement().y < 0, "light drop");
        shot.tick();
        var shards = shots(p);
        h.assertTrue(front.getHealth() == front.getMaxHealth() - 6 && front.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "front target damage and slow");
        h.assertTrue(shot.isRemoved() && shards.size() == 3 && shards.stream().allMatch(ElementalProjectile::isShard),
                "three ice fragments");
        h.assertTrue(shards.stream().filter(e -> e.getDeltaMovement().x < -.25).count() == 1
                && shards.stream().filter(e -> e.getDeltaMovement().x > .25).count() == 1, "fan, not a line");
        for (var shard : shards) for (int i = 0; i < 4 && shard.isAlive(); i++) shard.tick();
        h.assertTrue(front.getHealth() == front.getMaxHealth() - 6 && back.getHealth() == back.getMaxHealth() - 2
                && back.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "shards skip the first victim and hit the second");
        h.assertTrue(shots(p).size() == 2, "no recursive shattering");
        shots(p).forEach(Entity::discard);
        front.discard();
        back.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void movingWellConsumesOnlyContactedTerrain(GameTestHelper h) {
        var p = caster(h, 30);
        var level = h.getLevel();
        var shot = cast(h, p, RUNE_BLACK_HOLE.getId());
        var wall = BlockPos.containing(shot.position()).south(2);
        var chest = wall.above();
        var rock = wall.east();
        var edge = wall.south(2).east();
        var next = wall.south();
        var obsidian = wall.west();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(rock, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(edge, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(next, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(obsidian, Blocks.OBSIDIAN.defaultBlockState());
        for (int i = 0; i < 10 && shot.isAlive(); i++) shot.tick();
        h.assertTrue(shot.isAlive() && level.isEmptyBlock(wall) && level.isEmptyBlock(next)
                && shot.getZ() > next.getZ(), "well tunnels through two layers and stays alive");
        shot.discard();
        h.assertTrue(level.getBlockState(chest).is(Blocks.CHEST) && level.getBlockState(rock).is(Blocks.BEDROCK)
                && level.getBlockState(obsidian).is(Blocks.OBSIDIAN) && level.getBlockState(edge).is(Blocks.DIRT),
                "containers, unbreakable, blast-resistant and distant blocks remain");
        for (var pos : List.of(wall, chest, rock, edge, next, obsidian)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void protectedAndHarmlessWells(GameTestHelper h) {
        for (var modifier : List.of(RUNE_NO_BLAST, RUNE_HARMLESS)) {
            var p = caster(h, modifier == RUNE_NO_BLAST ? 34 : 38);
            var level = h.getLevel();
            var shot = cast(h, p, modifier.getId(), RUNE_BLACK_HOLE.getId());
            var wall = BlockPos.containing(shot.position()).south(2);
            for (var pos : BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 1, 0)))
                level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
            Cow cow = target(h, Vec3.atCenterOf(wall).add(0, -.5, 1.5));
            Vec3 before = cow.position();
            for (int i = 0; i < 10; i++) {
                level.tickNonPassenger(shot);
                h.assertTrue(cow.getBoundingBox().minZ >= wall.getZ() + 1 - 1.0E-5, "early pull respects wall");
            }
            h.assertTrue(shot.isAlive() && shot.getZ() < wall.getZ() && cow.getHealth() == cow.getMaxHealth()
                    && level.getBlockState(wall).is(Blocks.STONE_BRICKS), "wall holds well without early damage");
            for (int i = 10; i < 60 && shot.isAlive(); i++) {
                level.tickNonPassenger(shot);
                h.assertTrue(cow.getBoundingBox().minZ >= wall.getZ() + 1 - 1.0E-5, "held target respects wall");
            }
            h.assertTrue(shot.isRemoved() && shot.tickCount == 60 && level.getBlockState(wall).is(Blocks.STONE_BRICKS),
                    "protected terrain after expiry");
            if (modifier == RUNE_HARMLESS) {
                h.assertTrue(cow.getHealth() == cow.getMaxHealth() && cow.position().equals(before) && cow.getDeltaMovement().lengthSqr() == 0, "fully harmless");
            } else {
                h.assertTrue(cow.getHealth() == cow.getMaxHealth() - 8, "damage with no blast " + cow.getHealth());
                h.assertTrue(cow.getZ() < before.z - .25, "pull reaches the protected wall");
            }
            cow.discard();
            for (var pos : BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 1, 0)))
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void denseVolleyKeepsLiveCollisionTargets(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 124);
        var probe = cast(h, p, RUNE_ICICLE.getId());
        var anchor = probe.position();
        for (int i = 0; i < 63; i++) {
            var shot = new ElementalProjectile(ModEntities.ICICLE.get(), level);
            shot.setPos(anchor);
            shot.setOwner(p);
            level.addFreshEntity(shot);
        }
        var box = probe.getBoundingBox().inflate(2);
        java.util.function.Supplier<List<Entity>> indexed = () ->
                com.hkin.programmable_staff.entity.SpellCandidates.find(level, probe, box, Entity::isPickable);
        java.util.function.Supplier<List<Entity>> vanilla = () -> level.getEntities(probe, box, Entity::isPickable);
        h.assertTrue(indexed.get().equals(vanilla.get()), "original collision order");
        var first = target(h, anchor.add(0, 0, 1));
        var second = target(h, anchor.add(0, 0, 1.5));
        h.assertTrue(indexed.get().equals(vanilla.get()) && indexed.get().contains(first), "new target");
        first.discard();
        second.setPos(anchor.add(3, 0, 0));
        h.assertTrue(indexed.get().equals(vanilla.get()) && !indexed.get().contains(second), "removed and moved targets");
        second.setPos(anchor.add(0, 0, 1));
        h.assertTrue(indexed.get().equals(vanilla.get()) && indexed.get().contains(second), "target returned");
        h.assertTrue(level.getEntities(probe, box, e -> e instanceof ElementalProjectile).size() == 63,
                "arbitrary projectile queries still include siblings");
        probe.setDeltaMovement(0, 0, 2);
        level.tickNonPassenger(probe);
        h.assertTrue(probe.isRemoved() && second.getHealth() == 4, "a real ice shot hits through the swarm: " + second.getHealth() + " removed " + probe.isRemoved());
        second.discard();
        for (var e : level.getEntitiesOfClass(ElementalProjectile.class, box.inflate(1))) e.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void overlappingCoresShareContactClock(GameTestHelper h) {
        var p = caster(h, 106);
        var first = cast(h, p, RUNE_SPLIT_TEN.getId(), RUNE_BLACK_HOLE.getId());
        var group = shots(p);
        var center = first.position().add(0, 0, 3);
        Cow victim = target(h, center.add(0, -.6, 0));
        for (var well : group) {
            well.setPos(center);
            well.setDeltaMovement(Vec3.ZERO);
            h.getLevel().tickNonPassenger(well);
        }
        h.assertTrue(victim.getHealth() == 8 && group.size() == 10, "ten overlapping cores share one pulse");
        group.subList(1, group.size()).forEach(Entity::discard);
        h.runAfterDelay(8, () -> h.assertTrue(victim.getHealth() == 8, "no damage between pulses"));
        h.runAfterDelay(13, () -> {
            h.assertTrue(victim.getHealth() == 6 && first.isAlive(), "continued contact after ten ticks");
            first.discard();
            victim.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void harmlessCoreAndFastContact(GameTestHelper h) {
        for (var modifier : List.of(RUNE_HARMLESS, RUNE_NO_BLAST)) {
            var p = caster(h, modifier == RUNE_HARMLESS ? 112 : 118);
            var shot = cast(h, p, modifier.getId(), RUNE_BLACK_HOLE.getId());
            Cow direct = target(h, shot.position().add(0, -.6, 1.8));
            shot.setDeltaMovement(0, 0, 4);
            h.getLevel().tickNonPassenger(shot);
            h.assertTrue(shot.isAlive() && direct.getHealth() == (modifier == RUNE_HARMLESS ? 10 : 8),
                    "swept core respects harmless and preserves no-blast damage");
            shot.discard();
            direct.discard();
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void contactAndImplosionAreSeparate(GameTestHelper h) {
        var p = caster(h, 42);
        var shot = cast(h, p, RUNE_LIFETIME_REDUCE.getId(), RUNE_TRUE_STRIKE.getId(), RUNE_BLACK_HOLE.getId());
        Cow direct = target(h, shot.position().add(0, -.6, 2.7));
        Cow near = target(h, shot.position().add(-2.3, -.6, 2.6));
        near.setNoAi(false); // Only the well is ticked here. Keep this target at the edge.
        Cow far = target(h, shot.position().add(4.6, -.6, 2.6));
        for (int i = 0; i < 9 && shot.isAlive(); i++) h.getLevel().tickNonPassenger(shot);
        h.assertTrue(shot.isAlive() && shot.getZ() > direct.getZ() - 1 && direct.getHealth() == direct.getMaxHealth() - 2
                && near.getHealth() == near.getMaxHealth(), "only the core deals early damage, once per contact interval: "+direct.getHealth()+"/"+near.getHealth());
        h.getLevel().tickNonPassenger(shot);
        h.assertTrue(shot.isRemoved() && direct.getHealth() == direct.getMaxHealth() - 10
                        && near.getHealth() == near.getMaxHealth() - 8 && far.getHealth() == far.getMaxHealth(),
                "direct and nearby targets each take one implosion, even with true strike");
        for (var e : List.of(direct, near, far)) e.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void suctionAndNaturalExpiry(GameTestHelper h) {
        var p = caster(h, 46);
        var shot = cast(h, p, RUNE_LIFETIME_REDUCE.getId(), RUNE_BLACK_HOLE_EXPIRE.getId(), RUNE_ICICLE.getId());
        Vec3 center = shot.position();
        var block = BlockPos.containing(center).below();
        h.getLevel().setBlockAndUpdate(block, Blocks.DIRT.defaultBlockState());
        shot.setDeltaMovement(Vec3.ZERO);
        Cow cow = target(h, center.add(3.85, -.6, 0));
        h.runAfterDelay(3, () -> {
            h.assertTrue(shot.isAlive() && cow.getHealth() == cow.getMaxHealth() && cow.getX() < center.x + 3.85 && cow.getDeltaMovement().x < 0,
                    "pull precedes damage");
            h.assertTrue(!h.getLevel().isEmptyBlock(block) && shots(p).size() == 1, "no early terrain change or payload");
        });
        h.runAfterDelay(12, () -> {
            var released = shots(p);
            h.assertTrue(shot.isRemoved() && shot.tickCount == 10 && cow.getHealth() == cow.getMaxHealth() - 8
                    && !h.getLevel().isEmptyBlock(block),
                    "expiry collapses once without excavating untouched dirt");
            h.getLevel().setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
            h.assertTrue(released.size() == 1 && released.getFirst().getType() == ModEntities.ICICLE.get(), "expiry casts ice");
            released.forEach(Entity::discard);
            cow.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void collisionAndExpiryRespectCarrierLifetime(GameTestHelper h) {
        int y = 50;
        for (var f : families()) {
            for (int mode : new int[]{1, 3}) {
                var p = caster(h, y);
                y += 5;
                var shot = cast(h, p, RUNE_NO_BLAST.getId(), f.runes.get(mode).getId(), RUNE_MINI_MAGIC_BOLT.getId());
                var wall = BlockPos.containing(shot.position()).south(2);
                h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                h.assertTrue(shots(p).size() == 1, "packed at launch");
                for (int i = 0; i < 12 && shot.isAlive(); i++) h.getLevel().tickNonPassenger(shot);
                if (shot.isBlackHole()) {
                    h.assertTrue(shot.isAlive() && shots(p).size() == (mode == 1 ? 2 : 1), "contact and expiry are separate");
                    for (int i = 12; i < 60 && shot.isAlive(); i++) h.getLevel().tickNonPassenger(shot);
                }
                var children = shots(p);
                var released = children.stream().filter(e -> !e.isShard()).toList();
                h.assertTrue(shot.isRemoved() && released.size() == 1 && released.getFirst().getType() == ModEntities.MINI_MAGIC_BOLT.get()
                        && released.getFirst().getZ() >= wall.getZ() - .5, "one release at contact or expiry " + f.runes.get(mode).getId());
                h.assertTrue(children.stream().allMatch(e -> StaffCasting.tagValue(e, StaffCasting.TAG_PAYLOAD_RUNES_PREFIX, "").isEmpty()),
                        "no nested copies");
                children.forEach(Entity::discard);
                h.getLevel().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void eachTimerReleasesOnce(GameTestHelper h) {
        int y = 82;
        for (var f : families()) {
            var p = caster(h, y);
            y += 6;
            var shot = cast(h, p, RUNE_HARMLESS.getId(), f.runes.get(2).getId(), RUNE_MINI_MAGIC_BOLT.getId());
            shot.setDeltaMovement(Vec3.ZERO);
            shot.setNoGravity(true);
            int time = f.lifetime / 2;
            h.assertTrue(StaffCasting.intTagValue(shot, StaffCasting.TAG_TIMER_PREFIX, -1) == time, "half-life timer");
            h.runAfterDelay(time - 3, () -> h.assertTrue(shots(p).size() == 1, "not before the timer"));
            h.runAfterDelay(time + 3, () -> {
                var pair = shots(p);
                h.assertTrue(pair.size() == 2 && pair.stream().allMatch(e -> e.getTags().contains(StaffCasting.TAG_HARMLESS))
                        && shot.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED), "one safe follow-up");
                StaffCasting.releaseStoredSpell(shot);
                h.assertTrue(shots(p).size() == 2, "no repeated timer release");
                pair.forEach(Entity::discard);
            });
        }
        h.runAfterDelay(45, h::succeed);
    }

    @GameTest(template = "survival_qa_room", batch = "elemental_protection")
    public static void respectTerrainPermissions(GameTestHelper h) {
        var level = h.getLevel();
        var griefing = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean original = griefing.get();
        var player = caster(h, 46);
        var pos = BlockPos.containing(player.getEyePosition().add(0, -.1, 2.5));
        try {
            denials = 0;
            for (int check = 0; check < 3; check++) {
                guarded = check == 0 ? pos : null;
                griefing.set(check != 1, level.getServer());
                player.getAbilities().mayBuild = check != 2;
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                var shot = cast(h, player, RUNE_BLACK_HOLE.getId());
                for (int tick = 0; tick < 10 && shot.isAlive(); tick++) shot.tick();
                h.assertTrue(shot.isAlive() && shot.getZ() < pos.getZ() && level.getBlockState(pos).is(Blocks.STONE),
                        "protection " + check);
                shot.discard();
            }
            h.assertTrue(denials == 1, "break-event cancellation respected once");
        } finally {
            guarded = null;
            griefing.set(original, level.getServer());
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void phaseAndPierceStillDistinguishWalls(GameTestHelper h) {
        var p = caster(h, 109);
        var first = cast(h, p, RUNE_PHASING.getId(), RUNE_BLACK_HOLE.getId());
        var wall = BlockPos.containing(first.position()).south(2);
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 10 && first.isAlive(); i++) first.tick();
        h.assertTrue(first.isAlive() && first.getZ() > wall.getZ() + 1 && !h.getLevel().isEmptyBlock(wall), "phase through wall");
        first.discard();
        var second = cast(h, p, RUNE_PIERCING.getId(), RUNE_BLACK_HOLE.getId());
        for (int i = 0; i < 10 && second.isAlive(); i++) second.tick();
        h.assertTrue(second.isAlive() && h.getLevel().isEmptyBlock(wall), "piercing still consumes ordinary walls");
        second.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void icicleTimerCanFlyOverLevelGround(GameTestHelper h) {
        var p = caster(h, 114);
        var shot = cast(h, p, RUNE_ICICLE_TIMER.getId(), RUNE_MINI_MAGIC_BOLT.getId());
        int ticks = StaffCasting.intTagValue(shot, StaffCasting.TAG_TIMER_PREFIX, -1);
        h.assertTrue(ticks == 20, "one-second timer");
        double height = shot.getY();
        for (int i = 0; i < ticks && shot.isAlive(); i++) shot.tick();
        h.assertTrue(shot.isAlive() && shot.getY() > p.getY() && shot.getY() < height - .5,
                "a horizontal shot drops but is still above the ground when the timer fires");
        shot.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void fastWellSweepsEveryLayerAndReleasesOnce(GameTestHelper h) {
        var p = caster(h, 119);
        var level = h.getLevel();
        var well = cast(h, p, RUNE_BLACK_HOLE_COLLISION.getId(), RUNE_MINI_MAGIC_BOLT.getId());
        var origin = BlockPos.containing(well.position());
        for (int i = 1; i <= 6; ++i) level.setBlockAndUpdate(origin.south(i), Blocks.STONE.defaultBlockState());
        well.setDeltaMovement(0, 0, 4);
        level.tickNonPassenger(well);
        for (int i = 1; i <= 4; ++i) h.assertTrue(level.isEmptyBlock(origin.south(i)), "skipped layer " + i);
        h.assertTrue(!level.isEmptyBlock(origin.south(5)) && well.isAlive() && shots(p).size() == 2,
                "contact fires a single payload without clearing untouched terrain");
        level.tickNonPassenger(well);
        h.assertTrue(level.isEmptyBlock(origin.south(5)) && level.isEmptyBlock(origin.south(6))
                && shots(p).size() == 2, "no second payload");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void wellExpiresPastTheWall(GameTestHelper h) {
        var p = caster(h, 125);
        var level = h.getLevel();
        var well = cast(h, p, RUNE_LIFETIME_REDUCE.getId(), RUNE_BLACK_HOLE_EXPIRE.getId(), RUNE_MINI_MAGIC_BOLT.getId());
        var wall = BlockPos.containing(well.position()).south(2);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 9 && well.isAlive(); i++) level.tickNonPassenger(well);
        h.assertTrue(well.isAlive() && level.isEmptyBlock(wall) && shots(p).size() == 1,
                "eating a wall does not release expiry payload");
        level.tickNonPassenger(well);
        var children = shots(p);
        h.assertTrue(well.isRemoved() && well.tickCount == 10 && children.size() == 1
                        && children.getFirst().getZ() > wall.getZ() + 1
                        && children.getFirst().getType() == ModEntities.MINI_MAGIC_BOLT.get(),
                "a single expiry payload beyond the wall");
        children.forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void icicleBornInsideTargetShatters(GameTestHelper h) {
        var p = caster(h, 136);
        var ice = cast(h, p, RUNE_SHORT_HOMING.getId(), RUNE_ICICLE.getId());
        var victim = target(h, ice.position().add(0, -.7, 0));
        ice.setDeltaMovement(0, 0, .25);
        h.getLevel().tickNonPassenger(ice);
        h.assertTrue(ice.isRemoved() && victim.getHealth() == 4 && shots(p).stream()
                .filter(ElementalProjectile::isShard).count() == 3,
                "embedded icicle must hit and shatter once, health=" + victim.getHealth() + " removed=" + ice.isRemoved());
        shots(p).forEach(Entity::discard);
        victim.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void spiralIciclesClearTargetAndExpire(GameTestHelper h) {
        var p = caster(h, 141);
        var ice = cast(h, p, RUNE_SPLIT_TEN.getId(), RUNE_SPIRAL.getId(), RUNE_NO_GRAVITY.getId(),
                RUNE_RICOCHET.getId(), RUNE_PIERCING.getId(), RUNE_WIDE_PERCEPTION_5.getId(),
                RUNE_BLINK_HOMING.getId(), RUNE_LIFETIME_EXTEND.getId(), RUNE_LIFETIME_EXTEND.getId(), RUNE_ICICLE.getId());
        var volley = shots(p);
        h.assertTrue(volley.size() == 10 && StaffCasting.intTagValue(ice, StaffCasting.TAG_LIFETIME_PREFIX, 0) == 120,
                "ten shots with both lifetime extensions");
        var victim = target(h, ice.position().add(0, -.7, .86));
        for (var shot : volley) {
            shot.setPos(ice.position());
            shot.setDeltaMovement(0, 0, .25);
        }
        var cleared = new java.util.HashSet<Integer>();
        for (int tick = 1; tick <= 120; tick++) {
            if (tick > 1 && victim.isAlive()) h.getLevel().tickNonPassenger(victim);
            for (var shot : volley) {
                h.getLevel().tickNonPassenger(shot);
                if (tick > 1 && tick <= 10 && !victim.getBoundingBox().inflate(.3).contains(shot.position()))
                    cleared.add(shot.getId());
                h.assertTrue(shot.isRemoved() == (tick == 120), "incorrect lifetime at " + shot.tickCount);
            }
            if (tick == 1) h.assertTrue(victim.getHealth() == 4, "first pass respects vanilla damage immunity");
            if (tick == 10) h.assertTrue(cleared.size() == 10, "icicles trapped inside victim: " + (10 - cleared.size()));
        }
        h.assertTrue(!victim.isAlive() && shots(p).isEmpty(), "a new pass hits again and the volley expires");
        victim.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void iceKeepsAgeAcrossSave(GameTestHelper h) {
        var p = caster(h, 147);
        var ice = cast(h, p, RUNE_NO_GRAVITY.getId(), RUNE_ICICLE.getId());
        ice.tickCount = 39;
        var data = ice.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        ice.discard();
        var restored = new ElementalProjectile(ModEntities.ICICLE.get(), h.getLevel());
        restored.load(data);
        h.getLevel().tickNonPassenger(restored);
        h.assertTrue(restored.isRemoved() && restored.tickCount == 40, "icicle age after reload: " + restored.tickCount);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void icicleHitsWhenVanillaImmunityEnds(GameTestHelper h) {
        var p = caster(h, 153);
        var ice = cast(h, p, RUNE_ICICLE.getId());
        var victim = target(h, ice.position().add(0, -.7, 1.5));
        victim.invulnerableTime = 10;
        h.getLevel().tickNonPassenger(ice);
        h.assertTrue(ice.isRemoved() && victim.getHealth() == 4, "valid second hit blocked at ten ticks: " + victim.getHealth());
        shots(p).forEach(Entity::discard);
        victim.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void piercingIceOnlyTriggersOnEntry(GameTestHelper h) {
        var p = caster(h, 160);
        var ice = cast(h, p, RUNE_PIERCING.getId(), RUNE_NO_GRAVITY.getId(), RUNE_ICICLE_COLLISION.getId(),
                RUNE_MINI_MAGIC_BOLT.getId());
        var victim = target(h, ice.position().add(0, -.7, 0));
        ice.setDeltaMovement(0, 0, .1);
        var level = h.getLevel();
        level.tickNonPassenger(ice);
        h.assertTrue(shots(p).size() == 2 && victim.getHealth() == 4, "one payload on initial contact");
        var data = ice.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        ice.discard();
        var restored = new ElementalProjectile(ModEntities.ICICLE.get(), level);
        restored.load(data);
        restored.setOwner(p);
        level.addFreshEntity(restored);
        for (int i = 0; i < 10; i++) level.tickNonPassenger(restored);
        h.assertTrue(shots(p).size() == 2, "continuous contact must not fire again on reload");
        restored.setDeltaMovement(0, 0, -.6);
        level.tickNonPassenger(restored);
        h.assertTrue(shots(p).size() == 3, "a new crossing releases another payload");
        shots(p).forEach(Entity::discard);
        victim.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void slowEmbeddedIceEscapes(GameTestHelper h) {
        var p = caster(h, 167);
        var ice = cast(h, p, RUNE_NO_GRAVITY.getId(), RUNE_PIERCING.getId(), RUNE_BLINK_HOMING.getId(),
                RUNE_SPIRAL.getId(), RUNE_ICICLE.getId());
        var victim = target(h, ice.position().add(0, -.7, 0));
        ice.setDeltaMovement(0, 0, 1e-7);
        boolean cleared = false;
        for (int i = 0; i < 10; i++) {
            h.getLevel().tickNonPassenger(ice);
            if (!victim.getBoundingBox().inflate(.3).contains(ice.position())) cleared = true;
        }
        h.assertTrue(cleared && ice.isAlive() && victim.getHealth() == 4, "a stalled ice shot recovers and leaves the victim");
        ice.discard();
        victim.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void wellRetainsRemainingLifetime(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 130);
        var well = cast(h, p, RUNE_BLACK_HOLE.getId());
        for (int i = 0; i < 42; ++i) level.tickNonPassenger(well);
        var data = well.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        well.discard();
        var restored = new ElementalProjectile(ModEntities.BLACK_HOLE.get(), level);
        restored.load(data);
        h.assertTrue(restored.tickCount == 42, "saving the well must not reset its age");
        for (int i = 0; i < 17; ++i) level.tickNonPassenger(restored);
        h.assertTrue(restored.isAlive() && restored.tickCount == 59, "last active tick");
        level.tickNonPassenger(restored);
        h.assertTrue(restored.isRemoved() && restored.tickCount == 60, "implodes on tick 60 including saved time");
        h.succeed();
    }
}
