package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ProgressWindowsGameTests {
    @GameTest(template="survival_qa_room",batch="staff_progress")
    public static void oneHundredTickSlidingWindow(GameTestHelper h) {
        var w=new SpellProgress.Window();
        for(int i=0;i<100;i++) h.assertTrue(w.add(i,10000)==(i+1)*10000,"tier V at tick 99");
        h.assertTrue(w.add(100,7)==990007,"expired first tick");
        h.assertTrue(w.add(100,2)==990009,"same tick");
        h.assertTrue(w.add(199,1)==10,"counts on two ends");
        h.assertTrue(w.add(300,1)==1,"idle reset");
        h.succeed();
    }
}
