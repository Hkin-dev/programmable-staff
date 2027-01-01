package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ProtectionGameTests {
    @GameTest(template = "survival_qa_room", batch = "staff_protection")
    public static void sunSightBlocksOnlyFire(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.addEffect(new MobEffectInstance(ModEffects.SUN_SIGHT, 100));
        var types = h.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        var fire = types.getTag(DamageTypeTags.IS_FIRE).orElseThrow();
        h.assertTrue(fire.size() >= 7, "Missing fire types");
        float before = player.getHealth();
        for (var type : fire) {
            var src = new DamageSource(type);
            h.assertTrue(player.isInvulnerableTo(src) && !player.hurt(src, 12), "Not protected against " + type);
        }
        h.assertTrue(player.getHealth() == before && player.hurtTime == 0, "Fire caused a hit");
        player.addEffect(new MobEffectInstance(ModEffects.CALM, 100));
        h.assertTrue(player.hurt(player.damageSources().generic(), 3) && player.getHealth() == before - 3
                && player.hurtTime > 0, "Ordinary hit lost while both buffs active");
        player.removeEffect(ModEffects.SUN_SIGHT);
        player.invulnerableTime = 0;
        h.assertTrue(player.hurt(player.damageSources().lava(), 4) && player.getHealth() == before - 7,
                "Calm alone prevented lava damage");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "staff_protection")
    public static void sunSightExpiresIndependently(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var fire = player.damageSources().onFire();
        player.addEffect(new MobEffectInstance(ModEffects.CALM, 100));
        player.addEffect(new MobEffectInstance(ModEffects.SUN_SIGHT, 1));
        h.assertTrue(!player.hurt(fire, 1), "Final tick unprotected");
        player.tick();
        h.assertTrue(player.hasEffect(ModEffects.CALM) && !player.hasEffect(ModEffects.SUN_SIGHT)
                && player.hurt(fire, 1), "Burning damage did not resume");
        h.succeed();
    }
}
