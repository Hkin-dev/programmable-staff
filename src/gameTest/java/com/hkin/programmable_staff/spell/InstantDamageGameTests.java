package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class InstantDamageGameTests {
    private static StaffData harm() {
        return new StaffData(100, 0, 0, 0, List.of(ContentFixtures.RUNE_EFFECT_HARM.getId()));
    }

    @GameTest(template = "survival_qa_room")
    public static void harmIsImmediateAndDoesNotTick(GameTestHelper h) {
        var victim = EntityType.PILLAGER.create(h.getLevel());
        victim.setNoAi(true);
        // Other test rooms can place the nearest mock player beyond the despawn radius.
        victim.setPersistenceRequired();
        victim.setNoGravity(true);
        victim.moveTo(h.absoluteVec(new Vec3(4.5, 20, 4.5)));
        h.getLevel().addFreshEntity(victim);
        float expected = victim.getHealth() - 6;
        StaffCasting.applyHitEffects(harm(), victim, 0);
        h.assertTrue(victim.getHealth() == expected && !victim.hasEffect(MobEffects.HARM),
                "Instant damage must resolve on hit and leave no ticking effect");
        h.runAfterDelay(45, () -> {
            h.assertTrue(victim.tickCount >= 40 && victim.getHealth() == expected, "Harm repeated after one hit");
            victim.discard();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void amplifiedHarmHealsUndeadOnce(GameTestHelper h) {
        var undead = EntityType.ZOMBIE.create(h.getLevel());
        undead.setHealth(4);
        StaffCasting.applyHitEffects(harm(), undead, 1);
        h.assertTrue(undead.getHealth() == 12 && !undead.hasEffect(MobEffects.HARM),
                "Harm II must heal an undead victim for eight immediately");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void durationOnlyExtendsTimedEffectsOnProjectile(GameTestHelper h) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        var shot = EntityType.ARROW.create(h.getLevel());
        shot.addTag(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "harm");
        shot.addTag(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "slowness");
        shot.addTag(StaffCasting.TAG_EFFECT_DURATION_PREFIX + "2400");
        shot.addTag(StaffCasting.TAG_EFFECT_AMP_PREFIX + "1");
        float before = target.getHealth();
        StaffCasting.applyHitEffectsFromTags(shot, target);
        var slow = target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        h.assertTrue(target.getHealth() == before - 12 && !target.hasEffect(MobEffects.HARM),
                "Persistent Harm II should apply once for twelve");
        h.assertTrue(slow != null && slow.getDuration() == 2400 && slow.getAmplifier() == 1,
                "Slowness II must still last 120 seconds");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void protectedCasterSkipsInstantDamage(GameTestHelper h) {
        var caster = h.makeMockPlayer(GameType.SURVIVAL);
        var shot = EntityType.ARROW.create(h.getLevel());
        shot.addTag(StaffCasting.TAG_CASTER_UUID_PREFIX + caster.getUUID());
        shot.addTag(StaffCasting.TAG_SELF_PROTECTION);
        shot.addTag(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "harm");
        shot.addTag(StaffCasting.TAG_STATUS_EFFECT_PREFIX + "speed");
        float before = caster.getHealth();
        StaffCasting.applyHitEffectsFromTags(shot, caster);
        h.assertTrue(caster.getHealth() == before && !caster.hasEffect(MobEffects.HARM)
                && caster.hasEffect(MobEffects.MOVEMENT_SPEED), "Self protection must still filter only negative effects");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void trueStrikeResolvesHarmOnEachSplitRay(GameTestHelper h) {
        var level = h.getLevel();
        var caster = h.makeMockPlayer(GameType.SURVIVAL);
        caster.moveTo(h.absoluteVec(new Vec3(4.5, 24, 3.5)), 0, 0);
        var target = EntityType.PILLAGER.create(level);
        target.moveTo(caster.getEyePosition().add(0, -target.getBbHeight() / 2, 3));
        target.setNoAi(true);
        target.setNoGravity(true);
        level.addFreshEntity(target);
        var wand = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        caster.setItemInHand(InteractionHand.MAIN_HAND, wand);
        var runes = List.of(ContentFixtures.RUNE_TRUE_STRIKE.getId(), ContentFixtures.RUNE_SPLIT_TWO.getId(),
                ContentFixtures.RUNE_EFFECT_HARM.getId(), ContentFixtures.SPELL_RUNE.getId());
        var data = new StaffData(800, (int) level.getGameTime(), 0, 0, runes);
        float before = target.getHealth();
        StaffCasting.performCast(level, caster, InteractionHand.MAIN_HAND, wand, data, runes, 60, 1, new Vec3(0, 0, 1));
        h.assertTrue(target.getHealth() == before - 2 * (3 + 6) && !target.hasEffect(MobEffects.HARM),
                "Each of two true-strike sparks must deliver its own instant damage");
        target.discard();
        h.succeed();
    }
}
