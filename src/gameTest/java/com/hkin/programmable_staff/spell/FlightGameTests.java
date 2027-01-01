package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.hkin.programmable_staff.item.ModItems.*;
import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class FlightGameTests {
    private static Player caster(GameTestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4, 12, 4)), 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MASTER_STAFF.get()));
        return p;
    }

    private static List<Entity> cast(Player p, ResourceLocation... runes) {
        var slots = List.of(runes);
        var data = new StaffData(800, 0, 0, 0, slots);
        StaffCasting.performCast(p.level(), p, InteractionHand.MAIN_HAND, p.getMainHandItem(), data,
                slots, 60, slots.size(), new Vec3(0, 0, 1));
        return p.level().getEntities(p, p.getBoundingBox().inflate(5),
                e -> e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID()));
    }

    @GameTest(template = "survival_qa_room")
    public static void spellContactFromInside(GameTestHelper h) {
        var p = caster(h);
        for (var rune : List.of(RUNE_MAGIC_BOLT, RUNE_SPARK_COLLISION, RUNE_MINI_MAGIC_BOLT, RUNE_SAW_BLADE)) {
            var shot = cast(p, rune.getId()).getFirst();
            var target = EntityType.COW.create(h.getLevel());
            target.moveTo(shot.position().add(0, -.65, 0));
            h.getLevel().addFreshEntity(target);
            h.getLevel().tickNonPassenger(shot);
            h.assertTrue(shot.isRemoved() && target.getHealth() < 10, "missed overlapping " + rune.getId());
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void piercingStopsAtSolidWall(GameTestHelper h) {
        var p = caster(h);
        for (var rune : List.of(RUNE_MAGIC_BOLT, RUNE_MINI_MAGIC_BOLT, RUNE_SAW_BLADE)) {
            var shot = cast(p, RUNE_PIERCING.getId(), rune.getId()).getFirst();
            var wall = shot.blockPosition().south();
            h.getLevel().setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            shot.setDeltaMovement(0, 0, 2);
            h.getLevel().tickNonPassenger(shot);
            h.assertTrue(shot.isRemoved(), "piercing incorrectly ignores wall " + rune.getId());
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void boltRetainsTimeAcrossReload(GameTestHelper h) {
        var p = caster(h);
        var bolt = cast(p, RUNE_PIERCING.getId(), RUNE_MAGIC_BOLT.getId()).getFirst();
        bolt.tickCount = 119;
        var saved = bolt.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        bolt.discard();
        var restored = new MagicBoltProjectile(p, h.getLevel());
        restored.load(saved);
        h.getLevel().tickNonPassenger(restored);
        h.assertTrue(restored.isRemoved() && restored.tickCount == 120, "magic bolt restarted lifetime " + restored.tickCount);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void rangeBoltVolley(GameTestHelper h) {
        var p = caster(h);
        p.setPos(p.position().add(0, 184, 0));
        var shots = cast(p, RUNE_SPLIT_TEN.getId(), RUNE_SPIRAL.getId(), RUNE_TRUE_STRIKE.getId(),
                RUNE_RICOCHET.getId(), RUNE_PIERCING.getId(), RUNE_WIDE_PERCEPTION_5.getId(),
                RUNE_BLINK_HOMING.getId(), RUNE_LIFETIME_EXTEND.getId(), RUNE_LIFETIME_EXTEND.getId(), RUNE_MAGIC_BOLT.getId());
        h.assertTrue(shots.size() == 10, "ten magic bolts " + shots.size());
        var victim = EntityType.IRON_GOLEM.create(h.getLevel());
        victim.moveTo(p.getEyePosition().add(0, -1, 1));
        victim.setNoAi(true);
        victim.setNoGravity(true);
        h.getLevel().addFreshEntity(victim);
        for (var shot : shots) {
            shot.setPos(victim.position().add(0, 1, 0));
            shot.setDeltaMovement(0, 0, .25);
        }
        for (int tick = 1; tick <= 360; tick++) {
            for (var shot : shots) {
                h.getLevel().tickNonPassenger(shot);
                h.assertTrue(shot.isRemoved() == (tick == 360), "wrong bolt expiry at " + tick);
            }
            if (tick == 1) {
                h.assertTrue(!victim.isAlive(), "piercing shots stuck in target, health=" + victim.getHealth());
                victim.discard();
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void extensionUsesOneBaseDurationPerRune(GameTestHelper h) {
        var p = caster(h);
        var extend = RUNE_LIFETIME_EXTEND.getId();
        var cases = java.util.Map.of(RUNE_ICICLE, 40, RUNE_MAGIC_BOLT, 120, RUNE_BLACK_HOLE, 60,
                RUNE_TNT, 60, RUNE_MINI_MAGIC_BOLT, 50, RUNE_SAW_BLADE, 120);
        for (var entry : cases.entrySet()) {
            for (int n = 0; n <= 2; n++) {
                var sequence = new java.util.ArrayList<>(java.util.Collections.nCopies(n, extend));
                sequence.add(entry.getKey().getId());
                var shot = cast(p, sequence.toArray(ResourceLocation[]::new)).getFirst();
                int expected = entry.getValue() * (1 + n);
                h.assertTrue(StaffCasting.intTagValue(shot, StaffCasting.TAG_LIFETIME_PREFIX, 0) == expected,
                        "wrong lifetime for " + sequence);
                if (shot instanceof net.minecraft.world.entity.item.PrimedTnt tnt)
                    h.assertTrue(tnt.getFuse() == expected, "fuse must match duration");
                shot.discard();
            }
        }
        var timed = cast(p, extend, extend, RUNE_ICICLE_TIMER.getId(), RUNE_MAGIC_BOLT.getId()).getFirst();
        h.assertTrue(StaffCasting.intTagValue(timed, StaffCasting.TAG_TIMER_PREFIX, 0) == 60, "half of extended lifetime");
        timed.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void sparkAndBladeStillHitImmediately(GameTestHelper h) {
        var p = caster(h);
        for (var rune : List.of(SPELL_RUNE, RUNE_LIGHTSABER)) {
            var target = EntityType.COW.create(h.getLevel());
            target.moveTo(p.getEyePosition().add(0, -.6, 3));
            h.getLevel().addFreshEntity(target);
            float health = target.getHealth();
            h.assertTrue(cast(p, rune.getId()).isEmpty(), "no projectile for an instant hit");
            h.assertTrue(health - target.getHealth() == (rune == SPELL_RUNE ? 3 : 7), "immediate damage");
            target.discard();
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void distinguishCarriersAndVanillaShots(GameTestHelper h) {
        var p = caster(h);
        var shots = cast(p, RUNE_ARROW.getId(), RUNE_MAGIC_ARROW.getId(), RUNE_FIREBALL.getId(), RUNE_TNT.getId());
        h.assertTrue(shots.size() == 4, "vanilla carriers");
        for (var shot : shots) {
            var mark = shot.getExistingDataOrNull(SpellFlight.MARK);
            h.assertTrue(mark != null && p.getUUID().equals(mark.caster()), "caster for first-person rendering");
            h.assertTrue(mark.magicArrow() == (shot instanceof Arrow && shot.isCurrentlyGlowing()), "magic arrow only");
            shot.discard();
        }
        var plain = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        h.getLevel().addFreshEntity(plain);
        h.assertTrue(!plain.hasData(SpellFlight.MARK), "unrelated arrow must remain vanilla");
        plain.discard();
        var pair = cast(p, RUNE_MAGIC_BOLT.getId(), RUNE_SPARK_COLLISION.getId());
        h.assertTrue(pair.size() == 2 && pair.stream().allMatch(MagicBoltProjectile.class::isInstance)
                && pair.stream().filter(e -> ((MagicBoltProjectile)e).isSparkVariant()).count() == 1,
                "trigger spark and crystal have separate models");
        pair.forEach(Entity::discard);
        h.succeed();
    }
}
