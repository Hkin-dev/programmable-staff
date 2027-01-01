package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class VirtualFlightGameTests {
    private static Player launch(GameTestHelper h, Vec3 origin, String ids) {
        var l = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(origin, -90, 0);
        var stack = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var slots = Arrays.stream(ids.split(" ")).map(name ->
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_" + name)).toList();
        var data = new StaffData(800, (int)l.getGameTime(), 0, 0, slots);
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        int cd = StaffCasting.performCast(l, p, InteractionHand.MAIN_HAND, stack, data, slots, 60, 4, new Vec3(1,0,0));
        h.assertTrue(cd == 60 && stack.getDamageValue() == 1, "survival cast");
        return p;
    }

    @GameTest(template="survival_qa_room", batch="virtual_flight", timeoutTicks=18000)
    public static void timerAndLocalPayload(GameTestHelper h) {
        var l = h.getLevel();
        // 2.2 blocks/tick, 110 ticks until timer, x100. Child must not jump again.
        Vec3 start = h.absoluteVec(new Vec3(3.5, 140, 3.5));
        int x = ((BlockPos.containing(start).getX()+24200)&~15)+4;
        var origin = new Vec3(x-24200+.5,start.y,(((int)Math.floor(start.z))&~15)+5.5);
        // Offset the target so the faster parent arrow cannot steal the hit.
        BlockPos end = BlockPos.containing(origin.add(24205,0,4));
        BlockPos middle = BlockPos.containing(origin.add(12100,0,0));
        h.assertFalse(l.hasChunkAt(end) || l.hasChunkAt(middle), "test needs fresh terrain");
        var p = launch(h,origin,"world_heart phasing magic_arrow_timer homing_5 damage_boost magic_bolt");
        String tag = StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID();
        h.succeedWhen(new Runnable() {
            Husk target;
            boolean hit, loadedMiddle;
            @Override public void run() {
                loadedMiddle |= l.hasChunkAt(middle);
                if (target == null && l.isPositionEntityTicking(end)) {
                    target = EntityType.HUSK.create(l);
                    target.setNoAi(true);
                    target.setPersistenceRequired();
                    target.setNoGravity(true);
                    target.moveTo(Vec3.atBottomCenterOf(end));
                    h.assertTrue(l.addFreshEntity(target), "add husk");
                }
                if (!hit && target != null && target.getHealth() < target.getMaxHealth()) {
                    var src = target.getLastDamageSource();
                    h.assertTrue(src != null && src.getDirectEntity() instanceof Projectile shot
                            && shot.getTags().contains(tag) && shot.getTags().contains(StaffCasting.TAG_MAGIC_BOLT),
                            "timer must release a local bolt, got "+src);
                    LogUtils.getLogger().info("VirtualFlight timer distance={} hp={} tick={}",origin.distanceTo(target.position()),target.getHealth(),h.getTick());
                    target.discard();
                    hit = true;
                }
                h.assertFalse(loadedMiddle, "middle loaded");
                h.assertTrue(hit, "waiting for timer");
                h.assertFalse(l.hasChunkAt(end), "target must unload");
            }
        });
    }

    @GameTest(template="survival_qa_room", batch="virtual_jump", timeoutTicks=18000)
    public static void jumpNoBeacon(GameTestHelper h) {
        var l = h.getLevel();
        Vec3 origin = h.absoluteVec(new Vec3(4.5,150,4.5));
        BlockPos end = BlockPos.containing(origin.add(11500,0,0));
        BlockPos mid = BlockPos.containing(origin.add(5750,0,0));
        h.assertFalse(l.hasChunkAt(mid) || l.hasChunkAt(end), "test needs fresh terrain");
        var p = launch(h,origin,"world_heart phasing speed_boost charge_reduce teleport fireball");
        h.succeedWhen(new Runnable(){
            boolean middle;
            @Override public void run(){
                middle |= l.hasChunkAt(mid);
                h.assertTrue(p.position().distanceTo(origin)>10000,"waiting for teleport");
                h.assertFalse(middle,"middle loaded");
                h.assertTrue(Math.abs(p.getX()-origin.x-11500)<=2,"speed boost range");
                h.assertTrue(l.getBlockState(p.blockPosition().below()).isCollisionShapeFullBlock(l,p.blockPosition().below()),"floor");
                LogUtils.getLogger().info("VirtualFlight cold horizontal={} time={} midLoaded={}",p.getX()-origin.x,h.getTick(),middle);
            }
        });
    }

    @GameTest(template="survival_qa_room", batch="virtual_flight", timeoutTicks=18000)
    public static void crossingAndRelease(GameTestHelper h) {
        var l = h.getLevel();
        Vec3 origin = h.absoluteVec(new Vec3(4.5,165,4.5));
        BlockPos middle = BlockPos.containing(origin.add(8400,0,0));
        BlockPos end = BlockPos.containing(origin.add(16794,0,0));
        h.assertFalse(l.hasChunkAt(end) || l.hasChunkAt(middle), "test needs fresh terrain");
        var p = launch(h,origin,"phasing world_heart magic_bolt");
        String tag = StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID();
        h.succeedWhen(new Runnable() {
            boolean arrived, wrong;
            @Override public void run() {
                wrong |= l.hasChunkAt(middle);
                for (var e : l.getAllEntities()) if (e.getTags().contains(tag)) {
                    double distance = e.position().distanceTo(origin);
                    wrong |= distance < 16791 || distance > 16802;
                    arrived = true;
                }
                h.assertFalse(wrong,"unexpected entity along the route");
                h.assertTrue(arrived,"no arrival");
                h.assertFalse(l.hasChunkAt(end),"endpoint still held");
            }
        });
    }

    @GameTest(template="survival_qa_room", batch="virtual_preview")
    public static void projectedRanges(GameTestHelper h) {
        check(h,"world_heart phasing speed_boost charge_reduce teleport fireball",11500);
        check(h,"world_heart phasing magic_arrow_timer magic_bolt",24200,0);
        check(h,"world_heart phasing magic_arrow_timer world_heart phasing magic_bolt",24200,16800);
        check(h,"world_heart phasing lifetime_extend magic_bolt_expire magic_bolt",33600,0);
        check(h,"world_heart phasing periodic magic_bolt magic_bolt",1400,0);
        check(h,"world_heart phasing stationary magic_bolt",0);
        check(h,"phasing magic_arrow",0);
        check(h,"world_heart magic_arrow",0);
        h.succeed();
    }

    private static void check(GameTestHelper h, String ids, long... expected) {
        var slots = Arrays.stream(ids.split(" ")).map(name ->
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"rune_"+name)).toList();
        var actual = ProjectileModifiers.forCast(slots,4).stream().mapToLong(ProjectileModifiers.Shot::virtualRange).toArray();
        h.assertTrue(Arrays.equals(actual, expected),ids+" preview "+Arrays.toString(actual));
    }
}
