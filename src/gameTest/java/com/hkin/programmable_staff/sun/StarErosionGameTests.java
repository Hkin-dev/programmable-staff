package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Consumer;

import static com.hkin.programmable_staff.sun.SunQuestGameTests.grown;
import static com.hkin.programmable_staff.sun.SunQuestGameTests.player;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class StarErosionGameTests {
    private static final String ROOM = "survival_qa_room";

    private static void place(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    @GameTest(template=ROOM, batch="sun_erosion_surfaces")
    public static void twoDistinctRimsAndFiniteReach(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        try {
            for (boolean dark : new boolean[]{false,true}) {
                int r=dark ? 48 : 40;
                var s=grown(level, Vec3.atCenterOf(at),dark,p);
                place(level,at.above(r),Blocks.STONE);
                place(level,at.below(r),Blocks.WATER);
                place(level,at.below(r+1),Blocks.NETHERRACK);
                place(level,at.below(r+2),Blocks.WATER);
                place(level,at.below(r+7),Blocks.OAK_LOG);
                place(level,at.below(r+16),Blocks.SAND);
                place(level,at.below(r+17),Blocks.OAK_LOG);
                SunTerrain.sweep(level,s,p,1);
                h.assertTrue(level.isEmptyBlock(at.above(r)) && level.isEmptyBlock(at.below(r)),
                        "solid ceiling or water inside the sphere survived "+s.phase);
                h.assertTrue(level.getBlockState(at.below(r+1)).is(dark?Blocks.BASALT:Blocks.MAGMA_BLOCK)
                        && level.getBlockState(at.below(r+2)).is(dark?Blocks.BASALT:Blocks.GLASS),
                        "rock and water did not line the cut "+s.phase);
                h.assertTrue(level.isEmptyBlock(at.below(r+7))
                        && level.getBlockState(at.below(r+16)).is(dark?Blocks.BASALT:Blocks.GLASS)
                        && level.getBlockState(at.below(r+17)).is(Blocks.OAK_LOG),
                        "vegetation or fringe cutoff "+s.phase);
                for(int i=-65;i<=48;i++) place(level,at.above(i),Blocks.AIR);
            }
        } finally {
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_erosion_protection")
    public static void respectsPermissionsPausesAndCancelledEvents(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        var s=grown(level,Vec3.atCenterOf(at),true,p);
        var rule=level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean old=rule.get();
        int[] calls={0,0};
        Consumer<BlockEvent.BreakEvent> denyBreak=e->{
            if (e.getPlayer()==p && e.getPos().equals(at.above())) {
                calls[0]++;
                e.setCanceled(true);
            }
        };
        Consumer<BlockEvent.EntityPlaceEvent> denyPlace=e->{
            if (e.getEntity()==p && e.getPos().equals(at.below(49))) {
                calls[1]++;
                e.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class,denyBreak);
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class,denyPlace);
        try {
            place(level,at,Blocks.STONE);
            place(level,at.above(),Blocks.STONE);
            place(level,at.above(2),Blocks.OBSIDIAN);
            place(level,at.above(3),Blocks.CHEST);
            place(level,at.above(4),Blocks.BEDROCK);
            place(level,at.above(5),Blocks.REINFORCED_DEEPSLATE);
            place(level,at.below(49),Blocks.NETHERRACK);
            rule.set(false,level.getServer());
            SunTerrain.sweep(level,s,p,1);
            rule.set(true,level.getServer());
            SunTerrain.sweep(level,s,null,1);
            s.stable=true;
            SunTerrain.sweep(level,s,p,1);
            s.stable=false;
            s.chilled=1;
            SunTerrain.sweep(level,s,p,1);
            h.assertTrue(s.erosionOrigin==null && level.getBlockState(at).is(Blocks.STONE),
                    "advanced through a pause or missing build permission");
            s.chilled=0;
            SunTerrain.sweep(level,s,p,1);
            h.assertTrue(calls[0]==1 && calls[1]==1 && level.isEmptyBlock(at)
                    && level.getBlockState(at.above()).is(Blocks.STONE)
                    && level.getBlockState(at.below(49)).is(Blocks.NETHERRACK),"break/place protection bypassed");
            h.assertTrue(level.getBlockState(at.above(2)).is(Blocks.OBSIDIAN)
                    && level.getBlockEntity(at.above(3)) != null
                    && level.getBlockState(at.above(4)).is(Blocks.BEDROCK)
                    && level.getBlockState(at.above(5)).is(Blocks.REINFORCED_DEEPSLATE),
                    "protected material removed");
        } finally {
            NeoForge.EVENT_BUS.unregister(denyBreak);
            NeoForge.EVENT_BUS.unregister(denyPlace);
            rule.set(old,level.getServer());
            for (int i=0;i<=5;i++) place(level,at.above(i),Blocks.AIR);
            place(level,at.below(49),Blocks.AIR);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_erosion_resume")
    public static void savesPartialColumnsAndSharesBudget(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        var s=grown(level,Vec3.atCenterOf(at),false,p);
        var volume=BlockPos.betweenClosed(at.offset(-3,-24,-3),at.offset(3,24,3));
        try {
            for (var pos : volume) place(level,pos,Blocks.STONE);
            h.assertTrue(CultivatedStar.load(s.save()).erosionOrigin==null, "old save started partway through");
            int removed=0;
            for(int count : new int[]{1,4,8}) {
                SunTerrain.sweep(level,s,p,count);
                int now=0;
                for(var pos : volume) if(level.isEmptyBlock(pos)) now++;
                h.assertTrue(now-removed==768/Math.max(2,count),"write limit "+(now-removed)+" for "+count);
                removed=now;
                var restored=CultivatedStar.load(s.save());
                h.assertTrue(restored.erosionOrigin.equals(at) && restored.erosionCursor==s.erosionCursor
                        && (s.erosionCursor&255)>0, "lost position within a cut");
                s=restored;
            }
            s.previous=s.center=s.center.add(8,0,0);
            SunTerrain.sweep(level,s,p,1);
            h.assertTrue(s.erosionOrigin.equals(at.east(8)),"old crater dragged after a move");
        } finally {
            for(var pos : volume) place(level,pos,Blocks.AIR);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_erosion_stride")
    public static void fractionalStrideDoesNotCutSameFloorTwice(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        try {
            for(int sign : new int[]{-1,1}) {
                for (int i=1;i<=6;i++) for(int j=1;j<=13;j++)
                    place(level,at.south(sign*i).below(j),Blocks.STONE);
                var s=grown(level,Vec3.atCenterOf(at),true,p);
                for(int step=0;step<4;step++) {
                    s.previous=s.center;
                    s.center=s.center.add(0,0,sign*1.55);
                    SunTerrain.sweep(level,s,p,1);
                }
                for(int i=1;i<=6;i++) h.assertTrue(level.getBlockState(at.south(sign*i).below(10)).is(Blocks.BASALT),
                        "uneven track on fractional step "+sign*i);
            }
        } finally {
            for(int i=-6;i<=6;i++) for(int j=1;j<=13;j++) place(level,at.south(i).below(j),Blocks.AIR);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_erosion_canopy")
    public static void movingCutLeavesItsOwnFloorIntact(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        try {
            for(boolean dark : new boolean[]{false,true}) {
                // A low pass through a tree over solid rock. A pass that
                // merely scorches the old surface then widens will erase it.
                place(level,at.above(16),Blocks.DARK_OAK_LEAVES);
                place(level,at.above(14),Blocks.MUSHROOM_STEM);
                place(level,at.above(10),Blocks.STONE);
                for(int i=1;i<=15;i++) place(level,at.below(i),Blocks.STONE);
                var s=grown(level,Vec3.atCenterOf(at),dark,p);
                s.previous=s.center.add(-1.55,0,0);
                SunTerrain.sweep(level,s,p,1);
                h.assertTrue(level.isEmptyBlock(at.above(16)) && level.isEmptyBlock(at.above(14))
                        && level.getBlockState(at.above(10)).is(Blocks.STONE),"canopy or roof "+s.phase);
                int bottom=dark ? 10 : 8;
                h.assertTrue(level.isEmptyBlock(at.below(bottom-1))
                        && level.getBlockState(at.below(bottom)).is(dark?Blocks.BASALT:Blocks.MAGMA_BLOCK)
                        && level.getBlockState(at.below(bottom+1)).is(Blocks.STONE),"lost finished floor "+s.phase);
            }
        } finally {
            for(int i=-15;i<=16;i++) place(level,at.above(i),Blocks.AIR);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_erosion_flight")
    public static void fastTravelLeavesContinuousBoreAndSurfaceTrace(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,4,4)).atY(185);
        var p=player(level,Vec3.atCenterOf(at.above(70)));
        var dark=grown(level,Vec3.atCenterOf(at),true,p);
        try {
            dark.previous=dark.center.add(0,48,0);
            for(int i=0;i<=48;i++) place(level,at.above(i),Blocks.DEEPSLATE);
            SunTerrain.sweep(level,dark,p,1);
            for(int i=0;i<=48;i++) h.assertTrue(level.isEmptyBlock(at.above(i)),"48 m/tick gap at "+i);
            for(boolean night : new boolean[]{true,false}) {
                var s=grown(level,Vec3.atCenterOf(at.east(6)),night,p);
                s.previous=s.center.add(-12,0,0);
                for(int i=-6;i<=6;i++) {
                    place(level,at.east(i),Blocks.STONE);
                    place(level,at.east(i).below(27),Blocks.GRASS_BLOCK);
                }
                SunTerrain.sweep(level,s,p,1);
                for(int i=-5;i<=6;i++) {
                    h.assertTrue(level.isEmptyBlock(at.east(i)),"missed wall "+i);
                    h.assertTrue(level.getBlockState(at.east(i).below(27)).is(night?Blocks.AIR:Blocks.MAGMA_BLOCK),
                            "missed low pass "+i+" "+s.phase);
                }
            }
        } finally {
            for (int i=-6;i<=6;i++) place(level,at.east(i).below(27),Blocks.AIR);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }
}
