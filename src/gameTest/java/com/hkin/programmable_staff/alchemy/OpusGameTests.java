package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.*;
import com.hkin.programmable_staff.entity.*;
import com.hkin.programmable_staff.item.*;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;
import static com.hkin.programmable_staff.alchemy.OpusItems.*;
import static com.hkin.programmable_staff.component.ModDataComponents.STAFF_DATA;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class OpusGameTests {
    private static final String ROOM="survival_qa_room";

    private static boolean action(Player player,StaffEditMenu menu,int slot,String key,int op,int value) {
        player.containerMenu=menu;
        var id=ModItems.getRuneId(menu.getSlot(slot).getItem().getItem());
        return menu.inscribe(player,new com.hkin.programmable_staff.network.Inscription(menu.containerId,slot,id,key,op,value));
    }

    private static void set(Player p,StaffEditMenu m,int slot,String key,int value) {
        if (!action(p,m,slot,key,5,value)) throw new AssertionError(slot+" "+key+" "+value);
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void allPhysicalFieldsRoundTrip(GameTestHelper h) {
        int count=0, available=0, settings=0;
        for (var item:net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(item instanceof RuneItem rune)) continue;
            // RuneBehaviorGameTests adds two fixtures to this registry only.
            if (Set.of("opal","amber").contains(ModItems.getRuneId(item).getPath())) continue;
            count++;
            var stack=rune.getDefaultInstance();
            var rows=TrueNames.fields(stack);
            if (!rows.isEmpty()) available++;
            String id=ModItems.getRuneId(item).getPath();
            Set<String> keys=new HashSet<>();
            var result=new StringBuilder("OPUS_FIELD ").append(id);
            for (int i=0;i<rows.size();i++) {
                var row=rows.get(i);
                String msg=id+" "+row.key();
                h.assertTrue(keys.add(row.key()),"duplicate "+msg);
                h.assertTrue(row.min()<=row.initial() && row.initial()<=row.max(),"initial "+msg+" "+row.initial());
                h.assertTrue(!TrueNames.input(stack,i,row.min()-1) && !TrueNames.input(stack,i,row.max()+1),"bounds "+msg);
                int value=row.min()==row.initial()?row.max():row.min();
                h.assertTrue(TrueNames.input(stack,i,value) && row.value(TrueNames.name(stack))==value,"write "+msg);
                h.assertTrue(TrueNames.edit(stack,i,2) && TrueNames.name(stack).isEmpty(),"reset "+msg);
                result.append(" ").append(row.key()).append("=").append(row.format(row.initial())).append(",")
                        .append(row.format(row.min())).append(",").append(row.format(row.max()));
                settings++;
            }
            System.out.println(result);
        }
        System.out.println("OPUS_SUMMARY total="+count+" editable="+available+" fields="+settings);
        h.assertTrue(count==319 && available==313,"counts "+count+" "+available);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void namedFieldIsolationAndHistory(GameTestHelper h) {
        var p=caster(h,110);
        load(p,"icicle","icicle","speed_boost");
        var menu=embed(p);
        set(p,menu,0,"power",12);
        set(p,menu,0,"shards",7);
        set(p,menu,0,"shardPower",9);
        set(p,menu,0,"shardLife",43);
        h.assertTrue(TrueNames.absolute(0,4,12)<0 && !action(p,menu,0,"shards",5,500)
                && !action(p,menu,2,"shards",5,1) && !action(p,menu,2,"",8,0),"invalid request");
        h.assertTrue(TrueNames.name(menu.getSlot(1).getItem()).isEmpty(),"next slot alias");
        var invalid=new com.hkin.programmable_staff.network.Inscription(menu.containerId,0,ModItems.ref("rune_arrow").getId(),"speed",5,20);
        h.assertTrue(!menu.inscribe(p,invalid),"stale rune accepted");
        h.assertTrue(action(p,menu,1,"",8,0) && action(p,menu,1,"",6,0) && action(p,menu,1,"",7,0),"copy reset undo");
        var stack=p.getMainHandItem();
        var saved=ItemStack.parse(h.getLevel().registryAccess(),stack.save(h.getLevel().registryAccess())).orElseThrow();
        h.assertTrue(TrueNames.slots(saved).getCompound("1").getInt("shards")==7,"persistence");
        set(p,menu,1,"enabled",0);
        cast(p);
        var shots=shots(p);
        h.assertTrue(shots.size()==1 && StaffCasting.intTagValue(shots.getFirst(),StaffCasting.TAG_EXTRA_DAMAGE_PREFIX,0)==12,"power disabled");
        var parent=shots.getFirst();
        action(p,menu,0,"",6,0);
        menu.clickMenuButton(p,0);
        h.assertTrue(!action(p,menu,0,"power",5,55),"no stone");
        var pos=BlockPos.containing(parent.position().add(2,0,0));
        h.getLevel().setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        parent.tick();
        if (parent.isAlive()) parent.tick();
        h.getLevel().setBlockAndUpdate(pos,Blocks.AIR.defaultBlockState());
        var pieces=h.getLevel().getEntitiesOfClass(ElementalProjectile.class,p.getBoundingBox().inflate(8),
                e->e.isShard() && e.getOwner()==p);
        h.assertTrue(pieces.size()==7,"shard count "+pieces.size());
        for (var piece:pieces) {
            h.assertTrue(StaffCasting.intTagValue(piece,StaffCasting.TAG_EXTRA_DAMAGE_PREFIX,0)==9
                && StaffCasting.intTagValue(piece,StaffCasting.TAG_LIFETIME_PREFIX,0)==43,"shard snapshot");
            piece.discard();
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void payloadAndFanRetainNames(GameTestHelper h) {
        var p=caster(h,135);
        load(p,"mini_magic_bolt_timer","split_two","short_homing","mini_magic_bolt");
        var m=embed(p);
        set(p,m,0,"timer",7);
        set(p,m,1,"split",6);
        set(p,m,1,"pattern",1);
        set(p,m,2,"homing",29);
        set(p,m,3,"power",17);
        set(p,m,3,"spread",120);
        cast(p);
        var parent=shots(p).getFirst();
        h.assertTrue(StaffCasting.intTagValue(parent,StaffCasting.TAG_TIMER_PREFIX,0)==7,"timer");
        set(p,m,3,"power",1);
        m.clickMenuButton(p,0);
        StaffCasting.releaseStoredSpell(parent);
        parent.discard();
        var children=shots(p);
        h.assertTrue(children.size()==6,"fan size "+children.size());
        double extent=0;
        for (var child:children) {
            h.assertTrue(StaffCasting.intTagValue(child,StaffCasting.TAG_EXTRA_DAMAGE_PREFIX,0)==17
                    && child.getPersistentData().getInt("programmable_staff:homing_range")==29,"payload snapshot");
            extent=Math.max(extent,Math.abs(child.getDeltaMovement().normalize().z));
            child.discard();
        }
        h.assertTrue(Math.abs(extent-.5)<.001,"fan half angle "+extent);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void toolStatusAndSelection(GameTestHelper h) {
        var p=caster(h,158);
        load(p,"tool_pickaxe_iron","effect_speed","farsight_1","wide_perception_1","mini_magic_bolt");
        var m=embed(p);
        set(p,m,0,"mining",30);
        set(p,m,0,"wear",3);
        set(p,m,1,"statusLevel",4);
        set(p,m,1,"statusTime",88);
        set(p,m,2,"targetRange",42);
        set(p,m,3,"targets",5);
        var stack=p.getMainHandItem();
        var selection=ToolRuneResolver.selectMiningTool(stack,Blocks.STONE.defaultBlockState());
        h.assertTrue(selection.wear()==3 && selection.speed()==18,"tool");
        var aim=StaffTargeting.resolveProfile(stack.get(STAFF_DATA.get()).runes(),stack);
        h.assertTrue(aim.castRange()==42 && aim.maxTargets()==5,"aim");
        cast(p);
        var shot=shots(p).getFirst();
        StaffCasting.applyHitEffectsFromTags(shot,p);
        var effect=p.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
        h.assertTrue(effect!=null && effect.getAmplifier()==3 && effect.getDuration()==88,"status");
        shot.discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void editedSaberReachesAndDamages(GameTestHelper h) {
        var p=caster(h,185);
        load(p,"lightsaber");
        var m=embed(p);
        set(p,m,0,"power",4);
        var cow=net.minecraft.world.entity.EntityType.COW.create(h.getLevel());
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.setPos(p.getEyePosition().add(7,-.5,0));
        h.getLevel().addFreshEntity(cow);
        float hp=cow.getHealth();
        cast(p);
        h.assertTrue(cow.getHealth()==hp,"default reach");
        set(p,m,0,"reach",9);
        cast(p);
        h.assertTrue(cow.getHealth()==hp-4,"saber actual loss "+(hp-cow.getHealth()));
        cow.discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void realTimedSummons(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var level=h.getLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(2.5,75,4.5)),-90,0);
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
        p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE,200));
        load(p,"spawn_pig");
        var m=embed(p);
        set(p,m,0,"summons",3);
        set(p,m,0,"formation",1);
        set(p,m,0,"health",20);
        set(p,m,0,"stay",5);
        cast(p);
        var shot=level.getEntitiesOfClass(MagicBoltProjectile.class,p.getBoundingBox().inflate(6),e->e.getOwner()==p).getFirst();
        var at=p.position().add(3,0,0);
        var block=new BlockHitResult(at,Direction.UP,BlockPos.containing(at),false);
        StaffCasting.summonOnImpact(shot,block);
        StaffCasting.summonOnImpact(shot,block);
        shot.discard();
        var pigs=level.getEntities(net.minecraft.world.entity.EntityType.PIG,new AABB(at,at).inflate(4),e->e.isAlive());
        h.assertTrue(pigs.size()==3 && pigs.stream().allMatch(e->e.getHealth()==20),"summon count or health "+pigs.size());
        h.assertTrue(pigs.stream().filter(e->Math.abs(e.getX()-at.x)==2).count()==2,"formation");
        level.getServer().getPlayerList().remove(p);
        h.runAfterDelay(8,()->{
            h.assertTrue(pigs.stream().allMatch(e->e.isRemoved()),"summon expiry");
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="inscribed_time")
    public static void customTimeStop(GameTestHelper h) {
        var p=caster(h,170);
        load(p,"time_stop");
        var m=embed(p);
        set(p,m,0,"freezeRadius",5);
        set(p,m,0,"freezeTime",2);
        set(p,m,0,"ownerSafe",1);
        cast(p);
        var f=TimeStop.fields(h.getLevel()).stream().filter(e->e.owner().equals(p.getUUID())).findFirst().orElseThrow();
        h.assertTrue(f.hold()==2 && f.radius()==5 && f.exempt(),"field parameters");
        h.runAfterDelay(68,()->{
            h.assertTrue(TimeStop.delay(h.getLevel(),BlockPos.containing(f.center()))==0,"hold did not expire");
            h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="true_names")
    public static void tunedManaAndDelayedMotion(GameTestHelper h) {
        var p=caster(h,207);
        load(p,"extra_mana","mana_restore","stationary","mini_magic_bolt");
        var m=embed(p);
        set(p,m,0,"manaBack",41);
        set(p,m,1,"manaBack",13);
        set(p,m,2,"holdStill",3);
        cast(p);
        var shot=shots(p).getFirst();
        var level=h.getLevel();
        m.clickMenuButton(p,0);
        h.assertTrue(p.getMainHandItem().get(STAFF_DATA.get()).mana()==54,"stored mana");
        for(int i=0;i<2;i++) level.tickNonPassenger(shot);
        h.assertTrue(shot.getDeltaMovement().lengthSqr()==0,"early launch");
        level.tickNonPassenger(shot);
        h.assertTrue(shot.getDeltaMovement().x>1,"never released");
        shot.discard();
        h.succeed();
    }

    private static boolean done(net.minecraft.server.level.ServerPlayer player,String key) {
        var id=ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"opus/"+key);
        var holder=Objects.requireNonNull(player.server.getAdvancements().get(id),key);
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    @GameTest(template=ROOM,batch="opus_awards")
    public static void uniqueCollectionsWithoutSimultaneousPossession(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        try {
            var inv=p.getInventory();
            java.util.function.Consumer<ItemStack> find=stack -> {
                inv.setItem(0,stack);
                net.minecraft.advancements.CriteriaTriggers.INVENTORY_CHANGED.trigger(p,inv,stack);
                inv.setItem(0,ItemStack.EMPTY);
            };
            find.accept(CHAOS.toStack());
            h.assertTrue(done(p,"chaos") && !done(p,"nigredo"),"root");
            find.accept(STONE.toStack());
            h.assertTrue(!done(p,"rubedo"),"gift rewarded as fusion");
            for (int n=1;n<=13;n++) {
                find.accept(tablet(n));
                find.accept(tablet(n));
                h.assertTrue(done(p,"tablets")==(n==13),"tablet "+n);
            }
            h.assertTrue(!done(p,"notes"),"unrelated item counted");
            find.accept(new ItemStack(Items.WRITTEN_BOOK));
            h.assertTrue(!done(p,"notes"),"ordinary book counted");
            for (int n=5;n>0;n--) {
                find.accept(OpusLoot.note(n));
                find.accept(OpusLoot.note(n));
                var notes=p.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID,"opus/notes"));
                var progress=p.getAdvancements().getOrStartProgress(notes);
                h.assertTrue(progress.getCriterion("note_"+n).isDone() && progress.isDone()==(n==1),"note "+n+" "+progress);
            }
        } finally {p.server.getPlayerList().remove(p);}
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus_awards")
    public static void awardsRequireRealSalvageAndChangedInscription(GameTestHelper h) {
        var p=h.makeMockServerPlayerInLevel();
        var l=h.getLevel();
        try {
            p.setGameMode(GameType.SURVIVAL);
            p.moveTo(h.absoluteVec(new Vec3(3,98,3)),0,0);
            var core=drop(l,new Vec3(p.getX(),-73,p.getZ()),CHAOS.get());
            MagnumOpus.retrieve(p,core);
            h.assertTrue(!done(p,"nigredo"),"early core");
            core.getPersistentData().putLong("programmable_staff_abyss",l.getGameTime()-24);
            MagnumOpus.retrieve(p,core);
            h.assertTrue(done(p,"nigredo"),"salvage");
            p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE,200));
            p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
            load(p,"mini_magic_bolt");
            var menu=embed(p);
            h.assertTrue(done(p,"socket") && !done(p,"true_name"),"socket");
            menu.clickMenuButton(p,TrueNames.absolute(0,0,185));
            menu.clickMenuButton(p,TrueNames.absolute(0,0,900));
            h.assertTrue(!done(p,"true_name"),"no-op");
            menu.clickMenuButton(p,TrueNames.absolute(0,0,60));
            h.assertTrue(done(p,"true_name"),"real change");
        } finally {p.server.getPlayerList().remove(p);}
        h.succeed();
    }

    static ItemEntity drop(ServerLevel l,Vec3 pos,Item item) {
        var e=new ItemEntity(l,pos.x,pos.y,pos.z,new ItemStack(item),0,0,0);
        e.setNoGravity(true);
        if (!l.addFreshEntity(e)) throw new AssertionError("No item");
        return e;
    }
    private static Player caster(GameTestHelper h,int height) {
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(2.5,height,4.5)),-90,0);
        p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE,200));
        p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
        return p;
    }
    private static void load(Player p,String... names) {
        var ids=Arrays.stream(names).map(n->ModItems.ref("rune_"+n).getId()).toList();
        p.getMainHandItem().set(STAFF_DATA.get(),new StaffData(0,(int)p.level().getGameTime(),0,0,ids));
    }
    private static void cast(Player p) {
        var stack=p.getMainHandItem();
        var data=stack.get(STAFF_DATA.get());
        StaffCasting.performCast(p.level(),p,InteractionHand.MAIN_HAND,stack,data,data.runes(),0,4,new Vec3(1,0,0));
    }
    private static StaffEditMenu embed(Player p) {
        var menu=new StaffEditMenu(1,p.getInventory(),p.getMainHandItem(),p.getInventory().selected);
        menu.setCarried(STONE.toStack());
        if (!menu.clickMenuButton(p,0) || !menu.embedded() || !menu.getCarried().isEmpty()) throw new AssertionError("socket");
        return menu;
    }
    private static List<ElementalProjectile> shots(Player p) {
        return p.level().getEntitiesOfClass(ElementalProjectile.class,p.getBoundingBox().inflate(12),
                e->e.isAlive() && StaffCasting.casterUuid(e).filter(p.getUUID()::equals).isPresent());
    }

    @GameTest(template=ROOM,batch="opus")
    public static void sparseNamesSaveTwoIdenticalBoltsAndRestoreManaRules(GameTestHelper h) {
        var p=caster(h,85);
        load(p,"mini_magic_bolt","mini_magic_bolt");
        cast(p);
        h.assertTrue(shots(p).isEmpty(),"empty staff should reject");
        var menu=embed(p);
        h.assertTrue(menu.clickMenuButton(p,TrueNames.absolute(1,0,60)),"speed input");
        h.assertTrue(menu.clickMenuButton(p,TrueNames.absolute(1,1,-50)),"gravity input");
        h.assertTrue(menu.clickMenuButton(p,TrueNames.absolute(1,2,100)),"life input");
        h.assertTrue(!menu.clickMenuButton(p,TrueNames.absolute(1,0,900)),"invalid speed accepted");
        var stack=p.getMainHandItem();
        var saved=ItemStack.parse(h.getLevel().registryAccess(),stack.save(h.getLevel().registryAccess())).orElseThrow();
        h.assertTrue(TrueNames.active(saved) && TrueNames.slots(saved).size()==1 && TrueNames.slots(saved).getCompound("1").size()==3,"sparse save");
        p.setItemInHand(InteractionHand.MAIN_HAND,saved);
        cast(p);
        var bolts=shots(p);
        h.assertTrue(bolts.size()==2 && saved.getDamageValue()==1 && p.getHealth()==20,"free cast still pays durability");
        for (var e:bolts) {
            int life=StaffCasting.intTagValue(e,StaffCasting.TAG_LIFETIME_PREFIX,0);
            boolean tuned=life==100;
            h.assertTrue(Math.abs(e.getDeltaMovement().length()-(tuned?.60:1.85))<.001,"speed leak");
            h.getLevel().tickNonPassenger(e);
            h.assertTrue(Math.abs(e.getDeltaMovement().y-(tuned?.05:0))<.001,"gravity leak");
            e.discard();
        }
        h.assertTrue(bolts.stream().filter(e->StaffCasting.intTagValue(e,StaffCasting.TAG_LIFETIME_PREFIX,0)==100).count()==1,"both bolts changed");
        var reopened=new StaffEditMenu(2,p.getInventory(),saved,p.getInventory().selected);
        reopened.clickMenuButton(p,TrueNames.absolute(1,0,185));
        h.assertTrue(!TrueNames.slots(saved).getCompound("1").contains("speed"),"default must disappear");
        reopened.clickMenuButton(p,0);
        h.assertTrue(reopened.getCarried().is(STONE.get()) && !TrueNames.active(saved),"stone return");
        cast(p);
        h.assertTrue(shots(p).isEmpty(),"detached stone still active");
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus")
    public static void payloadKeepsEditedChildAfterStaffChanges(GameTestHelper h) {
        var p=caster(h,115);
        load(p,"mini_magic_bolt_collision","mini_magic_bolt");
        var menu=embed(p);
        menu.clickMenuButton(p,TrueNames.absolute(1,0,75));
        cast(p);
        var parent=shots(p).getFirst();
        menu.clickMenuButton(p,TrueNames.absolute(1,0,25));
        menu.clickMenuButton(p,0);
        StaffCasting.releaseStoredSpell(parent);
        var child=shots(p).stream().filter(e->e!=parent).findFirst().orElseThrow();
        h.assertTrue(Math.abs(child.getDeltaMovement().length()-.75)<.001,"payload changed in flight");
        child.discard(); parent.discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus")
    public static void socketBypassesCapacityNotConsumables(GameTestHelper h) {
        var p=caster(h,144);
        p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("apprentice_staff_v2").toStack());
        load(p,"harmless","speed_boost","tnt");
        var menu=embed(p);
        menu.clickMenuButton(p,TrueNames.absolute(1,0,100));
        menu.clickMenuButton(p,TrueNames.absolute(2,2,120));
        var stack=p.getMainHandItem();
        h.assertTrue(StaffCasting.getManaCost(stack.get(STAFF_DATA.get()))>100,"test must exceed max mana");
        cast(p);
        var all=p.level().getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class,p.getBoundingBox().inflate(3));
        h.assertTrue(all.size()==1 && all.getFirst().getFuse()==120,"tnt override");
        h.assertTrue(StaffData.isEmptySlot(stack.get(STAFF_DATA.get()).runes().get(2)) && TrueNames.slots(stack).size()==1,"consumed edit retained");
        all.getFirst().discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus")
    public static void voidSalvageWindowAndExpiry(GameTestHelper h) {
        var l=h.getLevel();
        var p=caster(h,92);
        for (int age:new int[]{19,20,30,31}) {
            var core=drop(l,new Vec3(p.getX(),-73,p.getZ()),CHAOS.get());
            core.getPersistentData().putLong("programmable_staff_abyss",l.getGameTime()-age);
            MagnumOpus.tick(new EntityTickEvent.Post(core));
            if (age==31) h.assertTrue(!core.isAlive(),"late core survived");
            else if (age==19) {
                h.assertTrue(!MagnumOpus.retrieve(p,core) && core.getItem().is(CHAOS.get()),"early");
                core.discard();
            } else h.assertTrue(MagnumOpus.retrieve(p,core) && !core.isAlive(),"valid salvage");
        }
        p.setPos(p.getX(),-65,p.getZ());
        var lost=drop(l,p.position(),CHAOS.get());
        lost.getPersistentData().putLong("programmable_staff_abyss",l.getGameTime()-24);
        MagnumOpus.retrieve(p,lost);
        h.assertTrue(!lost.isAlive() && p.getInventory().countItem(PRIMA.get())==2,"void player exploit");
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus_moon")
    public static void realMirrorsRejectRepeatAndLight(GameTestHelper h) {
        var l=h.getLevel();
        var p=h.makeMockServerPlayerInLevel();
        p.moveTo(h.absoluteVec(new Vec3(2.5,171,4.5)),-90,0);
        var center=Vec3.atCenterOf(p.blockPosition().above(2));
        var prima=drop(l,center.add(0,-.125,0),PRIMA.get());
        long old=l.getDayTime();
        l.setDayTime(18000);
        try {
            h.assertTrue(MagnumOpus.dark(l,prima),"full moon and darkness");
            record Bounce(Direction direction, net.minecraft.world.level.block.Block block, int expected) {}
            var bounces=List.of(
                    new Bounce(Direction.EAST,Blocks.PACKED_ICE,1),
                    new Bounce(Direction.EAST,Blocks.PACKED_ICE,1),
                    new Bounce(Direction.WEST,Blocks.PACKED_ICE,2),
                    new Bounce(Direction.SOUTH,Blocks.PACKED_ICE,0), // illuminated projectile
                    new Bounce(Direction.EAST,Blocks.ICE,1),
                    new Bounce(Direction.WEST,Blocks.AMETHYST_BLOCK,0),
                    new Bounce(Direction.EAST,Blocks.BLUE_ICE,1),
                    new Bounce(Direction.WEST,Blocks.AMETHYST_CLUSTER,0),
                    new Bounce(Direction.EAST,Blocks.ICE,1),
                    new Bounce(Direction.WEST,Blocks.PACKED_ICE,2),
                    new Bounce(Direction.SOUTH,Blocks.BLUE_ICE,3));
            for (int step=0;step<bounces.size();step++) {
                var bounce=bounces.get(step);
                var dir=bounce.direction();
                // Keep the cluster's own light out of the target cell.
                var outside=BlockPos.containing(center).relative(dir,6);
                var surface=bounce.block().defaultBlockState();
                if (bounce.block()==Blocks.AMETHYST_CLUSTER) {
                    l.setBlock(outside.relative(dir),Blocks.STONE.defaultBlockState(),2);
                    surface=surface.setValue(net.minecraft.world.level.block.AmethystClusterBlock.FACING,dir.getOpposite());
                }
                l.setBlock(outside,surface,2);
                h.assertTrue(MagnumOpus.dark(l,prima),"light changed at "+bounce);
                var axis=Vec3.atLowerCornerOf(dir.getNormal());
                var shot=new ElementalProjectile(ModEntities.MINI_MAGIC_BOLT.get(),l);
                shot.setPos(center.add(axis.scale(2)));
                shot.setNoGravity(true);
                shot.setDeltaMovement(axis.scale(1.85));
                shot.addTag("ps_flight"); shot.addTag("ps_ricochet");
                shot.getPersistentData().put("programmable_staff:flight",new net.minecraft.nbt.CompoundTag());
                shot.addTag(StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID());
                if(step==3)shot.addTag(StaffCasting.TAG_ILLUMINATE);
                l.addFreshEntity(shot);
                for (int t=0;t<10 && shot.isAlive();t++) l.tickNonPassenger(shot);
                h.assertTrue(!shot.isAlive(),"missed swept hit "+step);
                boolean complete=bounce.expected()==3;
                h.assertTrue(prima.getItem().is(complete?MOON.get():PRIMA.get()),"charge result "+bounce);
                if (!complete) h.assertTrue(prima.getPersistentData().getCompound("programmable_staff_wash")
                        .getInt("hits")==bounce.expected(),"wrong direction count "+bounce);
                h.assertTrue(done(p,"albedo") == complete,"albedo at "+bounce);
                l.setBlock(outside,Blocks.AIR.defaultBlockState(),2);
                if (bounce.block()==Blocks.AMETHYST_CLUSTER) l.setBlock(outside.relative(dir),Blocks.AIR.defaultBlockState(),2);
            }
        } finally { l.setDayTime(old); prima.discard(); l.getServer().getPlayerList().remove(p); }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus")
    public static void crossDimensionNegativeMappingAndSingleUse(GameTestHelper h) {
        var l=h.getLevel();
        var nether=l.getServer().getLevel(Level.NETHER);
        var center=h.absoluteVec(new Vec3(4,145,4));
        var mapped=new Vec3(center.x/8,center.y,center.z/8);
        var first=drop(l,center,MOON.get());
        var second=drop(l,center.add(.1,0,0),MOON.get());
        var cold=h.makeMockServerPlayerInLevel();
        var hot=h.makeMockServerPlayerInLevel();
        Conjunction.hot(nether,mapped.add(0,2,0),hot.getUUID());
        Conjunction.cold(l,first,cold.getUUID());
        h.assertTrue(first.getItem().is(MOON.get()),"Y must not be divided");
        h.assertTrue(!done(cold,"citrinitas") && !done(hot,"citrinitas"),"unmatched pulses rewarded");
        Conjunction.hot(nether,mapped,hot.getUUID());
        h.assertTrue(done(cold,"citrinitas") && done(hot,"citrinitas"),"missing partner");
        Conjunction.cold(l,second,cold.getUUID());
        h.assertTrue(first.getItem().is(SUN.get()) && second.getItem().is(MOON.get()),"heat double spend");
        Conjunction.hot(nether,mapped,hot.getUUID());
        l.getServer().getPlayerList().remove(hot);
        l.getServer().getPlayerList().remove(cold);
        h.assertTrue(second.getItem().is(SUN.get()),"cold first");
        first.discard(); second.discard();
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus_beam",timeoutTicks=180)
    public static void sweptContactAtRealEndBeacon(GameTestHelper h) {
        var l=h.getLevel().getServer().getLevel(Level.END);
        var base=new BlockPos(1,186,0);
        var mid=Vec3.atCenterOf(base.above(5));
        l.getChunkAt(base);
        for (var b:BlockPos.betweenClosed(base.offset(-1,-1,-1),base.offset(1,-1,1)))
            l.setBlock(b,Blocks.IRON_BLOCK.defaultBlockState(),2);
        l.setBlock(base,Blocks.BEACON.defaultBlockState(),2);
        var beacon=(BeaconBlockEntity)l.getBlockEntity(base);
        {
            var maker=h.makeMockServerPlayerInLevel();
            var star=drop(l,mid.add(-3.75,0,0),SUN.get());
            star.setThrower(maker);
            var moon=drop(l,mid.add(3.75,0,0),MOON.get());
            h.onEachTick(()->{
                BeaconBlockEntity.tick(l,base,l.getBlockState(base),beacon);
                if (!Conjunction.beam(l,mid))return;
                h.assertTrue(!Conjunction.beam(l,mid.add(3,0,0)),"outside radius");
                for(double speed:new double[]{.5,1.6,1.5}) {
                    var a=new Conjunction.Motion(star,mid.add(-.75,0,0),new Vec3(speed,0,0));
                    var b=new Conjunction.Motion(moon,mid.add(.75,0,0),new Vec3(speed==1.6?-1.2:-speed,0,0));
                    boolean contact=Conjunction.collide(l,a,b);
                    h.assertTrue(done(maker,"rubedo")== (speed==1.5),"premature or missing rubedo");
                    if(speed==.5) h.assertTrue(!contact,"slow");
                    else if(speed==1.6) h.assertTrue(contact && star.getDeltaMovement().x<0 && moon.isAlive(),"bad momentum");
                    else h.assertTrue(contact && star.getItem().is(STONE.get()) && !moon.isAlive(),"crossing not fused");
                }
                star.discard();
                l.getServer().getPlayerList().remove(maker);
                for(var pos:BlockPos.betweenClosed(base.offset(-1,-1,-1),base.offset(1,0,1)))
                    l.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
                h.succeed();
            });
        }
    }

    @GameTest(template=ROOM,batch="opus")
    public static void survivalRecipeAndFiveTranslatedBooks(GameTestHelper h) {
        var l=h.getLevel();
        var grid=CraftingInput.of(3,3,List.of(ItemStack.EMPTY,new ItemStack(Items.AMETHYST_SHARD),ItemStack.EMPTY,
                new ItemStack(Items.ENDER_PEARL),ModItems.BLANK_RUNE.toStack(),new ItemStack(Items.ENDER_PEARL),
                ItemStack.EMPTY,new ItemStack(Items.AMETHYST_SHARD),ItemStack.EMPTY));
        var recipes=l.getRecipeManager().getRecipesFor(RecipeType.CRAFTING,grid,l);
        h.assertTrue(recipes.size()==1 && recipes.getFirst().value().assemble(grid,l.registryAccess()).is(CHAOS.get()),"core recipe");
        var ctx=new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN,h.absoluteVec(new Vec3(0,1,0))).create(LootContextParamSets.CHEST);
        int n=0;
        for (String path:List.of("abandoned_mineshaft","stronghold_library","nether_bridge","end_city_treasure","woodland_mansion")) {
            n++;
            var table=l.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,ResourceLocation.withDefaultNamespace("chests/"+path)));
            boolean found=false;
            for(int seed=1;seed<=100 && !found;seed++)for(var it:table.getRandomItems(ctx,(long)seed)) {
                var book=it.get(DataComponents.WRITTEN_BOOK_CONTENT);
                if (book!=null && book.pages().size()==1 && book.pages().getFirst().raw().toString().contains("alchemist_note."+n+".page.1"))found=true;
            }
            h.assertTrue(found,"missing volume "+n);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus")
    public static void archaeologyBrushKeepsVanillaLoot(GameTestHelper h) {
        var l=h.getLevel();
        var player=caster(h,95);
        var pos=player.blockPosition().east(2);
        boolean[] found=new boolean[14];
        for(String key:List.of("trail_ruins_common","trail_ruins_rare","desert_pyramid","desert_well","ocean_ruin_cold","ocean_ruin_warm")) {
            var id=ResourceLocation.withDefaultNamespace("archaeology/"+key);
            var random=net.minecraft.util.RandomSource.create(445);
            for(int i=0;i<500;i++) found[OpusLoot.fragment(id,random)]=true;
            boolean extra=false;
            for(int attempt=1;attempt<=150 && !extra;attempt++) {
                l.setBlock(pos,Blocks.SUSPICIOUS_SAND.defaultBlockState(),2);
                var brush=(BrushableBlockEntity)l.getBlockEntity(pos);
                brush.setLootTable(ResourceKey.create(Registries.LOOT_TABLE,id),attempt);
                for(int t=0;t<10;t++) brush.brush(l.getGameTime()+t*11,player,Direction.UP);
                var items=l.getEntitiesOfClass(ItemEntity.class,new AABB(pos.above()).inflate(.6),ItemEntity::isAlive);
                extra=items.stream().anyMatch(i->i.getItem().is(TABLET.get()));
                h.assertTrue(items.size()==(extra?2:1),"missing or duplicate loot "+key);
                items.forEach(ItemEntity::discard);
            }
            h.assertTrue(extra,"no fragment "+key);
        }
        for(int i=1;i<=13;i++)h.assertTrue(found[i],"missing tablet "+i);
        h.succeed();
    }

    @GameTest(template=ROOM,batch="opus_timing")
    public static void pairedWorldHitsAndWindowBoundary(GameTestHelper h) {
        var l=h.getLevel();
        var nether=l.getServer().getLevel(Level.NETHER);
        var center=h.absoluteVec(new Vec3(4,150,4));
        var moon=drop(l,center,MOON.get());
        var p=caster(h,151);
        var hot=new LargeFireball(nether,p,new Vec3(1,0,0),0);
        hot.addTag(StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID());
        Runnable hit=()->{
            var spot=new Vec3(center.x/8,center.y,center.z/8);
            MagnumOpus.heat(hot,new BlockHitResult(spot,Direction.WEST,BlockPos.containing(spot),false));
        };
        Runnable ice=()->{
            var shot=new ElementalProjectile(ModEntities.ICICLE.get(),l);
            shot.setOwner(p); shot.setNoGravity(true);
            shot.setPos(center.add(-1,0,0)); shot.setDeltaMovement(2.1,0,0);
            shot.addTag(StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID());
            l.addFreshEntity(shot);
            l.tickNonPassenger(shot);
            h.assertTrue(shot.isRemoved(),"ice did not meet moon");
        };
        h.runAtTickTime(1,hit);
        h.runAtTickTime(12,()->{
            ice.run();
            h.assertTrue(moon.getItem().is(MOON.get()),"11 tick hit accepted");
        });
        h.runAtTickTime(22,()->{
            hit.run();
            h.assertTrue(moon.getItem().is(SUN.get()),"10 tick hit lost");
            moon.discard(); h.succeed();
        });
    }

    @GameTest(template=ROOM,batch="opus_timing")
    public static void fallingCoreAndDelegateTransfer(GameTestHelper h) {
        var l=h.getLevel();
        var p=caster(h,71);
        var drop=drop(l,new Vec3(p.getX(),-65,p.getZ()),CHAOS.get());
        drop.setNoGravity(false);
        h.runAtTickTime(23,()->{
            h.assertTrue(drop.isAlive() && drop.getY() < -70,"void timer");
            var bolt=new ElementalProjectile(ModEntities.MINI_MAGIC_BOLT.get(),l);
            bolt.setOwner(p);
            bolt.addTag(StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID());
            bolt.addTag(StaffCasting.TAG_DELEGATE);
            bolt.addTag(StaffCasting.TAG_DELEGATE_RANGE_PREFIX+"5");
            bolt.setPos(drop.position().add(0,2,0));
            bolt.setDeltaMovement(0,-1.85,0);
            bolt.setNoGravity(true);
            l.addFreshEntity(bolt);
            l.tickNonPassenger(bolt);
            l.tickNonPassenger(bolt);
            h.assertTrue(!drop.isAlive() && p.getInventory().countItem(PRIMA.get())==1,"delegate must transmute before pickup");
            bolt.discard();
            h.succeed();
        });
    }
}
