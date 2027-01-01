package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

import static com.hkin.programmable_staff.item.ModItems.*;
import static com.hkin.programmable_staff.spell.ContentFixtures.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class FlightRuneGameTests {
    private static final ResourceLocation BOLT = RUNE_MINI_MAGIC_BOLT.getId();
    private static final Vec3 FORWARD = new Vec3(0,0,1);
    private static Player caster(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(4.5, 17, 3.5)), 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MASTER_STAFF.get()));
        return p;
    }

    private static List<ElementalProjectile> shots(Player p) {
        return p.level().getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(15),
                e -> e.isAlive() && e.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID()));
    }

    private static ElementalProjectile cast(GameTestHelper h, Player p, ResourceLocation... ids) {
        var slots = Arrays.asList(ids);
        var data = new StaffData(400, (int) h.getLevel().getGameTime(), 0, 0, slots);
        var stack = p.getMainHandItem();
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        int cd = StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack,
                data, slots, 60, 1, FORWARD);
        h.assertTrue(cd == 60 && !shots(p).isEmpty(), "cast " + slots);
        return shots(p).getFirst();
    }

    @GameTest(template="survival_qa_room")
    public static void launchAxesScatterAndInertia(GameTestHelper h) {
        var p = caster(h);
        var up = cast(h,p,RUNE_VERTICAL.getId(),BOLT);
        h.assertTrue(up.getDeltaMovement().y > 1.8 && up.getDeltaMovement().horizontalDistance() < .001,"up");
        up.discard();
        p.setDeltaMovement(.45,0,0);
        var back = cast(h,p,RUNE_REVERSE.getId(),RUNE_INERTIA.getId(),BOLT);
        h.assertTrue(back.getDeltaMovement().z < -1.8 && back.getDeltaMovement().x > .4,"moving backwards");
        back.discard();
        var seeded = net.minecraft.util.RandomSource.create(4951);
        h.assertTrue(Math.abs(FlightRune.scatter(seeded,FORWARD).x) > .001, "cone deflection");
        cast(h,p,RUNE_SCATTER.getId(),RUNE_SPLIT_TEN.getId(),BOLT);
        h.assertTrue(shots(p).size()==10 && shots(p).stream().allMatch(e->e.getDeltaMovement().z>0)
                && shots(p).stream().map(Entity::getDeltaMovement).distinct().count()==10,"random cone");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void wallAndAttachment(GameTestHelper h) {
        var p = caster(h);
        var wall = p.blockPosition().offset(0,1,2);
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var bounce = cast(h,p,RUNE_RICOCHET.getId(),BOLT);
        bounce.tick();
        FlightRune.after(bounce);
        h.assertTrue(bounce.isAlive() && bounce.getDeltaMovement().z < 0,"ricochet");
        bounce.discard();
        var climb = cast(h,p,RUNE_WALL_GLIDE.getId(),BOLT);
        climb.tick();
        FlightRune.after(climb);
        h.assertTrue(climb.isAlive() && climb.getDeltaMovement().y > 1,"head-on climb");
        climb.discard();
        var glue = cast(h,p,RUNE_ADHESIVE.getId(),BOLT);
        glue.tick();
        h.assertTrue(glue.isAlive() && FlightRune.attached(glue) && glue.getDeltaMovement().lengthSqr()==0,"adhesion");
        glue.discard();
        h.getLevel().setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void adhesionMovesWithTarget(GameTestHelper h) {
        var p = caster(h);
        var mob = EntityType.COW.create(h.getLevel());
        mob.moveTo(p.position().add(0, .5, 2));
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        var bolt = cast(h,p,RUNE_ADHESIVE.getId(),RUNE_TRUE_STRIKE.getId(),BOLT);
        bolt.tick();
        Vec3 first = bolt.position();
        mob.setPos(mob.position().add(2,0,0));
        FlightRune.before(bolt);
        bolt.tick();
        h.assertTrue(bolt.isAlive() && Math.abs(bolt.getX()-first.x-2)<.001 && mob.getHealth()==8,"attach once and follow");
        bolt.discard();
        mob.discard();
        h.succeed();
    }

    @GameTest(template="survival_qa_room", timeoutTicks=160)
    public static void periodicCarriersRepeatAtEveryDepth(GameTestHelper h) {
        var p = caster(h);
        var per = RUNE_PERIODIC.getId();
        var packed = List.of(RUNE_SPARK_TIMER.getId(),per,BOLT,per,BOLT,RUNE_ICICLE.getId(),BOLT);
        h.assertTrue(RuneProgram.end(packed,0,1)==6,"periodic inside a timer consumes one complete payload");
        var parent = cast(h,p,RUNE_ETERNAL.getId(),RUNE_STATIONARY.getId(),per,BOLT,
                RUNE_STATIONARY.getId(),per,BOLT,RUNE_STATIONARY.getId(),RUNE_ICICLE.getId());
        Vec3 start = parent.position();
        h.runAfterDelay(7, ()->h.assertTrue(shots(p).size()==1,"early periodic"));
        h.runAfterDelay(13, ()->{
            var live = shots(p);
            h.assertTrue(live.size()==2 && live.stream().anyMatch(e->e!=parent &&
                    e.getTags().contains(FlightRune.PERIOD) && !e.getTags().contains(StaffCasting.TAG_ETERNAL)),
                    "first pulse and local lifetime");
        });
        // At age 30 the first child has fired twice and the second once.
        h.runAfterDelay(34, ()->h.assertTrue(shots(p).stream().filter(ElementalProjectile::isIce).count()==3,
                "nested carriers keep firing every ten ticks"));
        h.runAfterDelay(124, ()->{
            var live = shots(p);
            h.assertTrue(parent.position().distanceTo(start)<.001 && parent.isAlive(),"eternal stationary carrier");
            h.assertTrue(live.stream().anyMatch(e->e!=parent && e.getTags().contains(FlightRune.PERIOD) && e.tickCount<10),
                    "fresh child after twelve pulses");
            // 5 finite inner carriers fire per interval, 4 generations of 40-tick ice remain.
            h.assertTrue(live.stream().filter(ElementalProjectile::isIce).count()==20,"steady nested fire");
            live.forEach(Entity::discard);
            h.succeed();
        });
    }

    @GameTest(template="survival_qa_room")
    public static void refundsRespectEnchantedCapacity(GameTestHelper h) {
        var p = caster(h);
        var level = h.getLevel();
        var stack = p.getMainHandItem();
        stack.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 1);
        var key = ModDataComponents.STAFF_DATA.get();
        var slots = List.of(RUNE_MANA_SIPHON.getId(), RUNE_EXTRA_MANA.getId(), BOLT);
        stack.set(key, new StaffData(843, (int) level.getGameTime(), 0, 0, slots));
        FlightRune.refund(p, 6);
        h.assertTrue(stack.get(key).mana() == 848, "siphon above the base cap");
        FlightRune.refund(p, 6);
        h.assertTrue(stack.get(key).mana() == 850, "siphon capped at +50");
        int cd = StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, stack.get(key), slots, 60, 1, FORWARD);
        h.assertTrue(cd == 60 && stack.get(key).mana() == 850, "extra mana capped after payment");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void kineticDecayAndSiphons(GameTestHelper h) {
        var p = caster(h);
        p.setHealth(10);
        var bolt = cast(h,p,RUNE_HEAVY.getId(),RUNE_LIFE_STEAL.getId(),RUNE_MANA_SIPHON.getId(),
                RUNE_KINETIC.getId(),RUNE_DECAY.getId(),BOLT);
        int paid = p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).mana();
        float early = FlightRune.damageScale(bolt);
        bolt.tickCount=50;
        h.assertTrue(early > 2.5 && FlightRune.damageScale(bolt)<.8, "speed and age");
        bolt.tickCount=0;
        var mob = EntityType.COW.create(h.getLevel());
        mob.moveTo(p.position().add(0,.5,2));
        mob.setHealth(3);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        bolt.tick();
        int after = p.getMainHandItem().get(ModDataComponents.STAFF_DATA.get()).mana();
        h.assertTrue(mob.getHealth()==0 && Math.abs(p.getHealth()-10.6)<.001 && after==paid+3,
                "only actual health lost, hp="+p.getHealth()+" mana="+(after-paid)+" victim="+mob.getHealth());
        h.assertTrue(mob.getDeltaMovement().z>.5,"heavy impact");
        mob.discard();
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void forceInvisibilityAndTurnback(GameTestHelper h) {
        var p = caster(h);
        var bolt = cast(h,p,RUNE_INVISIBLE_SHOT.getId(),RUNE_STATIONARY.getId(),RUNE_STORED_FORCE.getId(),RUNE_TURNBACK.getId(),BOLT);
        Vec3 origin=bolt.position();
        h.assertTrue(FlightRune.hidden(bolt),"hidden shot");
        h.runAfterDelay(18,()->h.assertTrue(bolt.position().distanceTo(origin)<.001,"charge in place"));
        h.runAfterDelay(23,()->h.assertTrue(bolt.getDeltaMovement().z>0 && FlightRune.damageScale(bolt)==2,"launch after charge"));
        h.runAfterDelay(28,()->{
            h.assertTrue(bolt.getDeltaMovement().z<0,"turnback");
            bolt.discard();
            h.succeed();
        });
    }

    @GameTest(template="survival_qa_room")
    public static void periodicSaveIgnoresOldQuota(GameTestHelper h) {
        var p = caster(h);
        var carrier = cast(h,p,RUNE_ETERNAL.getId(),RUNE_STATIONARY.getId(),RUNE_PERIODIC.getId(),RUNE_MINI_MAGIC_BOLT_TIMER.getId(),BOLT);
        // The regular timer variant is replaced, never run as a second trigger.
        h.assertTrue(!carrier.getTags().contains(StaffCasting.TAG_TRIGGER_TIMER),"timer overridden");
        for(int i=1;i<=6;i++) {
            carrier.tickCount = 10*i;
            FlightRune.after(carrier);
        }
        // A spent 0.30.0 carrier should start firing again without recasting.
        carrier.addTag("ps_period_child");
        carrier.getPersistentData().getCompound("programmable_staff:flight").putInt("pulses",6);
        var save = carrier.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var copy = carrier.getType().create(h.getLevel());
        copy.load(save);
        copy.setUUID(java.util.UUID.randomUUID());
        ((net.minecraft.world.entity.projectile.Projectile)copy).setOwner(p);
        carrier.discard();
        FlightRune.before(copy);
        h.assertTrue(copy.tickCount>=60,"restored carrier age");
        for(int age=61; age<=1000; age++) {
            copy.tickCount=age;
            FlightRune.after(copy);
            FlightRune.after(copy);
        }
        h.assertTrue(shots(p).size()==100,"one payload per ten ticks across reload, even after the old limit");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void stationaryTimerOverrideAndNoPayload(GameTestHelper h) {
        var p=caster(h);
        var carrier=cast(h,p,RUNE_STATIONARY.getId(),RUNE_PERIODIC.getId(),BOLT);
        carrier.tickCount=10;
        FlightRune.after(carrier);
        h.assertTrue(shots(p).size()==1,"empty period cannot conjure another spell");
        carrier.discard();
        var empty=cast(h,p,RUNE_STATIONARY.getId(),RUNE_PERIODIC.getId(),RUNE_MINI_MAGIC_BOLT_TIMER.getId(),RUNE_CAST_DOUBLE.getId(),BOLT,BOLT);
        empty.tickCount=10;
        FlightRune.after(empty);
        FlightRune.after(empty);
        h.assertTrue(shots(p).size()==3,"one double per pulse");
        shots(p).forEach(Entity::discard);
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void oscillationAndRandomTurns(GameTestHelper h) {
        var p=caster(h);
        var wave=cast(h,p,RUNE_WAVE.getId(),BOLT);
        wave.tickCount=1;
        FlightRune.after(wave);
        double start=wave.getDeltaMovement().x;
        wave.tickCount=8;
        FlightRune.after(wave);
        h.assertTrue(start*wave.getDeltaMovement().x<0 && wave.getDeltaMovement().y==0,"sine motion");
        wave.discard();
        var spiral=cast(h,p,RUNE_SPIRAL.getId(),BOLT);
        spiral.tickCount=1;
        FlightRune.after(spiral);
        var v=spiral.getDeltaMovement();
        spiral.tickCount=4;
        FlightRune.after(spiral);
        var w=spiral.getDeltaMovement();
        h.assertTrue(Math.abs(v.x*w.y-v.y*w.x)>.2 && Math.abs(v.length()-w.length())<.001,"helix");
        spiral.discard();
        var random=cast(h,p,RUNE_ERRATIC.getId(),BOLT);
        random.tickCount=8;
        FlightRune.after(random);
        h.assertTrue(random.getDeltaMovement().normalize().dot(FORWARD)<1,"erratic");
        random.discard();
        h.succeed();
    }

    @GameTest(template="survival_qa_room")
    public static void volleyConvergesAndRepels(GameTestHelper h) {
        var p=caster(h);
        cast(h,p,RUNE_FOCUS.getId(),RUNE_SPLIT_TEN.getId(),BOLT);
        var group=shots(p);
        var q=caster(h);
        q.moveTo(q.position().add(0,7,0));
        cast(h,q,RUNE_DIVERGE.getId(),RUNE_SPLIT_TEN.getId(),BOLT);
        var diverging=shots(q);
        for(var shot:diverging) {shot.setPos(q.getEyePosition());shot.setDeltaMovement(0,0,1);}
        h.runAfterDelay(5,()->{
            var aim=p.getEyePosition().add(FORWARD.scale(20));
            h.assertTrue(group.size()==10 && group.stream().allMatch(e->e.getDeltaMovement().normalize()
                    .dot(aim.subtract(e.position()).normalize())>.999),"converge");
            h.assertTrue(diverging.stream().map(Entity::getDeltaMovement).distinct().count()>1,"diverge");
            group.forEach(Entity::discard);
            diverging.forEach(Entity::discard);
            h.succeed();
        });
    }
}
