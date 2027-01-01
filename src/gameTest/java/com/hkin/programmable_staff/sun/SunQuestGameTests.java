package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.network.SunQuestPayload;
import com.hkin.programmable_staff.spell.*;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class SunQuestGameTests {
    private static final String ROOM = "survival_qa_room";

    // makeMockServerPlayerInLevel always answers true to isCreative(), even in Survival.
    static ServerPlayer player(ServerLevel level, Vec3 pos) {
        return player(level, pos, new GameProfile(UUID.randomUUID(), "sun_test"));
    }

    private static ServerPlayer player(ServerLevel level, Vec3 pos, GameProfile profile) {
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var p = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        p.setNoGravity(true);
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    static ItemEntity drop(ServerLevel l, Vec3 at, Item item, int n, ServerPlayer p) {
        var e = new ItemEntity(l,at.x,at.y,at.z,new ItemStack(item,n),0,0,0);
        if (p != null) e.setThrower(p);
        e.setNoGravity(true);
        e.setNeverPickUp();
        if (!l.addFreshEntity(e)) throw new AssertionError("rejected drop " + item);
        return e;
    }

    static CultivatedStar grown(ServerLevel l, Vec3 center, boolean dark, ServerPlayer p) {
        var s = new CultivatedStar(l.dimension(),center);
        s.phase = dark ? DARK : SUN;
        s.elements = dark ? 31 : 15;
        if (p != null) s.join(p.getUUID());
        return s;
    }

    private static void close(ServerPlayer p) {
        p.server.getPlayerList().remove(p);
    }

    @GameTest(template=ROOM)
    public static void fuseNeedsBothThresholdsWithinTwentyTicks(GameTestHelper h) {
        var window = new SunAlchemy.Ignition();
        for (int i=0;i<99;i++) h.assertTrue(!window.record(90, 50),"too few explosions");
        h.assertTrue(!window.record(110, 4),"tick 20 is outside a rolling second");
        for (int i=0;i<98;i++) h.assertTrue(!window.record(112, 4),"stale burst counted");
        h.assertTrue(!window.record(114, 3.999),"insufficient total power");
        h.assertTrue(window.record(129, 1),"valid rolling burst rejected");
        h.assertTrue(!window.record(130, .5),"oldest bucket still present");
        h.assertTrue(!window.record(135, 1000),"must still require a hundred events");
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_blast")
    public static void hundredExplosionsCreateOneUnpickableEgg(GameTestHelper h) {
        var l = h.getLevel();
        var at = h.absoluteVec(new Vec3(4.5,134,4.5));
        var p = player(l,at.add(0,16,0));
        var data = SunLedger.get(l.getServer());
        var stone = drop(l,at,SunItems.STONE.get(),1,p);
        for (int i=0;i<100;i++) {
            var origin = at.add(0,-8,0);
            l.explode(null,origin.x,origin.y,origin.z,4,Level.ExplosionInteraction.NONE);
            h.assertTrue(stone.isAlive() == (i<99),"incorrect ignition after "+(i+1));
        }
        var egg=data.stars.stream().filter(s -> s.members.contains(p.getUUID())).findFirst().orElseThrow();
        h.assertTrue(egg.phase==EGG && egg.center.equals(at) && egg.radius()==1 && egg.velocity.equals(Vec3.ZERO),"egg size and location");
        data.deliver(l.getServer());
        h.assertTrue(SunStep.IGNITION.done(p),"missing ignition advancement");
        data.stars.remove(egg);
        close(p);
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_lives")
    public static void livingVictimsAndBothBranches(GameTestHelper h) {
        var l=h.getLevel();
        var at=h.absoluteVec(new Vec3(4.5,4,4.5));
        var p=player(l,at.add(0,40,0));
        var data = new SunLedger();
        var egg = new CultivatedStar(l.dimension(),at);
        egg.join(p.getUUID());
        var area=new AABB(at,at).inflate(4);
        var stand=h.spawn(EntityType.ARMOR_STAND,new BlockPos(4,4,4));
        var crushed=h.spawn(EntityType.PIG,new BlockPos(4,4,4));
        crushed.hurt(l.damageSources().cramming(),100);
        var slain=h.spawn(EntityType.CHICKEN,new BlockPos(4,4,4));
        slain.hurt(l.damageSources().playerAttack(p),100);
        var saved=h.spawn(EntityType.PIG,new BlockPos(4,4,4));
        saved.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.TOTEM_OF_UNDYING));
        SunLife.advance(l,data,egg);
        h.assertTrue(egg.kills==0 && stand.isAlive() && saved.isAlive() && saved.getOffhandItem().isEmpty(),
                "totem, player, cramming or armour stand counted "+egg.kills);
        saved.discard();
        stand.discard();
        SurvivalSummons.summon(l,p.getUUID(),"pig",at);
        h.assertTrue(!l.getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class,area,Entity::isAlive).isEmpty(),"no summoned pig");
        SunLife.advance(l,data,egg);
        h.assertTrue(egg.kills==1,"summoned pig should count exactly once, got "+egg.kills);
        for (int i=1;i<100;i++) {
            var victim = switch(i%4) {
                case 0 -> h.spawn(EntityType.PIG,new BlockPos(4,4,4));
                case 1 -> h.spawn(EntityType.CHICKEN,new BlockPos(4,4,4));
                case 2 -> h.spawn(EntityType.BEE,new BlockPos(4,4,4));
                default -> h.spawn(EntityType.ZOMBIE,new BlockPos(4,4,4));
            };
            victim.setHealth(4);
            SunLife.advance(l,data,egg);
            h.assertTrue(egg.kills==i+1 && !victim.isAlive(),"wrong count at "+i+" got "+egg.kills);
            if (i==98) h.assertTrue(egg.phase==EGG,"hatched too soon");
            victim.discard();
        }
        h.assertTrue(egg.phase==CHILD && egg.radius()==4,"child did not hatch");
        data.deliver(l.getServer());
        h.assertTrue(SunStep.SACRIFICE.done(p) && SunStep.CHILD.done(p),"life advancements");
        for (boolean dark : new boolean[]{false,true}) {
            var child = dark ? new CultivatedStar(l.dimension(),at) : egg;
            child.phase=CHILD;
            child.chilled=200;
            child.join(p.getUUID());
            int i=0;
            for (var kind : List.of(SunItems.EARTH,SunItems.FIRE,SunItems.WATER,SunItems.AIR)) {
                if (dark && i==3) {
                    drop(l,at,SunItems.CORRUPT.get(),1,p);
                    SunLife.advance(l,data,child);
                    h.assertTrue(child.phase==CHILD && child.radius()==12 && child.has(SunItems.CORRUPT),"corruption replaced an element");
                }
                var stack=drop(l,at,kind.get(),2,p);
                SunLife.advance(l,data,child);
                SunLife.advance(l,data,child);
                h.assertTrue(stack.isAlive() && stack.getItem().getCount()==1,"duplicate consumed "+kind);
                stack.discard();
                int radius=new int[]{6,8,12,dark?24:16}[i++];
                h.assertTrue(child.radius()==radius,"incorrect radius "+child.radius());
            }
            h.assertTrue(child.phase==(dark?DARK:SUN),"wrong branch");
            var late=drop(l,at,SunItems.CORRUPT.get(),1,p);
            SunLife.advance(l,data,child);
            h.assertTrue(late.isAlive() && child.phase==(dark?DARK:SUN),"corrupted a mature sun");
            late.discard();
        }
        data.deliver(l.getServer());
        h.assertTrue(SunStep.SUN.done(p) && SunStep.DARK.done(p),"missing birth advancements");
        h.assertTrue(p.getInventory().countItem(ModItems.ref("rune_solar_descent").get())==1,"first birth rune");
        data.award(p.getUUID(),SunStep.SUN);
        data.deliver(l.getServer());
        h.assertTrue(p.getInventory().countItem(ModItems.ref("rune_solar_descent").get())==1,"duplicate birth rune");
        close(p);
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_ritual", timeoutTicks=110)
    public static void elementalBlastsAndBeams(GameTestHelper h) {
        var l=h.getLevel();
        var center=h.absolutePos(new BlockPos(4,110,4));
        var at=Vec3.atCenterOf(center);
        var p=player(l,at.add(0,12,0));
        var blank=ModItems.BLANK_RUNE.get();
        var lava=center.offset(7,0,0);
        l.setBlock(lava,Blocks.LAVA.defaultBlockState(),Block.UPDATE_CLIENTS);
        var molten=drop(l,Vec3.atCenterOf(lava),blank,2,p);
        molten.hurt(l.damageSources().lava(),50);
        h.assertTrue(molten.isAlive(),"lost blank rune in lava");
        l.explode(null,molten.getX(),molten.getY(),molten.getZ(),4,Level.ExplosionInteraction.NONE);
        h.assertTrue(molten.isAlive() && molten.getItem().getCount()==1 && molten.getItem().is(blank),"incorrect lava stack");
        var byFire=l.getEntitiesOfClass(ItemEntity.class,molten.getBoundingBox().inflate(1),e->e.getItem().is(SunItems.FIRE.get()));
        h.assertTrue(byFire.size()==1,"no heart in lava");
        byFire.getFirst().discard();
        molten.discard();
        l.removeBlock(lava,false);
        var warden=EntityType.WARDEN.create(l);
        warden.setPos(at.add(-4,-1,0));
        var target=EntityType.COW.create(l);
        target.setPos(at.add(4,-.5,0));
        var ground=drop(l,at,blank,1,p);
        target.hurt(l.damageSources().sonicBoom(warden),1);
        h.assertTrue(ground.getItem().is(blank),"sonic boom without catalyst");
        l.setBlock(center.below(),Blocks.SCULK_CATALYST.defaultBlockState(),2);
        target.invulnerableTime=0;
        target.hurt(l.damageSources().sonicBoom(warden),1);
        h.assertTrue(ground.getItem().is(SunItems.EARTH.get()),"sonic boom over catalyst");
        ground.discard();
        l.removeBlock(center.below(),false);
        l.setBlock(center,Blocks.WATER.defaultBlockState(),2);
        var wet=drop(l,at,blank,1,p);
        var guardian=EntityType.GUARDIAN.create(l);
        guardian.setPos(at.add(-4,-.4,0));
        target.invulnerableTime=0;
        target.hurt(l.damageSources().indirectMagic(guardian,guardian),1);
        h.assertTrue(wet.getItem().is(blank),"laser without conduit");
        var conduit=center.offset(-10,0,0);
        for(int x=-2;x<=2;x++) for(int y=-2;y<=2;y++) for(int z=-2;z<=2;z++) {
            int max=Math.max(Math.max(Math.abs(x),Math.abs(y)),Math.abs(z));
            if(max<2 || x==0 || y==0 || z==0)
                l.setBlock(conduit.offset(x,y,z),(max==2?Blocks.PRISMARINE:Blocks.WATER).defaultBlockState(),2);
        }
        l.setBlock(conduit,Blocks.CONDUIT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,true),2);
        h.runAfterDelay(43,()->{
            h.assertTrue(SunAlchemy.fullConduit(l,center),"42-block frame did not activate");
            wet.setPos(at);
            wet.setDeltaMovement(Vec3.ZERO);
            target.invulnerableTime=0;
            target.hurt(l.damageSources().indirectMagic(guardian,guardian),1);
            h.assertTrue(wet.getItem().is(SunItems.WATER.get()),"guardian magic did not charge the blank");
            wet.discard();
            l.removeBlock(center,false);
            for(var pos:BlockPos.betweenClosed(conduit.offset(-2,-2,-2),conduit.offset(2,2,2))) l.removeBlock(pos,false);
            SunLedger.get(l.getServer()).deliver(l.getServer());
            h.assertTrue(SunStep.WATER.done(p)&&SunStep.EARTH.done(p)&&SunStep.FIRE.done(p),"missing elemental awards");
            close(p);
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_ritual",timeoutTicks=1400)
    public static void endRequiresRealDragonRitual(GameTestHelper h) {
        var end=h.getLevel().getServer().getLevel(Level.END);
        for (int x=-1;x<=0;x++) for(int z=-1;z<=0;z++) end.setChunkForced(x,z,true);
        h.runAfterDelay(10,()->waitForEnd(h,end));
    }

    private static void waitForEnd(GameTestHelper h, ServerLevel end) {
        for (int x=-1;x<=0;x++) for(int z=-1;z<=0;z++) {
            if (!end.isPositionEntityTicking(new BlockPos(16*x,85,16*z))) {
                h.runAfterDelay(5,()->waitForEnd(h,end));
                return;
            }
        }
        runRitual(h,end);
    }

    private static void runRitual(GameTestHelper h, ServerLevel end) {
        var origin=new BlockPos(0,85,0);
        var old=end.getDragonFight();
        var fakeHistory=new EndDragonFight.Data(false,true,true,false,java.util.Optional.empty(),
                java.util.Optional.of(origin),java.util.Optional.empty());
        var fight=new EndDragonFight(end,end.getSeed(),fakeHistory);
        end.setDragonFight(fight);
        var crystals=new java.util.ArrayList<EndCrystal>();
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var pos=Vec3.atBottomCenterOf(origin.above().relative(dir,2));
            end.getChunkAt(BlockPos.containing(pos));
            var crystal=new EndCrystal(end,pos.x,pos.y,pos.z);
            h.assertTrue(end.addFreshEntity(crystal),"crystal spawn failed");
            crystal.setBeamTarget(new BlockPos(0,128,0));
            crystals.add(crystal);
        }
        var first=crystals.getFirst();
        var hit=first.position().add(0,1,0).lerp(Vec3.atCenterOf(first.getBeamTarget()),.12);
        var blank=drop(end,hit,ModItems.BLANK_RUNE.get(),1,null);
        var miss=drop(end,hit.add(5,0,0),ModItems.BLANK_RUNE.get(),1,null);
        try {
            SunAlchemy.itemTick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Pre(blank));
            h.assertTrue(blank.getItem().is(ModItems.BLANK_RUNE.get()),"decorative crystal beam counted");
            h.assertTrue(end.getEntitiesOfClass(EndCrystal.class,new AABB(origin).inflate(8)).size()==4,
                    "ritual crystals outside the entity-ticking region "+end.getEntitiesOfClass(EndCrystal.class,new AABB(origin).inflate(8)));
            fight.tryRespawn();
            DragonRespawnAnimation.START.tick(end,fight,crystals,0,origin);
            SunAlchemy.itemTick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Pre(blank));
            SunAlchemy.itemTick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Pre(miss));
            h.assertTrue(blank.getItem().is(SunItems.CORRUPT.get()) && miss.getItem().is(ModItems.BLANK_RUNE.get()),"ritual beam intersection");
        } finally {
            blank.discard();
            miss.discard();
            crystals.forEach(Entity::discard);
            end.setDragonFight(old);
            for (int x=-1;x<=0;x++) for(int z=-1;z<=0;z++) end.setChunkForced(x,z,false);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="sun_ritual",timeoutTicks=80)
    public static void lightningUsesPhysicalAltitude(GameTestHelper h) {
        var l=h.getLevel();
        var at=h.absoluteVec(new Vec3(4,140,4));
        var p=player(l,at.add(0,12,0));
        var seed=drop(l,at,SunItems.SEED.get(),1,p);
        var above=new Vec3(at.x,1000,at.z);
        var air=drop(l,above,ModItems.BLANK_RUNE.get(),3,p);
        var below=drop(l,above.add(0,-.1,0),ModItems.BLANK_RUNE.get(),1,p);
        below.setInvulnerable(true);
        h.assertTrue(cast(p,new Vec3(0,-1,0),"lightning_ring","spark")==60,"hitscan lightning cast");
        StaffCasting.summonLightning(l,above);
        h.runAfterDelay(8,()->{
            var hearts=l.getEntitiesOfClass(ItemEntity.class,air.getBoundingBox().inflate(4),e->e.getItem().is(SunItems.AIR.get()));
            h.assertTrue(hearts.size()==1 && air.isAlive() && air.getItem().getCount()==2,"one rune per lightning bolt "+air);
            hearts.forEach(Entity::discard);
            h.assertTrue(below.getItem().is(ModItems.BLANK_RUNE.get()),"Y below 1000 counted");
            h.assertTrue(seed.isAlive() && seed.getItem().is(SunItems.STONE.get()),"lightning lost seed");
            for(var item:List.of(seed,air,below)) item.discard();
            var data=SunLedger.get(l.getServer());
            data.deliver(l.getServer());
            h.assertTrue(SunStep.AIR.done(p) && SunStep.STONE.done(p),"missing lightning advancements");
            close(p);
            h.succeed();
        });
    }

    static int cast(ServerPlayer p, Vec3 dir, String... ids) {
        var staff = ModItems.ref("test_staff").get().getDefaultInstance();
        var slots=java.util.Arrays.stream(ids).map(id -> ModItems.ref(
                id.equals("spark") ? "spell_rune_v2" : "rune_"+id).getId()).toList();
        var data=new StaffData(1000000,0,0,0,slots);
        staff.set(ModDataComponents.STAFF_DATA.get(),data);
        p.setItemInHand(InteractionHand.MAIN_HAND,staff);
        return StaffCasting.performCast(p.level(),p,InteractionHand.MAIN_HAND,staff,data,slots,60,1,dir);
    }

    @GameTest(template=ROOM,batch="sun_sky",timeoutTicks=1000)
    public static void survivalLaunchAndCallLightning(GameTestHelper h) {
        var l=h.getLevel();
        var at=h.absoluteVec(new Vec3(5.5,160,5.5));
        var p=player(l,at);
        p.setShiftKeyDown(true);
        p.setXRot(-90);
        var blank=ModItems.BLANK_RUNE.get();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(blank,2));
        blank.use(l,p,InteractionHand.MAIN_HAND);
        var dropped=l.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(2),e->e.getItem().is(blank));
        h.assertTrue(dropped.size()==1 && p.getMainHandItem().getCount()==1,"launch must spend one blank");
        p.setShiftKeyDown(false);
        var target=dropped.getFirst();
        h.runAfterDelay(334,()->{
            h.assertTrue(target.isAlive() && target.getY()>=1000 && target.getItem().is(blank),"launch failed "+target);
            var cd=cast(p,new Vec3(0,1,0),"eternal","lightning_ring","fireball");
            h.assertTrue(cd==60,"lightning cast rejected "+cd);
        });
        h.runAfterDelay(905,()->{
            h.assertTrue(target.isAlive() && target.getItem().is(SunItems.AIR.get()),"spell missed high target "+target);
            h.assertTrue(!target.isNoGravity() && target.getY()<1000,"heart did not fall back "+target);
            h.assertTrue(SunStep.AIR.done(p),"no high-altitude advancement");
            target.discard();
            close(p);
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_sky",timeoutTicks=830)
    public static void continuousNoonAndRealBeacon(GameTestHelper h) {
        var l=h.getLevel();
        var beacon=h.absolutePos(new BlockPos(4,200,4));
        var p=player(l,Vec3.atCenterOf(beacon).add(6,2,0));
        var structure=l.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.DESERT_PYRAMID);
        var chunk=l.getChunkAt(beacon);
        h.assertTrue(!SunAlchemy.pyramid(l,beacon),"ordinary beacon accepted");
        var old=new java.util.HashMap<>(chunk.getAllStarts());
        var pyramid=new DesertPyramidPiece(RandomSource.create(10),beacon.getX()-10,beacon.getZ()-10);
        chunk.setStartForStructure(structure,new StructureStart(structure,chunk.getPos(),0,new PiecesContainer(List.of(pyramid))));
        chunk.addReferenceForStructure(structure,chunk.getPos().toLong());
        h.assertTrue(SunAlchemy.pyramid(l,beacon),"desert pyramid rejected");
        for(int i=1;i<=4;i++)
            for(BlockPos b:BlockPos.betweenClosed(beacon.offset(-i,-i,-i),beacon.offset(i,-i,i)))
                l.setBlock(b,Blocks.IRON_BLOCK.defaultBlockState(),2);
        l.setBlock(beacon,Blocks.BEACON.defaultBlockState(),2);
        var netherStar=drop(l,Vec3.atBottomCenterOf(beacon.above()),Items.NETHER_STAR,1,p);
        var oldTime=l.getDayTime();
        l.setDayTime(5600);
        l.setWeatherParameters(1600,0,false,false);
        h.runAfterDelay(95,()->{
            h.assertTrue(!((BeaconBlockEntity)l.getBlockEntity(beacon)).getBeamSections().isEmpty(),"missing beacon beam");
            h.assertTrue(netherStar.getPersistentData().getInt("programmable_staff_beam_ticks")>0,"beam never started");
            l.setDayTime(18000);
        });
        h.runAfterDelay(100,()->{
            h.assertTrue(!netherStar.isNoGravity() && netherStar.getPersistentData().getInt("programmable_staff_beam_ticks")==0,
                    "night did not interrupt the beam");
            l.setDayTime(5650);
        });
        h.runAfterDelay(697,()->h.assertTrue(netherStar.getItem().is(Items.NETHER_STAR),"charged too soon"));
        h.runAfterDelay(715,()->{
            h.assertTrue(netherStar.isAlive() && netherStar.getItem().is(SunItems.SEED.get()),"no seed after 30s "+netherStar);
            h.assertTrue(SunStep.SEED.done(p),"missing solar seed advancement");
            netherStar.discard();
            l.setDayTime(oldTime);
            chunk.setAllStarts(old);
            chunk.getReferencesForStructure(structure).remove(chunk.getPos().toLong());
            for(var pos:BlockPos.betweenClosed(beacon.offset(-4,-4,-4),beacon.offset(4,0,4))) l.removeBlock(pos,false);
            close(p);
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_orbits")
    public static void orbitNeedsContactAndNineMoreSuns(GameTestHelper h) {
        var l=h.getLevel();
        var data=SunLedger.get(l.getServer());
        var at=h.absoluteVec(new Vec3(3.5,150,4.5));
        var p=player(l,at);
        var old=l.getDayTime();
        l.setDayTime(6000);
        var star=grown(l,at.add(0,25,0),false,p);
        data.stars.add(star);
        try {
            for(int i=0;i<4;i++) {
                Vec3 hit=SunMotion.hit(l,p,at,at.add(0,200,0),8);
                h.assertTrue(hit!=null,"physical shot missed");
            }
            for(int i=0;i<650;i++) SunMotion.advance(l,data,star);
            h.assertTrue(star.center.y==10000 && !star.stable && star.velocity.equals(Vec3.ZERO),"unearned stabilization");
            var dark=grown(l,at,true,p);
            dark.dimension=Level.NETHER;
            dark.stable=true;
            data.stars.add(dark);
            try {
                for(int i=0;i<10;i++) {
                    h.assertTrue(cast(p,new Vec3(0,1,0),"no_blast","solar_descent")==60,"solar cast rejected");
                    SunMotion.advance(l,data,star);
                    h.assertTrue(star.stable && star.absorbed==i+1 && star.radius()==16,
                            "absorption "+i+" suns="+SolarBodies.positions(l)+" body="+star.center);
                    data.deliver(l.getServer());
                    h.assertTrue(SunStep.TEN.done(p)==(i==9),"ten suns threshold");
                }
                h.assertTrue(SunStep.ZENITH.done(p) && SunStep.CROWN.done(p) && data.crowned.contains(p.getUUID()),"no crown");
                var cmd=l.getServer().getCommands();
                cmd.performPrefixedCommand(p.createCommandSourceStack(),"sun_crown");
                h.assertTrue(data.hidden.contains(p.getUUID()),"crown did not hide");
                cmd.performPrefixedCommand(p.createCommandSourceStack(),"sun_crown");
                h.assertTrue(!data.hidden.contains(p.getUUID()),"crown did not return");
            } finally {
                data.stars.remove(dark);
                data.crowned.remove(p.getUUID());
                data.hidden.remove(p.getUUID());
            }
        } finally {
            l.setDayTime(old);
            data.stars.remove(star);
            data.changed();
            close(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="sun_orbits")
    public static void crossingAndContinuousCollision(GameTestHelper h) {
        var l=h.getLevel();
        var n=l.getServer().getLevel(Level.NETHER);
        var p=player(l,h.absoluteVec(new Vec3(5.5,30,5.5)));
        var data=new SunLedger();
        var a=grown(l,new Vec3(-168.0,l.getMinBuildHeight()+.01,96),false,p);
        var b=grown(n,new Vec3(-21,n.getLogicalHeight()-.01,12),true,p);
        h.assertTrue(!SunMotion.transfer(l,data,a)&&!SunMotion.transfer(n,data,b),"the surface must not trip a gate");
        a.velocity=new Vec3(0,-1,0);
        b.velocity=new Vec3(0,1,0);
        SunMotion.advance(l,data,a);
        SunMotion.advance(n,data,b);
        h.assertTrue(a.dimension==Level.NETHER && a.center.x==-21 && a.center.z==12
                && a.center.y<n.getLogicalHeight() && a.velocity.y<-.99 && a.radius()==16,"descending transfer");
        h.assertTrue(b.dimension==Level.OVERWORLD && b.center.x==-168 && b.center.z==96
                && b.center.y>l.getMinBuildHeight() && b.velocity.y>.99 && b.radius()==24,"ascending transfer");
        data.deliver(l.getServer());
        h.assertTrue(SunStep.DESCENT.done(p) && SunStep.ASCENT.done(p),"gate advancements");
        for(int i=0;i<27;i++) {
            SunMotion.advance(n,data,a);
            SunMotion.advance(l,data,b);
        }
        h.assertTrue(!a.crossing && !b.crossing && a.dimension==Level.NETHER && b.dimension==Level.OVERWORLD,"boundary loop");
        a.dimension=b.dimension;
        a.previous=a.center=new Vec3(0,50,0);
        b.previous=b.center=new Vec3(40.0001,50,0);
        h.assertTrue(SunMotion.contactTime(a,b)<0,"corona contact");
        b.previous=b.center=new Vec3(40,50,0);
        h.assertTrue(SunMotion.contactTime(a,b)==0,"exactly 40 m");
        a.previous=new Vec3(-24,50,0);
        b.previous=new Vec3(24,50,0);
        a.center=b.previous;
        b.center=a.previous;
        h.assertTrue(Math.abs(SunMotion.contactTime(a,b)-8.0/96)<.00001,"fast bodies tunneled");
        data.stars.add(a);
        data.stars.add(b);
        data.stars.add(grown(l,new Vec3(39,50,0),false,null));
        SunQuest.collisions(l.getServer(),data);
        h.assertTrue(a.phase==MERGER && a.radius()==32 && data.stars.size()==2 && !data.stars.contains(b),"one pair must merge once");
        close(p);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="sun_orbits")
    public static void saveQueueAndPacketRoundTrip(GameTestHelper h) {
        var l=h.getLevel();
        var at=h.absoluteVec(new Vec3(3.5,35,4.5));
        var p=player(l,at);
        var ledger=new SunLedger();
        var s=grown(l,at,true,p);
        s.lava=87654;
        s.wither=true;
        s.inSea=true;
        s.terrainCursor=25291;
        s.age=953;
        s.velocity=new Vec3(2.5,-1,-3);
        s.chilled=29;
        s.crossing=true;
        ledger.stars.add(s);
        ledger.hidden.add(p.getUUID());
        ledger.crowned.add(p.getUUID());
        for(int i=0;i<36;i++) p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        ledger.award(s,SunStep.NOVA);
        ledger.deliver(l.getServer());
        h.assertTrue(SunStep.NOVA.done(p) && p.getInventory().countItem(ModItems.ref("rune_supernova").get())==0,"full inventory");
        ledger.award(s,SunStep.DARK);
        var provider=l.registryAccess();
        var tag=ledger.save(new CompoundTag(),provider);
        var loaded=SunLedger.load(tag,provider);
        h.assertTrue(loaded.save(new CompoundTag(),provider).equals(tag),"save/load lost state");
        p.getInventory().setItem(17,ItemStack.EMPTY);
        loaded.deliver(l.getServer());
        loaded.award(s,SunStep.NOVA);
        loaded.deliver(l.getServer());
        h.assertTrue(SunStep.DARK.done(p) && p.getInventory().countItem(ModItems.ref("rune_supernova").get())==1,"lost or duplicated rune");
        var packet=new SunQuestPayload(s.dimension.location(),955,List.of(
                new SunQuestPayload.Pose(s.center,s.velocity,24,3,s.age,31,true,false)),List.of(p.getUUID()));
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),provider,ConnectionType.NEOFORGE);
        try {
            SunQuestPayload.CODEC.encode(buffer,packet);
            h.assertTrue(buffer.readableBytes()<160 && packet.equals(SunQuestPayload.CODEC.decode(buffer))
                    && !buffer.isReadable(),"star sync");
        } finally {buffer.release();}
        close(p);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="sun_merger",timeoutTicks=760)
    public static void realCountdownTotemAndReward(GameTestHelper h) {
        var l=h.getLevel();
        var data=SunLedger.get(l.getServer());
        var at=h.absoluteVec(new Vec3(4.5,10100,4.5));
        var p=player(l,at);
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.TOTEM_OF_UNDYING));
        var a=grown(l,at.add(-16,0,0),false,p);
        var b=grown(l,at.add(24,0,0),true,p);
        data.stars.add(a);
        data.stars.add(b);
        data.changed();
        h.runAfterDelay(590,()->{
            h.assertTrue(a.phase==MERGER && a.age>=586 && a.age<600 && a.center.distanceTo(at)<.001
                    && SunStep.COLLISION.done(p) && !SunStep.NOVA.done(p),"countdown skipped or incorrect contact "+a.age);
            p.moveTo(at.x,at.y,at.z,0,0);
        });
        h.runAfterDelay(610,()->{
            h.assertTrue(a.phase==FLASH && p.isAlive() && p.getOffhandItem().isEmpty(),"survival must require protection");
            h.assertTrue(SunStep.NOVA.done(p) && SunStep.SURVIVE.done(p),"missing nova or survival advancement");
            h.assertTrue(p.getInventory().countItem(ModItems.ref("rune_supernova").get())==1,"no supernova rune");
        });
        h.runAfterDelay(711,()->{
            h.assertTrue(!data.stars.contains(a) && !data.stars.contains(b),"lingering spent merger");
            close(p);
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_nether",timeoutTicks=8800)
    public static void realNetherSourcesAndWither(GameTestHelper h) {
        var nether=h.getLevel().getServer().getLevel(Level.NETHER);
        var at=new BlockPos(104,21,104);
        for(int x=3;x<=9;x++) for(int z=3;z<=9;z++) nether.setChunkForced(x,z,true);
        h.runAfterDelay(15,()->prepareSea(h,nether,at));
    }

    private static void prepareSea(GameTestHelper h, ServerLevel n, BlockPos at) {
        if (!n.isPositionEntityTicking(at) || !n.isPositionEntityTicking(at.offset(43,0,43))
                || !n.isPositionEntityTicking(at.offset(-43,0,-43))) {
            h.runAfterDelay(5,()->prepareSea(h,n,at));
            return;
        }
        h.assertTrue(SunTerrain.lavaCeiling(n)==34,"wrong Nether sea level "+SunTerrain.lavaCeiling(n));
        int placed=0;
        var flags=Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for(int x=-44;x<=44;x++) for(int z=-44;z<=44;z++) {
            if(x*x+z*z>44*44) continue;
            for(int y=-10;y<=10;y++) {
                var b=at.offset(x,y,z);
                if(n.getBlockState(b).is(Blocks.BEDROCK)) continue;
                n.setBlock(b,Blocks.LAVA.defaultBlockState(),flags);
                if(n.getFluidState(b).isSource()) placed++;
            }
        }
        h.assertTrue(placed>110000,"insufficient test reservoir");
        var p=player(h.getLevel(),h.absoluteVec(new Vec3(3.5,10,3.5)));
        p.teleportTo(n,104,235,104,0,0);
        p.setNoGravity(true);
        var star=grown(n,Vec3.atCenterOf(at),true,p);
        var ledger=SunLedger.get(n.getServer());
        var wither=EntityType.WITHER.create(n);
        wither.setPos(star.center);
        wither.setNoAi(true);
        wither.setNoGravity(true);
        n.addFreshEntity(wither);
        ledger.stars.add(star);
        ledger.changed();
        System.out.println("SUN_QA Nether reservoir="+placed+" sources. Wither health="+wither.getHealth());
        class Verify {
            int last;
            final long since=n.getGameTime();
            void watch() {
                int age=(int)(n.getGameTime()-since);
                h.assertTrue(star.lava>=last && star.lava-last<=96*10,"drain exceeded tick budget "+(star.lava-last));
                if(age>=100) h.assertTrue(star.wither && !wither.isAlive(),"dark sun did not kill wither, hp="+wither.getHealth());
                last=star.lava;
                if(star.lava<100000) {
                    h.assertTrue(!star.stable && !SunStep.INFERNO.done(p),"premature inferno");
                    if(age%500==0) System.out.println("SUN_QA Nether progress "+age+" ticks "+star.lava);
                    h.assertTrue(age<7500,"failed to consume enough actual sources "+star.lava+" owner="+SunLedger.builder(n,star));
                    h.runAfterDelay(10,this::watch);
                    return;
                }
                ledger.deliver(n.getServer());
                h.assertTrue(star.lava==100000 && star.stable && star.wither && SunStep.INFERNO.done(p),"incomplete stabilization");
                System.out.println("SUN_QA Nether consumed="+star.lava+" after "+age+" ticks, wither="+star.wither);
                ledger.stars.remove(star);
                ledger.changed();
                close(p);
                for(int x=3;x<=9;x++) for(int z=3;z<=9;z++) n.setChunkForced(x,z,false);
                h.succeed();
            }
        }
        h.runAfterDelay(10,new Verify()::watch);
    }

    @GameTest(template=ROOM,batch="sun_warmth")
    public static void warmthAndSurvival(GameTestHelper h) {
        var level=h.getLevel();
        var at=h.absoluteVec(new Vec3(5,160,5));
        var player=player(level,at);
        var ledger=new SunLedger();
        var sun=grown(level,at,false,player);
        sun.stable=true;
        sun.age=20;
        player.addEffect(new MobEffectInstance(ModEffects.SUN_SIGHT,400));
        var wither=EntityType.WITHER.create(level);
        wither.setPos(at);
        wither.setHealth(8);
        level.addFreshEntity(wither);
        SunLife.advance(level,ledger,sun);
        ledger.deliver(level.getServer());
        h.assertTrue(SunStep.WARMTH.done(player) && !wither.isAlive(),"new sun did not kill wither");
        h.assertTrue(player.isAlive() && !SunStep.WALK.done(player) && sun.inside.contains(player.getUUID()),"inside should not complete a walk");
        player.setPos(at.add(0,17,0));
        sun.age++;
        SunLife.advance(level,ledger,sun);
        ledger.deliver(level.getServer());
        h.assertTrue(SunStep.WALK.done(player),"solar sight walk not awarded");
        wither.discard();
        close(player);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="sun_boundaries",timeoutTicks=100)
    public static void unloadedEggPausesWithoutChunkTickets(GameTestHelper h) {
        var l=h.getLevel();
        var data=SunLedger.get(l.getServer());
        var loaded=h.absoluteVec(new Vec3(4.5,112,4.5));
        var far=loaded.add(20000,0,20000);
        var egg=new CultivatedStar(l.dimension(),far);
        h.assertTrue(!l.hasChunkAt(BlockPos.containing(far)),"test requires an unloaded destination");
        egg.age=CultivatedStar.DECAY-3;
        egg.kills=99;
        egg.impulse(new Vec3(24,0,0));
        h.assertTrue(egg.radius()==1 && egg.velocity.equals(Vec3.ZERO),"the 2 m egg must stay anchored");
        data.stars.add(egg);
        h.runAfterDelay(15,()->{
            h.assertTrue(!l.hasChunkAt(BlockPos.containing(far)) && data.stars.contains(egg)
                            && egg.age==CultivatedStar.DECAY-3,"unloaded egg advanced its timer or forced a load");
            egg.center=loaded;
        });
        h.runAfterDelay(22,()->{
            h.assertTrue(!data.stars.contains(egg),"expired egg survived in an active chunk");
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_clock",timeoutTicks=780)
    public static void timeStopHaltsPositionAndAge(GameTestHelper h) {
        var level=h.getLevel();
        var data=SunLedger.get(level.getServer());
        var at=h.absoluteVec(new Vec3(4.5,146,4.5));
        var p=player(level,at);
        var egg=new CultivatedStar(level.dimension(),at.add(0,32,0));
        egg.join(p.getUUID());
        data.stars.add(egg);
        h.assertTrue(cast(p,new Vec3(0,0,1),"time_stop")==60,"time stop cast rejected");
        int[] age={0};
        h.runAfterDelay(76,()->{
            h.assertTrue(SunMotion.frozen(level,egg),"time stop failed to reach sun");
            age[0]=egg.age;
            egg.phase=CHILD;
            egg.velocity=new Vec3(0,.5,0);
            egg.chilled=200;
        });
        h.runAfterDelay(580,()->{
            h.assertTrue(egg.age==age[0] && egg.center.distanceToSqr(at.add(0,32,0))<1e-8 && egg.chilled==200,
                    "frozen star continued to age or move");
        });
        h.runAfterDelay(714,()->{
            h.assertTrue(egg.age>age[0] && egg.center.y>at.y+32 && egg.chilled<200,"star failed to resume");
            data.stars.remove(egg);
            data.changed();
            close(p);
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="sun_hazards")
    public static void boundedCraterAndProtectedTerrain(GameTestHelper h) {
        var l=h.getLevel();
        var at=h.absolutePos(new BlockPos(4,130,4));
        var p=player(l,Vec3.atCenterOf(at.above(18)));
        var crater=grown(l,Vec3.atCenterOf(at),false,p);
        crater.phase=FLASH;
        l.setBlockAndUpdate(at,Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(at.below(),Blocks.OBSIDIAN.defaultBlockState());
        l.setBlockAndUpdate(at.below(2),Blocks.CHEST.defaultBlockState());
        l.setBlockAndUpdate(at.below(3),Blocks.BEDROCK.defaultBlockState());
        var rule=l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        boolean old=rule.get();
        try {
            rule.set(false,l.getServer());
            h.assertTrue(SunTerrain.crater(l,crater,p) && l.getBlockState(at).is(Blocks.STONE),"ignored mobGriefing");
            rule.set(true,l.getServer());
            h.assertTrue(!SunTerrain.crater(l,crater,p) && crater.terrainCursor>0 && crater.terrainCursor<8192,
                    "unbounded crater");
            h.assertTrue(l.isEmptyBlock(at) && l.getBlockState(at.below()).is(Blocks.OBSIDIAN)
                    && l.getBlockState(at.below(2)).is(Blocks.CHEST) && l.getBlockState(at.below(3)).is(Blocks.BEDROCK),
                    "lost protected terrain or missed core");
            var next=CultivatedStar.load(crater.save());
            int cursor=next.terrainCursor;
            SunTerrain.crater(l,next,p);
            h.assertTrue(next.terrainCursor>cursor,"crater cursor did not resume");
            var star=grown(l,Vec3.atCenterOf(at),true,p);
            star.lava=100000;
            star.wither=star.inSea=true;
            star.chilled=100;
            SunLife.advance(l,new SunLedger(),star);
            h.assertTrue(!star.stable,"a fake Overworld lava sea stabilized a dark sun");
        } finally {
            rule.set(old,l.getServer());
            for(int i=0;i<4;i++) l.removeBlock(at.below(i),false);
            close(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_survival_mana")
    public static void survivalMasterStaffCanCastBothRewards(GameTestHelper h) {
        var l = h.getLevel();
        var p = player(l, h.absoluteVec(new Vec3(4.5, 615, 4.5)));
        var registry = l.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var key = ModDataComponents.STAFF_DATA.get();
        var time = l.getDayTime();
        p.setXRot(-90);
        l.setDayTime(6000);
        try {
            for (var id : List.of("rune_solar_descent", "rune_supernova")) {
                var stack = ModItems.ref("master_staff").get().getDefaultInstance();
                var staff = (com.hkin.programmable_staff.item.StaffItem) stack.getItem();
                var runes = List.of(ModItems.ref("rune_no_blast").getId(), ModItems.ref(id).getId());
                stack.set(key, new StaffData(-1, 0, 0, 0, runes));
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                h.assertTrue(staff.maxMana(stack) == 800 && StaffCasting.getManaCost(runes) == 1050, "wrong cost for "+id);
                h.assertTrue(!staff.use(l, p, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                        "unenchanted staff accepted an unaffordable "+id);
                stack.enchant(registry.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), 5);
                h.assertTrue(staff.maxMana(stack) == 1050, "Power V capacity for "+id);
                // Allow the new 250 mana of capacity to refill at the normal rate.
                stack.set(key, new StaffData(800, (int) l.getGameTime() - 250, 0, 0, runes));
                h.assertTrue(staff.use(l, p, InteractionHand.MAIN_HAND).getResult().consumesAction(), "use rejected "+id);
                int before = SolarBodies.positions(l).size();
                int remaining = staff.getUseDuration(stack,p) - staff.chantDurationTicks(stack);
                staff.releaseUsing(stack,l,p,remaining + 1);
                h.assertTrue(stack.get(key).mana() == 1050, "early release spent mana");
                staff.releaseUsing(stack,l,p,remaining);
                p.stopUsingItem();
                var after = stack.get(key);
                h.assertTrue(after.mana() == 0 && after.filledRuneCount()==2 && after.runes().contains(runes.get(1)),
                        "incorrect mana cost or consumed the reward "+id);
                if (id.equals("rune_solar_descent")) {
                    // Other batches may have left temporary suns. The next free slot need not be overhead.
                    var bodies = SolarBodies.positions(l);
                    h.assertTrue(bodies.size() == before+1, "missing spell sun "+bodies);
                    var at = bodies.getLast().center();
                    h.assertTrue(at.y == 10000 && SolarBodies.absorb(l,new SolarSphere(at,16)) == 1,
                            "new sun cannot be absorbed at "+at);
                } else {
                    h.assertTrue(Supernova.active(l,p.getUUID()) && !SunStep.NOVA.done(p), "spurious progress or no supernova");
                }
            }
        } finally {
            l.setDayTime(time);
            close(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM, batch="sun_primed_tnt",timeoutTicks=60)
    public static void synchronizedVanillaTntIgnitesOneStone(GameTestHelper h) {
        var l = h.getLevel();
        var at = h.absoluteVec(new Vec3(5.5, 162, 5.5));
        var p = player(l, at.add(0,22,0));
        var data = SunLedger.get(l.getServer());
        var stone = drop(l, at, SunItems.STONE.get(), 1, p);
        // The shell keeps the later charges from being flung beyond the 8-block ignition range.
        var chamber = BlockPos.containing(at);
        for (var pos : BlockPos.betweenClosed(chamber.offset(-2,-2,-2), chamber.offset(2,2,2))) {
            if (pos.distSqr(chamber) >= 4)
                l.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var charges = new java.util.ArrayList<net.minecraft.world.entity.item.PrimedTnt>();
        for (int i = 0; i < 100; i++) {
            var tnt = new net.minecraft.world.entity.item.PrimedTnt(l, at.x, at.y, at.z, p);
            tnt.setFuse(6);
            tnt.setDeltaMovement(Vec3.ZERO);
            h.assertTrue(l.addFreshEntity(tnt), "failed TNT spawn " + i);
            charges.add(tnt);
        }
        h.runAfterDelay(16, () -> {
            try {
                h.assertTrue(charges.stream().noneMatch(Entity::isAlive), "unexploded TNT");
                var eggs = data.stars.stream().filter(s -> s.members.contains(p.getUUID())).toList();
                h.assertTrue(!stone.isAlive() && eggs.size()==1 && eggs.getFirst().phase==EGG,
                        "real TNT failed to create exactly one egg");
                h.assertTrue(SunStep.IGNITION.done(p), "no credit from real TNT");
            } finally {
                charges.forEach(Entity::discard);
                stone.discard();
                data.stars.removeIf(s -> s.members.contains(p.getUUID()));
                for (var pos : BlockPos.betweenClosed(chamber.offset(-2,-2,-2),chamber.offset(2,2,2)))
                    if (l.getBlockState(pos).is(Blocks.OBSIDIAN)) l.removeBlock(pos,false);
                close(p);
            }
            h.succeed();
        });
    }

    @GameTest(template=ROOM, batch="sun_shared_progress")
    public static void offlineGrowerAndLastContributorReceiveOneRuneEach(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absoluteVec(new Vec3(5.5, 562, 5.5));
        var profile = new GameProfile(UUID.randomUUID(), "sun_grower");
        var original = player(level, at.add(0, 88, 0), profile);
        var second = player(level, at.add(10, 88, 0), new GameProfile(UUID.randomUUID(), "sun_feeder"));
        var spectator = player(level, at.add(20, 88, 0), new GameProfile(UUID.randomUUID(), "sun_nearby"));
        var data = new SunLedger();
        var child = new CultivatedStar(level.dimension(), at);
        child.phase = CHILD;
        child.elements = 14;
        child.join(original.getUUID());
        data.stars.add(child);
        close(original);
        var fire = drop(level, at, SunItems.FIRE.get(), 1, second);
        var reward = ModItems.ref("rune_solar_descent").get();
        ServerPlayer returned = null;
        try {
            SunLife.advance(level, data, child);
            h.assertTrue(child.phase == SUN && !fire.isAlive() && child.members.size() == 2, "final heart participation");
            data.deliver(level.getServer());
            h.assertTrue(SunStep.SUN.done(second) && second.getInventory().countItem(reward)==1,
                    "last contributor missed first reward");
            h.assertTrue(!SunStep.SUN.done(spectator) && spectator.getInventory().countItem(reward)==0, "proximity reward");
            var loaded = SunLedger.load(data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            returned = player(level, at.add(0,88,0), profile);
            loaded.deliver(level.getServer());
            h.assertTrue(SunStep.SUN.done(returned) && returned.getInventory().countItem(reward)==1,
                    "lost offline contributor on save");
            loaded.award(loaded.stars.getFirst(), SunStep.SUN);
            loaded.deliver(level.getServer());
            h.assertTrue(returned.getInventory().countItem(reward)==1 && second.getInventory().countItem(reward)==1,
                    "progress delivered twice");
        } finally {
            fire.discard();
            if (returned != null) close(returned);
            close(second);
            close(spectator);
        }
        h.succeed();
    }

    @GameTest(template=ROOM)
    public static void obliqueNetherImpactHasOrientationButNoVelocity(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var nether = server.getLevel(Level.NETHER);
        var ledger = new SunLedger();
        var point = new Vec3(-65.5, 69.5, -239.5);
        var axis = new Vec3(3, 4, 0).normalize();
        var sun = grown(nether, point.add(axis.scale(14)), false, null);
        sun.previous = point.add(axis.scale(21));
        var dark = grown(nether, point.subtract(axis.scale(24)), true, null);
        ledger.stars.add(dark);
        ledger.stars.add(sun);
        SunQuest.collisions(server, ledger);
        h.assertTrue(ledger.stars.size()==1 && sun.phase==MERGER && sun.center.distanceTo(point)<1.e-6,
                "impact must use first contact, not the end of the tick");
        var tag = sun.save();
        var saved = CultivatedStar.load(tag);
        h.assertTrue(saved.impactAxis.distanceTo(axis)<1.e-6 && saved.velocity.equals(Vec3.ZERO),
                "saving must keep the orientation without setting the merger in motion");
        var pose = new SunQuestPayload.Pose(saved.center, saved.impactAxis, saved.radius(),
                SunQuestPayload.MERGER, 7, 15, false, false);
        var packet = new SunQuestPayload(Level.NETHER.location(), 20, List.of(pose), List.of());
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), nether.registryAccess(), ConnectionType.NEOFORGE);
        try {
            SunQuestPayload.CODEC.encode(buf, packet);
            var back = SunQuestPayload.CODEC.decode(buf).bodies().getFirst();
            h.assertTrue(back.velocity().equals(Vec3.ZERO) && back.impactAxis().distanceTo(axis)<1.e-6
                    && !buf.isReadable(), "clients must not extrapolate a stationary merger");
        } finally {
            buf.release();
        }
        for (var suffix : List.of("X","Y","Z")) tag.remove("ImpactAxis"+suffix);
        var oldPose = new SunQuestPayload.Pose(point, Vec3.ZERO, 32, SunQuestPayload.MERGER, 9, 15, false, false);
        h.assertTrue(CultivatedStar.load(tag).impactAxis.equals(new Vec3(0,1,0))
                && oldPose.impactAxis().equals(new Vec3(0,1,0)), "legacy merger needs a finite fallback");
        h.succeed();
    }
}
