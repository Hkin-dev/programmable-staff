package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.event.ModProjectileEvents;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.SpellRuneItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SummonDropsGameTests {
    private static long seedFor(int roll) {
        var rng = RandomSource.create(0L);
        for (long seed = 0; seed < 500000; seed++) {
            rng.setSeed(seed);
            if (rng.nextInt(10000) == roll) return seed;
        }
        throw new AssertionError("Missing seed " + roll);
    }

    // Vanilla consumes random numbers before posting the event. Control only this test victim's next roll.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void seedTestDeath(LivingDropsEvent event) {
        if (event.getEntity().getTags().contains("test_summon_drop_hit"))
            event.getEntity().getRandom().setSeed(seedFor(0));
    }

    @GameTest(template = "survival_qa_room")
    public static void naturalDeathWithoutPlayer(GameTestHelper h) {
        var pig = h.spawn(EntityType.PIG, new BlockPos(4, 4, 4));
        pig.addTag("test_summon_drop_hit");
        pig.hurt(h.getLevel().damageSources().generic(), 100);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, pig.getBoundingBox().inflate(2),
                e -> e.getItem().is(ModItems.ref("rune_spawn_pig").get()));
        h.assertTrue(!pig.isAlive() && drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                "Death must emit one matching rune without a player kill");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void everyCreatureHasItsOwnRoll(GameTestHelper h) {
        var level = h.getLevel();
        long hit = seedFor(0), miss = seedFor(1);
        h.assertTrue(RuneCatalog.summonDropDenominator() == 10000, "exact denominator");
        int tested = 0;
        for (var item : ModItems.registeredRunes().toList()) {
            if (!(item instanceof SpellRuneItem rune) || rune.definition().creature() == null || !rune.available()) continue;
            var key = rune.definition().creature();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(key));
            var victim = (LivingEntity) type.create(level);
            var drops = new ArrayList<ItemEntity>();
            var original = new ItemEntity(level, 0, 0, 0, new ItemStack(Items.STICK));
            drops.add(original);
            var event = new LivingDropsEvent(victim, level.damageSources().generic(), drops, false);
            victim.getRandom().setSeed(miss);
            ModProjectileEvents.onLivingDrops(event);
            h.assertTrue(drops.size() == 1 && drops.getFirst() == original, "wrong roll " + key);
            victim.getRandom().setSeed(hit);
            ModProjectileEvents.onLivingDrops(event);
            h.assertTrue(drops.size() == 2 && drops.getLast().getItem().is(rune)
                    && drops.getLast().getItem().getCount() == 1, "wrong rune " + key);
            tested++;
        }
        h.assertTrue(tested >= 80, "creature coverage");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void noDropsFromProjectionsOrUnknownSpecies(GameTestHelper h) {
        var level = h.getLevel();
        for (var type : java.util.List.of(EntityType.PIG, EntityType.COW)) {
            var victim = type.create(level);
            if (type == EntityType.PIG) victim.addTag("programmable_staff_summon_projection");
            var event = new LivingDropsEvent(victim, level.damageSources().generic(), new ArrayList<>(), true);
            victim.getRandom().setSeed(seedFor(0));
            ModProjectileEvents.onLivingDrops(event);
            h.assertTrue(event.getDrops().isEmpty(), "unexpected creature drop");
        }
        h.succeed();
    }
}
