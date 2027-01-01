package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.BlackHole;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import static com.hkin.programmable_staff.alchemy.OpusItems.*;
import static com.hkin.programmable_staff.component.ModDataComponents.STAFF_DATA;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class RubedoGameTests {
    private static final String ROOM = "survival_qa_room";

    private static ServerPlayer enter(GameTestHelper h, ServerLevel end, BlockPos base) {
        var profile = new GameProfile(UUID.randomUUID(), "rubedo_test");
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var p = new ServerPlayer(end.getServer(), h.getLevel(), profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        end.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(end,base.getX()+.5,base.getY()+1,base.getZ()+.5,0,-90);
        for (var b : BlockPos.betweenClosed(base.offset(-1,-1,-1),base.offset(1,-1,1)))
            end.setBlockAndUpdate(b,Blocks.IRON_BLOCK.defaultBlockState());
        end.setBlockAndUpdate(base,Blocks.BEACON.defaultBlockState());
        return p;
    }

    // Record movement after vanilla physics and before the level resolves collisions.
    @SubscribeEvent
    public static void sample(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity i && i.getTags().contains("qa_rubedo")) {
            Vec3 delta = i.position().subtract(i.xOld,i.yOld,i.zOld);
            if (delta.lengthSqr() > .0001 && Math.abs(i.getX()) < 5 && i.getItem().getCount()==1)
                System.out.printf(Locale.ROOT,"[rubedo] t=%d %s x=%.4f y=%.4f z=%.4f speed=%.5f v=(%.5f,%.5f,%.5f)%n",
                        i.level().getGameTime(),i.getItem(),i.getX(),i.getY(),i.getZ(),delta.length(),delta.x,delta.y,delta.z);
        }
    }

    private static ItemEntity rest(ServerPlayer p, Vec3 at, Item item, int count) {
        var drop=material(p,at,item,count);
        p.level().addFreshEntity(drop);
        return drop;
    }

    private static ItemEntity material(ServerPlayer p, Vec3 at, Item item, int count) {
        var drop = new ItemEntity(p.level(),at.x,at.y,at.z,new ItemStack(item,count),0,0,0);
        drop.setThrower(p);
        drop.addTag("qa_rubedo");
        return drop;
    }

    private static boolean awarded(ServerPlayer p) {
        var id=ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"opus/rubedo");
        return p.getAdvancements().getOrStartProgress(p.server.getAdvancements().get(id)).isDone();
    }

    @GameTest(template=ROOM,batch="drop_core")
    public static void ordinaryWellKeepsDrops(GameTestHelper h) {
        var level=h.getLevel();
        var center=h.absoluteVec(new Vec3(3.5,60,3.5));
        var shot=com.hkin.programmable_staff.entity.ModEntities.BLACK_HOLE.get().create(level);
        shot.setPos(center);
        var drop=new ItemEntity(level,center.x+2,center.y-.125,center.z,new ItemStack(Items.IRON_INGOT,41),0,0,0);
        level.addFreshEntity(drop);
        shot.addTag(StaffCasting.TAG_HARMLESS);
        BlackHole.attract(level,shot);
        h.assertTrue(drop.getDeltaMovement().lengthSqr()==0,"harmless pull");
        shot.removeTag(StaffCasting.TAG_HARMLESS);
        BlackHole.attract(level,shot);
        h.assertTrue(drop.getDeltaMovement().x<0,"regular well did not pull");
        drop.setPos(center.add(0,-.125,0));
        BlackHole.attract(level,shot);
        BlackHole.collapse(level,shot,center);
        h.assertTrue(drop.isAlive() && drop.getItem().is(Items.IRON_INGOT) && drop.getItem().getCount()==41,"core consumed stack");
        drop.discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="rubedo_well",timeoutTicks=270)
    public static void survivalBlackHoleOnIce(GameTestHelper h) {
        var end = h.getLevel().getServer().getLevel(Level.END);
        var base = new BlockPos(1,190,0);
        var p = enter(h,end,base);
        var floor = base.above(10);
        var mid = Vec3.atBottomCenterOf(floor.above());
        for (var b:BlockPos.betweenClosed(floor.offset(-4,0,-1),floor.offset(4,0,6)))
            end.setBlockAndUpdate(b,Blocks.ICE.defaultBlockState());
        h.runAfterDelay(100,()->{
            h.assertTrue(Conjunction.beam(end,mid),"missing live beam through ice");
            h.assertTrue(!awarded(p) && !p.isCreative(),"invalid starting player");
            var sun = rest(p,mid.add(-3,0,0),SUN.get(),1);
            var moon = rest(p,mid.add(3,0,0),MOON.get(),1);
            var stack = rest(p,mid.add(0,0,3),Items.DIAMOND,17);
            var outside = rest(p,mid.add(0,0,5),Items.EMERALD,9);
            var wand=ModItems.ref("master_staff").toStack();
            var staff=(StaffItem)wand.getItem();
            var runes=List.of(ModItems.ref("rune_no_blast").getId(),ModItems.ref("rune_black_hole").getId());
            wand.set(STAFF_DATA.get(),new StaffData(-1,0,0,0,runes));
            p.setItemInHand(InteractionHand.MAIN_HAND,wand);
            h.assertTrue(staff.use(end,p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"use rejected");
            int chant=staff.chantDurationTicks(wand);
            h.runAfterDelay(chant,()->{
                h.assertTrue(sun.onGround() && moon.onGround() && !awarded(p),"materials not at rest");
                staff.releaseUsing(wand,end,p,staff.getUseDuration(wand,p)-chant);
                p.stopUsingItem();
                var wells=end.getEntitiesOfClass(ElementalProjectile.class,p.getBoundingBox().inflate(4),ElementalProjectile::isBlackHole);
                h.assertTrue(wells.size()==1,"missing real cast");
                var well=wells.getFirst();
                System.out.println("[rubedo] cast "+end.getGameTime()+" player="+p.position()+" well="+well.position()+" velocity="+well.getDeltaMovement());
                h.runAfterDelay(34,()->{
                    h.assertTrue(well.isAlive() && stack.distanceToSqr(mid)<1,"drop not drawn in");
                    h.assertTrue(sun.getItem().is(STONE.get()) && !moon.isAlive() && awarded(p),"no fusion or advancement");
                    System.out.println("[rubedo] fusion confirmed t="+end.getGameTime()+" stone="+sun.position()+" advancement="+awarded(p));
                });
                h.runAfterDelay(75,()->{
                    h.assertTrue(!well.isAlive(),"well has not collapsed");
                    h.assertTrue(stack.isAlive() && stack.getItem().is(Items.DIAMOND) && stack.getItem().getCount()==17,"consumed drops");
                    h.assertTrue(outside.isAlive() && outside.distanceToSqr(mid.add(0,0,5))<.0001,"range overrun");
                    h.assertTrue(sun.isAlive() && sun.getItem().is(STONE.get()) && sun.getItem().getCount()==1,"stone lost");
                    p.teleportTo(mid.x,mid.y,mid.z);
                    // The embedded connection does not run the normal client movement loop.
                    p.doTick();
                    h.runAfterDelay(5,()->{
                        h.assertTrue(p.getInventory().countItem(STONE.get())==1 && p.getInventory().countItem(Items.DIAMOND)==17,"pickup failed "+p.position()+" stone="+sun.position()+" diamonds="+stack.position());
                        System.out.println("[rubedo] pickup stone=1 diamonds=17 outside=9 after collapse");
                        outside.discard();
                        p.server.getPlayerList().remove(p);
                        for(var b:BlockPos.betweenClosed(floor.offset(-4,0,-1),floor.offset(4,0,6)))
                            end.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());
                        for(var b:BlockPos.betweenClosed(base.offset(-1,-1,-1),base.offset(1,0,1)))
                            end.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template=ROOM,batch="rubedo_water_44",timeoutTicks=720)
    public static void waterLane44(GameTestHelper h) { waterLane(h,44); }

    @GameTest(template=ROOM,batch="rubedo_water_53",timeoutTicks=720)
    public static void waterLane53(GameTestHelper h) { waterLane(h,53); }

    @GameTest(template=ROOM,batch="rubedo_water_71",timeoutTicks=720)
    public static void waterLane71(GameTestHelper h) { waterLane(h,71); }

    @GameTest(template=ROOM,batch="rubedo_water_89",timeoutTicks=720)
    public static void waterLane89(GameTestHelper h) { waterLane(h,89); }

    @GameTest(template=ROOM,batch="rubedo_gates",timeoutTicks=850)
    public static void synchronizedWaterGates(GameTestHelper h) { waterLane(h,71,true); }

    private static void waterLane(GameTestHelper h,int length) {
        waterLane(h,length,false);
    }

    private static void waterLane(GameTestHelper h,int length,boolean gates) {
        var end=h.getLevel().getServer().getLevel(Level.END);
        var base=new BlockPos(-2,203,-1);
        var p=enter(h,end,base);
        var floor=base.above(10);
        var mid=Vec3.atBottomCenterOf(floor.above());
        int chunks = 1 + (length + 2) / 16;
        for (int chunk=-chunks;chunk<chunks;chunk++) end.setChunkForced(chunk,-1,true);
        for (int x=-length-1;x<=length+1;x++) {
            var b=floor.offset(x,0,0);
            end.setBlockAndUpdate(b,x==0?Blocks.ICE.defaultBlockState():Blocks.BLUE_ICE.defaultBlockState());
            for (int z:new int[]{-1,1}) end.setBlockAndUpdate(b.offset(0,1,z),Blocks.GLASS.defaultBlockState());
            if (Math.abs(x)==length+1) end.setBlockAndUpdate(b.above(),Blocks.GLASS.defaultBlockState());
            else if (x%9==0) end.setBlockAndUpdate(b.above(),Blocks.OAK_WALL_SIGN.defaultBlockState());
        }
        for (int x=8;x<=length;x+=9) for (int sign:new int[]{-1,1})
            end.setBlockAndUpdate(floor.offset(sign*x,1,0),Blocks.WATER.defaultBlockState());
        if (gates) for (int sign:new int[]{-1,1})
            end.setBlockAndUpdate(floor.offset(sign*length,2,0),Blocks.IRON_TRAPDOOR.defaultBlockState());
        h.runAfterDelay(150,()->{
            h.assertTrue(Conjunction.beam(end,mid),"water lane beam");
            for(int x=1;x<=length;x++) for (int sign:new int[]{-1,1}) {
                boolean wet=!end.getFluidState(floor.offset(sign*x,1,0)).isEmpty();
                h.assertTrue(wet==(x%9!=0),"water state at "+sign*x+" "+end.getBlockState(floor.offset(sign*x,1,0))+" wall="+end.getBlockState(floor.offset(sign*x,1,1)));
            }
            double height = gates ? 1.1875 : .65;
            var sun=rest(p,mid.add(-length,height,0),SUN.get(),1);
            var moon=material(p,mid.add(length,height,0),MOON.get(),1);
            // Resting vanilla drops check their support every four ticks, staggered by ID.
            // Load the gates in sequence so both drops recheck on the same tick when released.
            if (gates) h.runAfterDelay(1,()->end.addFreshEntity(moon));
            else end.addFreshEntity(moon);
            if (gates) h.runAfterDelay(30,()->{
                h.assertTrue(sun.onGround() && moon.onGround(),"materials not resting on gates");
                for (int sign:new int[]{-1,1})
                    end.setBlockAndUpdate(floor.offset(sign*length,2,1),Blocks.REDSTONE_BLOCK.defaultBlockState());
                System.out.println("[water] gates opened t="+end.getGameTime());
            });
            System.out.println("[water] length="+length+" gates="+gates+" start t="+end.getGameTime()+" sun="+sun.position()+" moon="+moon.position());
            // Check the short control at the first crossing, before the current sweeps
            // both pieces back. Give longer runs time to finish the fusion pause.
            h.runAfterDelay(length==44 ? 81 : 180,()->{
                h.assertTrue(end.getBlockState(floor).is(Blocks.ICE) && Conjunction.beam(end,mid),"damaged lane or beam");
                System.out.println("[water] length="+length+" end sun="+sun.position()+" moon="+moon.position()+" fused="+awarded(p));
                if (length==44) {
                    h.assertTrue(!awarded(p) && sun.getItem().is(SUN.get()) && moon.getItem().is(MOON.get())
                            && sun.position().distanceTo(mid)<1 && moon.position().distanceTo(mid)<1,"short lane control");
                } else {
                    h.assertTrue(awarded(p) && !moon.isAlive() && sun.isAlive() && sun.getItem().is(STONE.get())
                            && sun.getItem().getCount()==1 && sun.position().distanceTo(mid)<1,"water fusion failed");
                }
                if (gates) for (int sign:new int[]{-1,1}) {
                    end.setBlockAndUpdate(floor.offset(sign*length,2,1),Blocks.AIR.defaultBlockState());
                    end.setBlockAndUpdate(floor.offset(sign*length,2,0),Blocks.AIR.defaultBlockState());
                }
                sun.discard(); moon.discard();
                for (int x=-length;x<=length;x++) end.setBlockAndUpdate(floor.offset(x,1,0),Blocks.AIR.defaultBlockState());
                for(var b:BlockPos.betweenClosed(floor.offset(-length-1,0,-1),floor.offset(length+1,1,1)))
                    end.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());
                for(var b:BlockPos.betweenClosed(base.offset(-1,-1,-1),base.offset(1,0,1)))
                    end.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState());
                for (int chunk=-chunks;chunk<chunks;chunk++) end.setChunkForced(chunk,-1,false);
                p.server.getPlayerList().remove(p);
                h.succeed();
            });
        });
    }
}

