package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.network.CelestialPayload;
import io.netty.buffer.Unpooled;
import com.hkin.programmable_staff.network.SolarSkyPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.Collections;
import java.util.List;

import static com.hkin.programmable_staff.spell.CelestialSpell.Kind.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class CelestialGameTests {
    private static BlockPos center(GameTestHelper h) {
        return h.absolutePos(new BlockPos(4,1,4)).atY(269);
    }

    private static ServerPlayer owner(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.CREATIVE);
        p.setNoGravity(true);
        p.setPos(center(h).getBottomCenter().add(0,10,0));
        return p;
    }

    private static Cow victim(GameTestHelper h, BlockPos at) {
        var cow = EntityType.COW.create(h.getLevel());
        cow.setPos(at.getBottomCenter());
        cow.setNoAi(true);
        cow.setNoGravity(true);
        h.getLevel().addFreshEntity(cow);
        return cow;
    }

    private static int cast(ServerPlayer p, String... ids) {
        return castAlong(p, new Vec3(0,-1,0), ids);
    }

    private static int castAlong(ServerPlayer p, Vec3 direction, String... ids) {
        var staff = ContentFixtures.TEST_STAFF.get().getDefaultInstance();
        var slots = java.util.Arrays.stream(ids).map(s -> ModItems.ref(s.equals("spark") ? "spell_rune_v2" : "rune_"+s).getId()).toList();
        var data = new StaffData(1000000,0,0,0,slots);
        staff.set(ModDataComponents.STAFF_DATA.get(),data);
        p.setItemInHand(InteractionHand.MAIN_HAND,staff);
        return StaffCasting.performCast(p.level(), p, InteractionHand.MAIN_HAND, staff, data, slots, 60, 1, direction);
    }

    @GameTest(template="survival_qa_room", batch="solar_surface", timeoutTicks=130)
    public static void sunBurnsOnlyExposedTargets(GameTestHelper h) {
        var l = h.getLevel();
        var p = center(h);
        var player = owner(h);
        l.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        for (int x=-1; x<=4; x++) for (int z=-1; z<=1; z++) {
            l.setBlockAndUpdate(p.offset(x,-2,z), Blocks.IRON_BLOCK.defaultBlockState());
            if (x!=0 || z!=0) l.setBlockAndUpdate(p.offset(x,-1,z), Blocks.IRON_BLOCK.defaultBlockState());
        }
        l.setBlockAndUpdate(p.east(3).below(), Blocks.WATER.defaultBlockState());
        l.setBlockAndUpdate(p.west(3).above(3), Blocks.IRON_BLOCK.defaultBlockState());
        var open = victim(h,p.north(3));
        var protectedCow = victim(h,p.south(3));
        protectedCow.addEffect(new MobEffectInstance(ModEffects.SUN_SIGHT, 120));
        var covered = victim(h,p.west(3));
        h.assertTrue(cast(player,"solar_descent")==60 && cast(player,"solar_descent")==60, "sun recast rejected");
        h.runAfterDelay(86, () -> {
            h.assertTrue(l.getBlockState(p.below()).is(Blocks.LAVA), "sun core did not melt stone " + l.getBlockState(p.below()));
            h.assertTrue(!l.getBlockState(p.east(3).below()).is(Blocks.WATER), "still water");
            h.assertTrue(open.getHealth() < 10 && open.isOnFire(), "no solar burn");
            h.assertTrue(covered.getHealth()==10 && !covered.isOnFire(), "roof ignored");
            l.setBlockAndUpdate(p.below(),Blocks.AIR.defaultBlockState());
            h.assertTrue(protectedCow.getHealth()==10 && protectedCow.isOnFire(), "sun sight failed against heat wave");
            protectedCow.discard();
            open.discard(); covered.discard(); player.discard(); h.succeed();
        });
    }

    @GameTest(template="survival_qa_room",batch="frozen_surface",timeoutTicks=100)
    public static void iceRiverTreesAndCage(GameTestHelper h) {
        var l = h.getLevel();
        var p = center(h);
        var player = owner(h);
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++)
            l.setBlockAndUpdate(p.offset(x, x==0 && z==0 ? -2 : -1,z), Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(p.below(), Blocks.WATER.defaultBlockState());
        l.setBlockAndUpdate(p.east(4).below(), Blocks.OAK_LEAVES.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true));
        l.setBlockAndUpdate(p.west(4).below(), Blocks.GRASS_BLOCK.defaultBlockState());
        var cow = victim(h,p.west(4));
        h.assertTrue(cast(player,"permafrost")==60, "frost cast");
        h.runAfterDelay(54, () -> {
            h.assertTrue(l.getBlockState(p.below()).is(Blocks.PACKED_ICE), "no river ice");
            h.assertTrue(l.getBlockState(p.east(4)).is(Blocks.SNOW), "no canopy snow");
            h.assertTrue(cow.isAlive() && cow.getTicksFrozen()>0 && l.getBlockState(p.west(5)).is(Blocks.ICE)
                    && !l.getBlockState(p.west(4)).is(Blocks.ICE), "no hollow cage");
            cow.discard(); player.discard(); h.succeed();
        });
    }

    @GameTest(template="survival_qa_room",batch="skyfall_impact",timeoutTicks=255)
    public static void skyfallCraterSurvivesSpell(GameTestHelper h) {
        var l = h.getLevel();
        var p = center(h);
        var player = owner(h);
        for (int i=1;i<=20;i++) l.setBlockAndUpdate(p.below(i), Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(p.east().below(), Blocks.BEDROCK.defaultBlockState());
        l.setBlockAndUpdate(p.west().below(), Blocks.CHEST.defaultBlockState());
        var cow = victim(h,p.north(2));
        h.assertTrue(cast(player,"skyfall")==60, "meteor cast");
        h.runAfterDelay(100, () -> h.assertTrue(cow.isAlive() && l.getBlockState(p.below()).is(Blocks.STONE),"early impact"));
        h.runAfterDelay(224, () -> {
            h.assertTrue(!cow.isAlive() && !CelestialSpell.active(l,player.getUUID(),SKYFALL), "impact or cleanup");
            h.assertTrue(l.isEmptyBlock(p.below()) && l.getBlockState(p.below(18)).is(Blocks.LAVA),"crater floor "+l.getBlockState(p.below(18))+" top "+l.getBlockState(p.below()));
            h.assertTrue(l.getBlockState(p.east().below()).is(Blocks.BEDROCK)
                    && l.getBlockState(p.west().below()).is(Blocks.CHEST),"protected block");
            player.discard(); h.succeed();
        });
    }

    @GameTest(template="survival_qa_room",batch="sword_landings",timeoutTicks=130)
    public static void bladeTimingAndPacket(GameTestHelper h) {
        var l = h.getLevel();
        var p = center(h);
        var player = owner(h);
        l.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        var cow = victim(h,p);
        var field = new CelestialPayload(l.dimension().location(), player.getUUID(),STAR_BLADES,p.getCenter(),
                l.getGameTime(), Collections.nCopies(216,-12));
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),l.registryAccess(),ConnectionType.NEOFORGE);
        try {
            CelestialPayload.CODEC.encode(buf,field);
            h.assertTrue(field.equals(CelestialPayload.CODEC.decode(buf)) && !buf.isReadable(),"incomplete field");
        } finally { buf.release(); }
        h.assertTrue(cast(player,"star_blades")==60, "swords cast");
        h.runAfterDelay(55,()->h.assertTrue(cow.isAlive(),"premature strike"));
        h.runAfterDelay(80,()->{
            h.assertTrue(!cow.isAlive() && l.getBlockState(p.below()).is(Blocks.STONE),"sword miss");
            player.discard();h.succeed();
        });
    }

    @GameTest(template="survival_qa_room",batch="celestial_preview",timeoutTicks=300)
    public static void harmlessCollisionAndDirectCasts(GameTestHelper h) {
        var l=h.getLevel();
        var p=center(h);
        var player=owner(h);
        l.setBlockAndUpdate(p.below(),Blocks.STONE.defaultBlockState());
        var cow=victim(h,p.east(2));
        for (var id: List.of("solar_descent","star_blades","permafrost"))
            h.assertTrue(cast(player,"harmless",id)==60,"preview "+id);
        h.assertTrue(cast(player,"harmless","spark_collision","skyfall")==60,"trigger");
        h.runAfterDelay(45,()->h.assertTrue(CelestialSpell.active(l,player.getUUID(),SKYFALL),"no collision payload"));
        h.runAfterDelay(249,()->{
            h.assertTrue(l.getBlockState(p.below()).is(Blocks.STONE) && l.isEmptyBlock(p)
                    && cow.getHealth()==10 && cow.getTicksFrozen()==0 && !cow.isOnFire(),"preview changed world");
            cow.discard();player.discard();h.succeed();
        });
    }

    @GameTest(template="survival_qa_room",batch="protected_celestial",timeoutTicks=180)
    public static void noBlastKeepsDamageButProtectsGround(GameTestHelper h) {
        var l=h.getLevel();
        var p=center(h);
        var player=owner(h);
        l.setBlockAndUpdate(p.below(),Blocks.STONE.defaultBlockState());
        var cow=victim(h,p.east(2));
        for (var id:List.of("skyfall","permafrost","solar_descent"))
            h.assertTrue(cast(player,"no_blast",id)==60,"no blast "+id);
        h.runAfterDelay(48,()->h.assertTrue(cow.getTicksFrozen()>0 && l.isEmptyBlock(p.east()),"cage or no cold"));
        h.runAfterDelay(142,()->{
            h.assertTrue(l.getBlockState(p.below()).is(Blocks.STONE) && l.isEmptyBlock(p)
                    && !cow.isAlive(),"no blast suppressed damage or changed ground");
            player.discard();h.succeed();
        });
    }

    @GameTest(template="survival_qa_room", batch="sun_chain", timeoutTicks=820)
    public static void sunsExpireIndependently(GameTestHelper h) {
        var level = h.getLevel();
        var player = owner(h);
        var other = owner(h);
        h.runAfterDelay(330, () -> {
            h.assertTrue(CelestialSpell.sunCount(level)==0, "previous field leaked");
            h.assertTrue(cast(player,"harmless","solar_descent")==60 && CelestialSpell.sunCount(level)==1,"one sun");
        });
        h.runAfterDelay(360, () -> {
            for (int i=0;i<9;i++) h.assertTrue(cast(player,"harmless","solar_descent")==60,"repeat");
            h.assertTrue(CelestialSpell.sunCount(level)==10,"ten separate casts");
            h.assertTrue(cast(other,"harmless","solar_descent")==60 && CelestialSpell.sunCount(level)==11,
                    "eleventh sun in the same dimension");
        });
        h.runAfterDelay(395, () -> {
            h.assertTrue(cast(player,"harmless","gamma","solar_descent")==60
                    && CelestialSpell.sunCount(level)==13, "copied sun and original");
            h.assertTrue(cast(player,"harmless","split_ten","solar_descent")==60
                    && CelestialSpell.sunCount(level)==23, "split count");
        });
        h.runAfterDelay(653, () -> h.assertTrue(CelestialSpell.sunCount(level)==22, "first expiry"));
        h.runAfterDelay(686, () -> h.assertTrue(CelestialSpell.sunCount(level)==12, "group expiry"));
        h.runAfterDelay(718, () -> {
            h.assertTrue(CelestialSpell.sunCount(level)==0,"last expiry");
            player.discard(); other.discard(); h.succeed();
        });
    }

    @GameTest(template="survival_qa_room")
    public static void compactSunSync(GameTestHelper h) {
        var l=h.getLevel();
        var packet = new SolarSkyPayload(l.dimension().location(), 10, true, true, List.of(
                new SolarSkyPayload.Wave(0,320,0,10,Vec3.ZERO,0,0,Vec3.ZERO),
                new SolarSkyPayload.Wave(10,320,10,1000000,Vec3.ZERO,0,0,Vec3.ZERO)));
        var b = new RegistryFriendlyByteBuf(Unpooled.buffer(),l.registryAccess(),ConnectionType.NEOFORGE);
        try {
            SolarSkyPayload.CODEC.encode(b,packet);
            h.assertTrue(b.readableBytes()<128, "packet scaled with number of suns");
            var read = SolarSkyPayload.CODEC.decode(b);
            h.assertTrue(read.equals(packet) && !b.isReadable() && read.count(319)==1000010
                    && read.count(320)==1000000 && read.count(330)==0, "sun count drift on sync");
        } finally { b.release(); }
        h.succeed();
    }

    @GameTest(template="survival_qa_room", batch="sun_body", timeoutTicks=1080)
    public static void flightToSun(GameTestHelper h) {
        var level = h.getLevel();
        var player = owner(h);
        Vec3 up = new Vec3(0,1,0);
        h.runAfterDelay(330, () -> {
            h.assertTrue(CelestialSpell.sunCount(level)==0,"dirty sky");
            long clock = level.getDayTime();
            level.setDayTime(6000);
            try {
                h.assertTrue(castAlong(player,up,"lifetime_extend","no_blast","solar_descent")==60,"extended sun");
                h.assertTrue(castAlong(player,up,"harmless","solar_descent")==60,"second sun");
            } finally { level.setDayTime(clock); }
            var suns = SolarBodies.positions(level);
            var sun = suns.getFirst();
            h.assertTrue(suns.size()==2 && sun.center().y==10000 && !sun.equals(suns.get(1)), "world positions");
            Vec3 limb = sun.center().add(0,-sun.radius(),0);
            var inside = victim(h, BlockPos.containing(limb.add(0,5,0)));
            var outside = victim(h, BlockPos.containing(limb.add(0,-5,0)));
            var protectedCow = victim(h, BlockPos.containing(limb.add(2,5,0)));
            protectedCow.addEffect(new MobEffectInstance(ModEffects.SUN_SIGHT, 40));
            h.runAfterDelay(15, () -> {
                h.assertTrue(!inside.isAlive() && outside.getHealth()==10 && !outside.isOnFire(),"surface contact");
                h.assertTrue(protectedCow.getHealth()==10 && protectedCow.isOnFire(), "sun sight failed inside sun");
                protectedCow.discard();
                outside.discard();
                player.setPos(limb.add(0,-5,0));
                castAlong(player,up,"harmless","spark");
            });
            h.runAfterDelay(18, () -> {
                h.assertTrue(SolarBodies.positions(level).equals(suns),"harmless beam moved sun");
                h.assertTrue(castAlong(player,up,"spark")==60,"beam cast");
            });
            h.runAfterDelay(22, () -> {
                var moved = SolarBodies.positions(level);
                h.assertTrue(moved.getFirst().center().y>10010 && moved.get(1).equals(suns.get(1)), "beam hit wrong sun");
                player.setPos(moved.getFirst().center().add(0,sun.radius()+6,0));
                h.assertTrue(cast(player,"mini_magic_bolt")==60,"projectile cast");
            });
            h.runAfterDelay(34, () -> {
                var moved = SolarBodies.positions(level);
                h.assertTrue(moved.getFirst().center().y<10000 && moved.get(1).equals(suns.get(1)), "projectile did not push down");
                player.setPos(center(h).getBottomCenter().add(0,10,0));
                h.assertTrue(castAlong(player,up,"black_hole")==60,"black hole cast");
            });
            h.runAfterDelay(82, () -> {
                var pulled = SolarBodies.positions(level);
                h.assertTrue(pulled.getFirst().center().y<9700 && pulled.get(1).equals(suns.get(1)), "well did not isolate one sun");
                player.discard();
            });
        });
        h.runAfterDelay(656, () -> h.assertTrue(CelestialSpell.sunCount(level)==1,"extension not applied"));
        h.runAfterDelay(977, () -> {
            h.assertTrue(CelestialSpell.sunCount(level)==0,"extended lifetime did not expire");
            h.succeed();
        });
    }
}
