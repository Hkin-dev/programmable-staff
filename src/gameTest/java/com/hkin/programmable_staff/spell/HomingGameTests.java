package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class HomingGameTests {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_" + path);
    }

    private static Player caster(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4.5, 70, 2.5)), 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ContentFixtures.MASTER_STAFF.get()));
        return p;
    }

    private static Cow cow(Player p, double x, double z) {
        Cow cow = EntityType.COW.create(p.level());
        cow.moveTo(p.getEyePosition().add(x, -.77, z));
        cow.setNoAi(true);
        cow.setNoGravity(true);
        p.level().addFreshEntity(cow);
        return cow;
    }

    private static List<ElementalProjectile> shots(Player p) {
        return p.level().getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(12),
                e -> e.isAlive() && e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID()));
    }

    private static List<ElementalProjectile> cast(GameTestHelper h, Player p, String... keys) {
        var runes = Arrays.stream(keys).map(HomingGameTests::id).toList();
        var data = new StaffData(800, (int) p.level().getGameTime(), 0, 0, runes);
        var view = new Vec3(0, 0, 1);
        var selection = StaffTargeting.selectTargets(p, data, view);
        var stack = p.getMainHandItem();
        StaffCasting.performCast(p.level(), p, InteractionHand.MAIN_HAND, stack, data, runes, 60, 1, view,
                selection.aims(p), selection.profile().castRange());
        h.assertTrue(800 - stack.get(ModDataComponents.STAFF_DATA.get()).mana() == StaffCasting.getManaCost(runes),
                "Unexpected mana charge");
        return shots(p);
    }

    @GameTest(template = "survival_qa_room")
    public static void fiveHomingRanksAndCosts(GameTestHelper h) {
        var keys = List.of("short_homing", "homing", "blink_homing", "homing_4", "homing_5");
        var ranges = List.of(6, 12, 18, 24, 32);
        var p = caster(h);
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(id("accelerate_homing")), "Removed acceleration");
        // Measure vertically, so a 32-block boundary never crosses an unloaded test chunk.
        p.setPos(p.position().add(0, 175, 0));
        for (int i = 0; i < keys.size(); i++) {
            var key = keys.get(i);
            var rune = (ModifierRuneItem) ModItems.ref(id(key).getPath()).get();
            var parts = rune.recipe().ingredients();
            h.assertTrue(rune.cost().equals(new RuneCost(10 + 5 * i, 5)) && (i == 0 ? parts.size() == 2 :
                    parts.get(2).asItem() == BuiltInRegistries.ITEM.get(id(keys.get(i - 1)))), "Tier " + key);
            var shot = cast(h, p, key, "mini_magic_bolt").getFirst();
            h.assertTrue(Homing.range(shot) == ranges.get(i), "Range " + key);
            var victim = cow(p, 0, 0);
            victim.moveTo(shot.position().add(0, ranges.get(i) + 1 - .77, 0));
            h.assertTrue(Homing.acquire(shot) == null, "Beyond sphere " + key);
            victim.moveTo(shot.position().add(0, ranges.get(i) - .5 - .77, 0));
            h.assertTrue(Homing.acquire(shot) == victim, "Inside sphere " + key);
            shot.discard();
            victim.discard();
        }
        for (var pair : List.of(List.of("short_homing", "homing_5"), List.of("homing_5", "short_homing"))) {
            var runes = pair.stream().map(HomingGameTests::id).toList();
            h.assertTrue(StaffCasting.getManaCost(runes) == 30 && StaffCasting.getChantTicks(runes, 1) == 15,
                    "Pay only highest rank");
            var shot = cast(h, p, pair.getFirst(), pair.getLast(), "speed_boost", "mini_magic_bolt").getFirst();
            h.assertTrue(Homing.range(shot) == 32 && Math.abs(shot.getDeltaMovement().length() - 2.1) < .02,
                    "Highest wins and speed stacks");
            shot.discard();
        }
        h.succeed();
    }

    // Keep the 25-block sight line clear of neighboring fixtures in the default batch.
    @GameTest(template = "survival_qa_room", batch = "distant_lock")
    public static void distantLockAndRetarget(GameTestHelper h) {
        var p = caster(h);
        var far = cow(p, 0, 25);
        var nearby = cow(p, 3, 2);
        var shot = cast(h, p, "farsight_1", "short_homing", "mini_magic_bolt").getFirst();
        h.assertTrue(far.getUUID().equals(Homing.target(shot)) && Homing.acquire(shot) == null,
                "Nearby target stole distant lock");
        far.moveTo(shot.position().add(-2, -.77, 4.5));
        h.assertTrue(Homing.acquire(shot) == far, "Lock lost before steering");
        h.getLevel().tickNonPassenger(shot);
        h.assertTrue(shot.getDeltaMovement().x < -.1, "Shot did not track moving target");
        far.discard();
        h.assertTrue(Homing.acquire(shot) == nearby, "Death did not release lock");
        var backup = cow(p, -2, 2);
        h.assertTrue(Homing.acquire(shot) == nearby, "Changed a live lock");
        nearby.moveTo(shot.position().add(8, 0, 0));
        h.assertTrue(Homing.acquire(shot) == backup, "Escape did not release lock");
        shot.discard();
        backup.discard();
        nearby.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void splitAndPayloadKeepAssignedTarget(GameTestHelper h) {
        var p = caster(h);
        p.setPos(p.position().add(0, 51, 0));
        var left = cow(p, -1, 7);
        var right = cow(p, 1, 7);
        var roots = cast(h, p, "wide_perception_1", "split_two", "homing", "icicle_timer", "mini_magic_bolt");
        h.assertTrue(roots.size() == 2 && roots.stream().map(Homing::target).distinct().count() == 2, "Split locks");
        for (var root : roots) {
            var target = Homing.acquire(root);
            h.assertTrue(target == left || target == right, "Assigned victim");
            StaffCasting.releaseStoredSpell(root);
            var child = shots(p).stream().filter(e -> !roots.contains(e)).findFirst().orElseThrow();
            h.assertTrue(Homing.range(child) == 12 && Homing.acquire(child) == target, "Payload lock");
            child.discard();
        }
        roots.forEach(Entity::discard);
        left.discard();
        right.discard();
        h.succeed();
    }
}
