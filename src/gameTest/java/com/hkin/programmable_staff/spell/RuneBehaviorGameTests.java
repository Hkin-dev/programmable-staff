package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.item.*;
import com.hkin.programmable_staff.tab.ModTabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public class RuneBehaviorGameTests {
    private static final ResourceLocation PROBE = id("opal"), MODIFIER = id("amber"), PIG = id("rune_spawn_pig");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path);
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        // These test-only runes are registered after data generation and have no workbench recipe.
        event.register(Registries.ITEM, PROBE, () -> new SpellRuneItem(new Item.Properties(),
                new RuneCost(11, 6), StaffCasting.ProjectileDef.shot("opal", 2, 1.4, 50, 1, 2, 0,
                StaffCasting::castMagicBolt, true), RuneRecipe.NONE));
        event.register(Registries.ITEM, MODIFIER, () -> new ModifierRuneItem(new Item.Properties(), "amber",
                new RuneCost(9, 3), ModifierRule.apply(s -> s.split = 2), "base", RuneRecipe.NONE));
    }

    private static ServerPlayer player(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4.5, 7, 2.5)), 0, 0);
        p.setNoGravity(true);
        return p;
    }

    private static List<MagicBoltProjectile> cast(GameTestHelper h, ServerPlayer p, List<ResourceLocation> ids) {
        var stack = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        var data = new StaffData(800, (int)h.getLevel().getGameTime(), 0, 0, ids);
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        int cd = StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack, data, ids, 60, 1, new Vec3(0, 0, 1));
        h.assertTrue(cd == 60, "Cast refused " + ids);
        return shots(h, p);
    }

    private static List<MagicBoltProjectile> shots(GameTestHelper h, ServerPlayer p) {
        return h.getLevel().getEntitiesOfClass(MagicBoltProjectile.class, p.getBoundingBox().inflate(12), e -> e.getOwner() == p);
    }

    private static ItemStack spares(ServerPlayer p) {
        var reserve = new ItemStack(BuiltInRegistries.ITEM.get(PIG), 3);
        p.getInventory().setItem(2, reserve);
        return reserve;
    }

    private static int summonedPigs(GameTestHelper h) {
        var center = h.absoluteVec(new Vec3(4.5, 8, 6));
        return h.getLevel().getEntities(EntityType.PIG, new AABB(center, center).inflate(3),
                pig -> pig.isAlive() && !pig.isNoAi() && !pig.isInvulnerable() && !pig.isNoGravity()).size();
    }

    @GameTest(template = "survival_qa_room")
    public static void customNamesNeedNoList(GameTestHelper h) {
        var p = player(h);
        var ids = List.of(MODIFIER, PROBE);
        var bolts = cast(h, p, ids);
        h.assertTrue(bolts.size() == 2 && bolts.stream().allMatch(b -> b.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)),
                "Custom spell and modifier must work without ID prefixes");
        h.assertTrue(StaffCasting.getChantTicks(ids, 1) == 19
                && p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).mana() == 780, "Probe costs");
        var tab = ModTabs.UPGRADABLE_STAFF_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(), true, h.getLevel().registryAccess()));
        int category = -1;
        int probes = 0;
        for (var stack : tab.getDisplayItems()) {
            if (!(stack.getItem() instanceof RuneItem rune)) continue;
            h.assertTrue(rune.category().ordinal() >= category, "Creative categories interleaved");
            category = rune.category().ordinal();
            if (ids.contains(BuiltInRegistries.ITEM.getKey(rune))) probes++;
        }
        h.assertTrue(probes == 2, "Creative tab missed the two probes");
        bolts.forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "staff_brewing")
    public static void protectiveRunesOnBolt(GameTestHelper h) {
        var p = player(h);
        var target = EntityType.COW.create(h.getLevel());
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        target.setHealth(20);
        target.setNoGravity(true);
        target.setNoAi(true);
        target.setPos(p.position().add(0, 0.8, 4));
        h.getLevel().addFreshEntity(target);
        var runes = List.of(id("rune_effect_calm"), id("rune_effect_sun_sight"),
                id("rune_persistent"), id("rune_potent"), ContentFixtures.RUNE_MAGIC_BOLT.getId());
        var bolt = cast(h, p, runes).getFirst();
        h.runAfterDelay(7, () -> {
            h.assertTrue(bolt.isRemoved(), "Bolt still in flight");
            h.assertTrue(target.getHealth() == 10, "Expected a nonlethal ten-point hit, health " + target.getHealth());
            for (var effect : List.of(ModEffects.CALM, ModEffects.SUN_SIGHT)) {
                var active = target.getEffect(effect);
                h.assertTrue(active != null && active.getAmplifier() == 1 && active.getDuration() >= 2392
                        && active.getDuration() <= 2400 && !p.hasEffect(effect), "Status on target " + effect);
            }
            h.assertTrue(p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).runes().equals(runes),
                    "Runes were consumed");
            target.discard();
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void summonHitsWall(GameTestHelper h) {
        var p = player(h);
        h.setBlock(new BlockPos(4, 8, 6), Blocks.STONE);
        var shot = cast(h, p, List.of(PIG, ContentFixtures.RUNE_MAGIC_BOLT.getId())).getFirst();
        h.assertTrue(shot.isSummonVariant() && shots(h, p).size() == 1, "Summon counts as one spell");
        h.runAfterDelay(6, () -> {
            h.assertTrue(shot.isRemoved() && summonedPigs(h) == 1
                    && p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).runes().contains(PIG), "Wall impact without spare");
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void summonHitsCreature(GameTestHelper h) {
        var p = player(h);
        var reserve = spares(p);
        var target = h.spawn(EntityType.COW, new BlockPos(4, 8, 6));
        target.setNoAi(true);
        target.setNoGravity(true);
        var shot = cast(h, p, List.of(PIG)).getFirst();
        h.runAfterDelay(6, () -> {
            h.assertTrue(shot.isRemoved() && reserve.getCount() == 3 && summonedPigs(h) == 1, "Creature impact must summon once");
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "real_summons")
    public static void splitSummonsHitWallAsTenLivingZombies(GameTestHelper h) {
        var p = player(h);
        var center = h.absoluteVec(new Vec3(4.5, 8, 6));
        for (int x = 2; x <= 6; x++) {
            for (int y = 6; y <= 10; y++) h.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
        }
        var ten = ContentFixtures.RUNE_SPLIT_TEN.getId();
        var shots = cast(h, p, List.of(ten, ten, id("rune_spawn_zombie")));
        h.assertTrue(shots.size() == 10, "Same-tier split modifiers use the largest count");
        h.runAfterDelay(6, () -> {
            var zombies = h.getLevel().getEntities(EntityType.ZOMBIE, new AABB(center, center).inflate(4),
                    mob -> mob.isAlive() && !mob.isNoAi() && !mob.isInvulnerable() && !SurvivalSummons.isProjection(mob));
            h.assertTrue(zombies.size() == 10 && shots.stream().allMatch(Entity::isRemoved),
                    "All ten impacts should create living zombies, got " + zombies.size());
            zombies.forEach(Entity::discard);
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "real_summons")
    public static void oldProjectionsCannotLeaveFrozenMobs(GameTestHelper h) {
        var marker = h.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 2, 4));
        var ordinary = h.spawn(EntityType.ARMOR_STAND, new BlockPos(5, 2, 4));
        marker.setInvulnerable(true);
        marker.addTag("programmable_staff_summon_projection");
        h.runAfterDelay(3, () -> {
            h.assertTrue(marker.isRemoved() && ordinary.isAlive(), "Only legacy projections should be discarded");
            ordinary.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void expiredSummonSpendsNoCharge(GameTestHelper h) {
        var p = player(h);
        var reserve = spares(p);
        var shot = cast(h, p, List.of(PIG)).getFirst();
        shot.tickCount = StaffCasting.intTagValue(shot, StaffCasting.TAG_LIFETIME_PREFIX, 0);
        h.runAfterDelay(3, () -> {
            h.assertTrue(shot.isRemoved() && reserve.getCount() == 3 && summonedPigs(h) == 0, "Miss must not spend a charge");
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void summonAsTriggerPayload(GameTestHelper h) {
        var p = player(h);
        var reserve = spares(p);
        var carrier = cast(h, p, List.of(TriggerFixtures.RUNE_SPARK_COLLISION.getId(), PIG,
                ContentFixtures.RUNE_FIREBALL.getId())).getFirst();
        h.assertTrue(!carrier.isSummonVariant() && StaffCasting.tagValue(carrier,
                StaffCasting.TAG_PAYLOAD_RUNES_PREFIX, "").equals(PIG.toString()), "Only pack the summon spell");
        StaffCasting.releaseStoredSpell(carrier);
        h.assertTrue(shots(h,p).stream().filter(MagicBoltProjectile::isSummonVariant).count() == 1
                && reserve.getCount() == 3, "Trigger must fire a carrier, not spawn directly");
        shots(h,p).forEach(Entity::discard);
        h.succeed();
    }
}
