package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class StaffMotionGameTests {
    private static void continuous(GameTestHelper h, StaffMotionCurve.Pose before, StaffMotionCurve.Pose after) {
        h.assertTrue(Math.abs(before.lift() - after.lift()) < .0001
                && Math.abs(before.thrust() - after.thrust()) < .0001
                && Math.abs(before.charge() - after.charge()) < .0001
                && Math.abs(before.roll() - after.roll()) < .0001
                && Math.abs(Math.IEEEremainder(before.spin() - after.spin(), 360)) < .001,
                "Discontinuous pose " + before + " -> " + after);
    }

    @GameTest(template = "survival_qa_room")
    public static void cancelRestartAndLateConfirmation(GameTestHelper h) {
        var track = new StaffMotionCurve.Track();
        int tick = 20_000_000;
        track.update(tick, true, false, 0, 16);
        var halfLift = track.sample(tick + 4);
        h.assertTrue(halfLift.lift() == .5F && halfLift.thrust() == 0, "Expected mid-chant pose");
        track.update(tick + 4, false, false, 0, 0);
        continuous(h, halfLift, track.sample(tick + 4));
        var easing = track.sample(tick + 6);
        h.assertTrue(easing.lift() < .5F && easing.thrust() == 0, "Unconfirmed cast must not fire");
        track.update(tick + 6, true, false, 0, 12);
        continuous(h, easing, track.sample(tick + 6));
        track.update(tick + 18, false, false, 0, 0);
        double confirmation = tick + 20.75;
        var settling = track.sample(confirmation);
        track.fire(confirmation);
        continuous(h, settling, track.sample(confirmation));
        h.assertTrue(track.sample(confirmation + 1.6).thrust() > .99F, "No strike after confirmation");
        continuous(h, StaffMotionCurve.IDLE, track.sample(confirmation + 10));
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void rapidAutomaticCastTransitions(GameTestHelper h) {
        for (int duration : new int[]{4, 7, 15}) {
            var track = new StaffMotionCurve.Track();
            for (int t = 0; t <= duration * 10; t++) {
                var before = track.sample(t);
                var stance = track.sweep(t);
                track.update(t, true, true, t % duration, duration);
                continuous(h, before, track.sample(t));
                h.assertTrue(track.sweep(t).equals(stance), "Sweep jumped on restart");
                for (int frame = 0; frame < 8; frame++) {
                    double now = t + frame / 8.0;
                    var pose = track.sample(now);
                    var sweep = track.sweep(now);
                    h.assertTrue(sweep.draw() >= 0 && sweep.reach() >= 0 && sweep.weight() <= 1.00001F, "Sweep extrapolated");
                    if (t > 0 && t % duration == 0 && frame == (t / duration) % 8) {
                        track.fire(now);
                        h.assertTrue(track.sweep(now).equals(sweep), "Sweep jumped on release");
                        continuous(h, pose, track.sample(now));
                    }
                    h.assertTrue(pose.charge() >= 0 && pose.charge() <= 1 && pose.lift() >= 0 && pose.lift() <= 1
                            && pose.thrust() >= 0 && pose.thrust() <= 1, "Out-of-range pose");
                }
            }
            for (int t = 1; t <= 12; t++) track.update(duration * 10 + t, true, true, 0, duration);
            continuous(h, StaffMotionCurve.IDLE, track.sample(duration * 10 + 12.5));
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void focusCastReleaseAndCancel(GameTestHelper h) {
        var track = new StaffMotionCurve.Track();
        track.update(4, true, false, 0, 16);
        var drawn = track.sweep(20);
        h.assertTrue(drawn.draw() == 1 && drawn.reach() == 0 && drawn.lean() < 0 && drawn.armYaw() < 0, "Brace and bring the staff inward");
        track.update(20, false, false, 0, 0);
        h.assertTrue(track.sweep(21).equals(drawn), "Hold for confirmation");
        var before = track.sweep(22.25);
        track.fire(22.25);
        h.assertTrue(track.sweep(22.25).equals(before), "Late confirmation jumped");
        var mid = track.sweep(23.70);
        h.assertTrue(mid.armYaw() < 0 && mid.reach() > .4F && mid.shaftPitch() < drawn.shaftPitch(), "Push forward");
        var point = track.sweep(25.5);
        h.assertTrue(point.reach() == 1 && point.lean() > 0 && point.shaftPitch() < -1.4F, "Point ahead");
        h.assertTrue(track.sweep(36.25).equals(StaffMotionCurve.Sweep.REST), "Finish recovery");
        track.update(40, true, false, 0, 16);
        track.update(43, false, false, 0, 0);
        for (int i = 0; i <= 70; ++i) {
            h.assertTrue(track.sweep(43 + i / 10.0).reach() == 0, "Cancellation must not swing");
        }
        h.assertTrue(track.sweep(50).weight() == 0, "Return to rest after cancelling");
        h.succeed();
    }
}
