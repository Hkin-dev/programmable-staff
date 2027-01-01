package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.content.Definition;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ContentGameTests {
    @GameTest(template = "survival_qa_room")
    public static void compiledEffectsCanBeReused(GameTestHelper helper) {
        var row = Definition.entries("qa").getFirst();
        var rule = ModifierRule.compile(row, new HashMap<>());
        row.finish();
        var state = new StaffCasting.CastState();
        rule.action().accept(state);
        rule.action().accept(state);
        helper.assertTrue(state.split == 4 && state.damageBoost == 7 && state.speedBoost == 0.5
                && "3.5".equals(rule.statAmount()), "Effect stacking or displayed value diverged");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void rejectsBrokenDefinitions(GameTestHelper helper) {
        var rows = Definition.entries("qa");
        var errors = List.of("damgeBoost", "split", "unused");
        for (int i = 1; i < rows.size(); i++) {
            var row = rows.get(i);
            try {
                ModifierRule.compile(row, new HashMap<>());
                row.finish();
                helper.fail("Invalid config accepted at " + i);
            } catch (IllegalArgumentException expected) {
                helper.assertTrue(expected.getMessage().contains("qa.json[" + i + "]")
                        && expected.getMessage().contains(errors.get(i - 1)), "Imprecise error " + expected);
            }
        }
        helper.succeed();
    }
}
