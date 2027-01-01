package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.*;
import com.hkin.programmable_staff.content.ExplorationLoot;
import com.hkin.programmable_staff.item.*;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

import java.util.*;
import static com.hkin.programmable_staff.component.ModDataComponents.STAFF_DATA;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class StaffProgressGameTests {
    private static final String ROOM = "survival_qa_room";

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, name);
    }

    private static ServerPlayer player(GameTestHelper h) {
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(3, 85, 4)), -90, 0);
        return p;
    }

    private static boolean done(ServerPlayer p, String step) {
        var entry = Objects.requireNonNull(p.server.getAdvancements().get(id("staff/" + step)), step);
        return p.getAdvancements().getOrStartProgress(entry).isDone();
    }

    @GameTest(template = ROOM, batch = "staff_progress")
    public static void oneRootPreservesHiddenIds(GameTestHelper h) {
        var manager = h.getLevel().getServer().getAdvancements();
        com.hkin.programmable_staff.event.StaffPage.layout(manager);
        var tree = manager.tree();
        var positions = new HashSet<String>();
        var root = Objects.requireNonNull(tree.get(id("staff/root")));
        int normal = 0, hidden = 0;
        for (var node : tree.nodes()) {
            if (!node.holder().id().getNamespace().equals(ProgrammableStaff.MODID)
                    || node.advancement().display().isEmpty()) continue;
            h.assertTrue(node.root() == root, "extra tab " + node.holder().id());
            String path=node.holder().id().getPath();
            boolean secret = !path.startsWith("staff/") || Set.of("self_kill","overspend","last_heart","bound","lucky","summon").contains(path.substring(6));
            h.assertTrue(node.advancement().display().get().isHidden() == secret, "visibility");
            var display = node.advancement().display().get();
            h.assertTrue(positions.add(display.getX() + "," + display.getY()), "overlap " + node.holder().id());
            h.assertTrue(display.getX() >= 0 && display.getY() >= 0, "unreachable " + path);
            if (node != root) {
                var from = node.parent().advancement().display().orElseThrow();
                float step = display.getX() - from.getX();
                h.assertTrue(Math.abs(step - (path.startsWith("staff/") ? 1.18f : -1.18f)) < .001f, "wrong side " + path);
                if (path.startsWith("opus/")) h.assertTrue(display.getY() <= 2, "alchemy " + path);
                if (path.startsWith("sun/")) h.assertTrue(display.getY() >= 3 && display.getY() <= 9, "sun " + path);
            }
            if (secret) hidden++; else normal++;
        }
        h.assertTrue(normal == 63 && hidden == 38, "incomplete tree " + normal + "/" + hidden);
        h.assertTrue(tree.get(id("sun/seed")).parent() == root && tree.get(id("opus/chaos")).parent() == root, "branches");
        h.succeed();
    }

    @GameTest(template = ROOM, batch = "staff_progress")
    public static void craftingAndSmithingRequireTakingOutput(GameTestHelper h) {
        var p = player(h);
        try {
            var recipes = p.server.getRecipeManager();
            p.triggerRecipeCrafted(recipes.byKey(id("blank_rune")).orElseThrow(), List.of());
            h.assertTrue(done(p,"blank") && !done(p,"root"), "blank");
            var craft = new CraftingMenu(1,p.getInventory(),ContainerLevelAccess.create(h.getLevel(),p.blockPosition()));
            craft.getSlot(2).set(new ItemStack(Items.COPPER_INGOT));
            craft.getSlot(3).set(new ItemStack(Items.IRON_INGOT));
            craft.getSlot(5).set(new ItemStack(Items.STICK));
            craft.getSlot(7).set(new ItemStack(Items.STICK));
            h.assertTrue(!done(p,"apprentice"), "preview");
            var staff = craft.getSlot(0).remove(1);
            craft.getSlot(0).onTake(p,staff);
            h.assertTrue(staff.is(ModItems.ref("apprentice_staff_v2").get()),"craft");
            p.getInventory().setItem(0,staff);
            p.inventoryMenu.broadcastChanges();
            h.assertTrue(done(p,"root") && done(p,"apprentice"), "staff inventory");
            for (int i : List.of(1, 3, 7, 9)) craft.getSlot(i).set(new ItemStack(Items.COPPER_INGOT));
            for (int i : List.of(2, 4, 6, 8)) craft.getSlot(i).set(new ItemStack(Items.AMETHYST_SHARD));
            craft.getSlot(5).set(new ItemStack(Items.LAPIS_LAZULI));
            h.assertTrue(!craft.getSlot(0).hasItem(), "Template must not be craftable from scratch");
            craft.getSlot(5).set(ModItems.SLOT_UPGRADE.toStack());
            var copies = craft.getSlot(0).remove(2);
            craft.getSlot(0).onTake(p,copies);
            h.assertTrue(copies.is(ModItems.SLOT_UPGRADE.get()) && copies.getCount() == 2, "Copy template");
            for (int i=1; i<=9; i++) h.assertTrue(!craft.getSlot(i).hasItem(), "Unconsumed material " + i);
            var smith = new SmithingMenu(2,p.getInventory());
            smith.getSlot(0).set(copies);
            smith.getSlot(1).set(staff);
            smith.getSlot(2).set(new ItemStack(Items.DIAMOND));
            h.assertTrue(!done(p,"expand") && smith.getSlot(3).hasItem(), "expansion preview");
            var expanded = smith.getSlot(3).remove(1);
            smith.getSlot(3).onTake(p,expanded);
            h.assertTrue(done(p,"expand") && smith.getSlot(0).getItem().getCount() == 1, "expansion costs one copy");
            var steps = List.of("master","expert","sorcerer");
            var materials = List.of(Items.NETHER_STAR,Items.NETHERITE_INGOT,Items.GOLD_INGOT);
            for (int i=0; i<steps.size(); i++) {
                var step = steps.get(i);
                craft.getSlot(2).set(new ItemStack(Items.COPPER_INGOT));
                craft.getSlot(3).set(new ItemStack(materials.get(i)));
                craft.getSlot(5).set(new ItemStack(Items.STICK));
                craft.getSlot(7).set(new ItemStack(Items.STICK));
                h.assertTrue(!done(p,step) && craft.getSlot(0).hasItem(), "preview " + step);
                var result = craft.getSlot(0).remove(1);
                craft.getSlot(0).onTake(p,result);
                h.assertTrue(result.is(ModItems.ref(step+"_staff").get()) && done(p,step), "craft " + step);
            }
        } finally { p.server.getPlayerList().remove(p); }
        h.succeed();
    }

    @GameTest(template = ROOM, batch = "staff_progress")
    public static void editorRequiresManaTideAndAnvilRepairNeedsWear(GameTestHelper h) {
        var p = player(h);
        try {
            var staff = ModItems.ref("apprentice_staff_v2").toStack();
            p.setItemInHand(InteractionHand.MAIN_HAND,staff);
            p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE,200));
            h.assertTrue(done(p,"tide"), "tide");
            var menu = new StaffEditMenu(1,p.getInventory(),staff,p.getInventory().selected);
            h.assertTrue(!done(p,"install"), "opened editor");
            menu.getSlot(0).set(ModItems.ref("rune_mini_magic_bolt").toStack());
            h.assertTrue(done(p,"install"), "install");
            p.getAdvancements().revoke(p.server.getAdvancements().get(id("staff/install")), "found");
            menu.getSlot(0).set(ItemStack.EMPTY);
            h.assertTrue(!done(p,"install"), "removal");
            var anvil = new AnvilMenu(2,p.getInventory());
            anvil.getSlot(0).set(staff);
            anvil.getSlot(1).set(ModItems.ref("rune_mini_magic_bolt").toStack());
            h.assertTrue(anvil.getSlot(2).hasItem() && !done(p,"install"), "anvil preview");
            anvil.getSlot(2).onTake(p,anvil.getSlot(2).remove(1));
            h.assertTrue(!done(p,"install") && !done(p,"repair"), "anvil install is not editing or repair");
            var damaged=ModItems.ref("apprentice_staff_v2").toStack();
            damaged.setDamageValue(80);
            anvil.getSlot(0).set(damaged);
            anvil.getSlot(1).set(new ItemStack(Items.COPPER_INGOT));
            h.assertTrue(anvil.getSlot(2).hasItem() && !done(p,"repair"), "repair preview");
            anvil.getSlot(2).onTake(p,anvil.getSlot(2).remove(1));
            h.assertTrue(done(p,"repair"), "actual repair");
        } finally { p.server.getPlayerList().remove(p); }
        h.succeed();
    }

    private static void cast(ServerPlayer p, int mana, String... spells) {
        var ids = Arrays.stream(spells).map(n -> ModItems.ref("rune_" + n).getId()).toList();
        var data = new StaffData(mana,0,0,0,ids);
        var staff = p.getMainHandItem();
        staff.set(STAFF_DATA.get(),data);
        StaffCasting.performCast(p.level(),p,InteractionHand.MAIN_HAND,staff,data,ids,0,4,new Vec3(1,0,0));
    }

    private static List<Projectile> shots(ServerPlayer p) {
        return p.level().getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(10),
                e -> e.isAlive() && StaffCasting.casterUuid(e).filter(p.getUUID()::equals).isPresent());
    }

    @GameTest(template = ROOM, batch = "staff_progress")
    public static void realCastSplitTriggerBloodAndExploration(GameTestHelper h) {
        var p = player(h);
        try {
            var staff = ModItems.ref("master_staff").toStack();
            p.setItemInHand(InteractionHand.MAIN_HAND,staff);
            cast(p,0,"mini_magic_bolt");
            h.assertTrue(!done(p,"cast"), "failure");
            cast(p,500,"split_two","mini_magic_bolt");
            h.assertTrue(done(p,"cast") && shots(p).size()==2 && !done(p,"dual"), "split");
            shots(p).forEach(Projectile::discard);
            cast(p,500,"mini_magic_bolt_collision","mini_magic_bolt");
            h.assertTrue(!done(p,"collision"), "carrier");
            StaffCasting.releaseStoredSpell(shots(p).getFirst());
            h.assertTrue(done(p,"collision") && !done(p,"dual"), "payload");
            cast(p,500,"cast_double","mini_magic_bolt","mini_magic_bolt");
            h.assertTrue(!done(p,"dual"), "two identical spells");
            cast(p,500,"cast_double","mini_magic_bolt","magic_bolt");
            h.assertTrue(done(p,"dual") && !done(p,"return_blood"), "two different spells");
            staff.enchant(p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(StaffArcana.BLOOD_PACT),1);
            cast(p,0,"mini_magic_bolt");
            h.assertTrue(p.getHealth()<20 && !done(p,"return_blood"), "return_blood");
            var found = ExplorationLoot.pools().values().iterator().next().getFirst().roll(p.getRandom());
            p.setItemInHand(InteractionHand.MAIN_HAND,found);
            p.inventoryMenu.broadcastChanges();
            h.assertTrue(!done(p,"master"), "loot is not crafting");
            cast(p,500,"mini_magic_bolt");
            h.assertTrue(!done(p,"master") && done(p,"cast"), "exploration");
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="progress_jump",timeoutTicks=3600)
    public static void realWarpAwardsAllThreeDistances(GameTestHelper h) {
        var p=player(h);
        Vec3 origin=h.absoluteVec(new Vec3(4.5,150,4.5));
        p.moveTo(origin,-90,0);
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
        cast(p,800,"world_heart","phasing","speed_boost","charge_reduce","teleport","fireball");
        h.assertFalse(done(p,"warp"),"no credit at launch");
        h.succeedWhen(()->{
            double distance=p.position().distanceTo(origin);
            h.assertTrue(distance>=10000,"waiting for warp "+distance);
            h.assertTrue(done(p,"blink") && done(p,"jump") && done(p,"warp"),"missing tier");
            System.out.println("Staff progress: single warp "+distance+" m; all three verified");
            p.server.getPlayerList().remove(p);
        });
    }

    @GameTest(template=ROOM,batch="progress_missile",timeoutTicks=3600)
    public static void realTimerKillCountsFromOriginalCast(GameTestHelper h) {
        var l=h.getLevel();
        var p=player(h);
        var start=h.absoluteVec(new Vec3(3.5, 141, 3.5));
        int x = ((net.minecraft.core.BlockPos.containing(start).getX()+24200)&~15)+4;
        var origin = new Vec3(x-24200+.5,start.y,(((int)Math.floor(start.z))&~15)+5.5);
        p.moveTo(origin,-90,0);
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
        var end=net.minecraft.core.BlockPos.containing(origin.add(24205,0,4));
        cast(p,800,"world_heart","phasing","magic_arrow_timer","homing_5","damage_boost","magic_bolt");
        h.succeedWhen(new Runnable(){
            net.minecraft.world.entity.monster.Husk target;
            public void run(){
                if (target==null && l.isPositionEntityTicking(end)) {
                    target=net.minecraft.world.entity.EntityType.HUSK.create(l);
                    target.setNoAi(true);
                    target.setNoGravity(true);
                    target.setPersistenceRequired();
                    target.moveTo(Vec3.atBottomCenterOf(end));
                    target.setHealth(1);
                    h.assertTrue(l.addFreshEntity(target),"husk");
                }
                h.assertTrue(target!=null && target.isDeadOrDying(),"waiting for hit");
                h.assertTrue(done(p,"combat") && done(p,"timer") && done(p,"sniper") && done(p,"missile")
                        && !done(p,"wither"),"wrong attribution");
                System.out.println("Staff progress: local payload kill "+target.position().distanceTo(origin)+" m; missile verified");
                target.discard();
                p.server.getPlayerList().remove(p);
            }
        });
    }

    @GameTest(template=ROOM,batch="staff_progress")
    public static void onlyActualEmissionsAndRepeatedSlots(GameTestHelper h) {
        var p=player(h);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
            cast(p,800,"mini_magic_bolt","speed_boost");
            h.assertFalse(done(p,"modify"),"trailing modifier");
            shots(p).forEach(Projectile::discard);
            cast(p,800,"speed_boost","split_ten","mini_magic_bolt");
            h.assertTrue(shots(p).size()==10 && done(p,"modify") && done(p,"tenfold"),"ten-way split");
            shots(p).forEach(Projectile::discard);
            for(int i=0;i<9;i++) {
                cast(p,800,"split_ten","mini_magic_bolt");
                shots(p).forEach(Projectile::discard);
            }
            h.assertTrue(done(p,"firepower_1") && !done(p,"firepower_2"),"actual count");
            cast(p,800,"mini_magic_bolt","magic_bolt","spell_copy");
            h.assertTrue(done(p,"replay") && !done(p,"digit"),"replay");
            cast(p,800,"mini_magic_bolt","digit_1");
            h.assertTrue(done(p,"digit"),"digit");
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="staff_progress")
    public static void distinctTargetsAndOverkill(GameTestHelper h) {
        var p=player(h);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
            cast(p,800,"split_two","mini_magic_bolt");
            var bolts=shots(p);
            for(int i=0;i<5;i++) {
                var mob=net.minecraft.world.entity.EntityType.HUSK.create(h.getLevel());
                mob.setPos(p.position().add(3,0,0));
                mob.setNoAi(true);
                h.getLevel().addFreshEntity(mob);
                var shot=bolts.get(i<3?0:1);
                mob.hurt(h.getLevel().damageSources().indirectMagic(shot,p),i==4?1200000f:3f);
                h.assertTrue(done(p,"pierce")==(i>=2) && done(p,"crowd")==(i==4),"counts at "+i);
                mob.discard();
            }
            for(int i=1;i<=5;i++) h.assertTrue(done(p,"strike_"+i),"damage "+i);
            h.assertTrue(!done(p,"sniper") && done(p,"combat"),"local kill");
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="staff_progress")
    public static void nestedPeriodicAndManaTiers(GameTestHelper h) {
        var p=player(h);
        try {
            var staff=ModItems.ref("master_staff").toStack();
            p.setItemInHand(InteractionHand.MAIN_HAND,staff);
            p.tickCount=20;
            staff.inventoryTick(p.level(),p,0,true);
            h.assertTrue(done(p,"mana_1") && done(p,"mana_2") && !done(p,"mana_3"), "base cap");
            cast(p,800,"mini_magic_bolt_timer","mini_magic_bolt_collision","mini_magic_bolt_expire","mini_magic_bolt");
            for(int i=0;i<3;i++) {
                var shot=shots(p).getFirst();
                StaffCasting.releaseStoredSpell(shot);
                shot.discard();
                h.assertTrue(done(p,"nested")==(i==2),"nesting "+i);
            }
            h.assertTrue(done(p,"expire") && done(p,"timer") && done(p,"collision"),"types");
            shots(p).forEach(Projectile::discard);
            cast(p,800,"periodic","mini_magic_bolt","mini_magic_bolt");
            var pulse=shots(p).getFirst();
            for(int i=1;i<=10;i++) {
                pulse.tickCount=i*10;
                FlightRune.after(pulse);
                h.assertTrue(done(p,"periodic")==(i==10),"count "+i);
            }
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="staff_progress")
    public static void naturalDropHealingAndDelegation(GameTestHelper h) {
        var p=player(h);
        var l=h.getLevel();
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
            var mob=net.minecraft.world.entity.EntityType.COW.create(l);
            mob.setPos(p.position().add(4,0,0));
            mob.setNoAi(true);
            l.addFreshEntity(mob);
            cast(p,800,"effect_heal","mini_magic_bolt");
            var shot=shots(p).getFirst();
            StaffCasting.applyHitEffectsFromTags(shot,mob);
            h.assertFalse(done(p,"heal"),"full health");
            mob.setHealth(1);
            StaffCasting.applyHitEffectsFromTags(shot,mob);
            h.assertTrue(done(p,"heal") && mob.getHealth()>1,"healing another");
            mob.discard();
            shot.discard();
            cast(p,800,"delegate","mini_magic_bolt");
            shot=shots(p).getFirst();
            var loot=new net.minecraft.world.entity.item.ItemEntity(l,shot.getX(),shot.getY(),shot.getZ(),new ItemStack(Items.DIAMOND));
            l.addFreshEntity(loot);
            for(int i=0;i<2;i++) {
                shot.tickCount++;
                com.hkin.programmable_staff.event.ModProjectileEvents.onEntityTick(
                        new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(shot));
            }
            h.assertTrue(done(p,"collect") && !loot.isAlive() && !done(p,"lucky"),"retrieved");
            var drop=new net.minecraft.world.entity.item.ItemEntity(l,p.getX(),p.getY(),p.getZ(),new ItemStack(Items.EMERALD));
            l.addFreshEntity(drop);
            com.hkin.programmable_staff.event.StaffProgress.natural(drop);
            drop.setNoPickUpDelay();
            drop.playerTouch(p);
            h.assertTrue(done(p,"lucky") && !drop.isAlive(),"natural drop marker");
            SurvivalSummons.summon(l,p.getUUID(),"pig",p.position().add(2,0,0));
            h.assertTrue(done(p,"summon"),"summon");
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(template=ROOM,batch="staff_progress")
    public static void focusAllTenAndOrbitDuration(GameTestHelper h) {
        var p=player(h);
        var l=h.getLevel();
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND,ModItems.ref("master_staff").toStack());
            cast(p,800,"no_gravity","split_ten","focus","mini_magic_bolt");
            var fan=shots(p);
            h.assertTrue(fan.size()==10 && !done(p,"focus"),"initial split");
            for(int i=0;i<110;i++) for(var shot:fan) if(shot.isAlive()) l.tickNonPassenger(shot);
            h.assertTrue(done(p,"focus"),"focus all ten");
            fan.forEach(Projectile::discard);
            cast(p,800,"no_gravity","orbit_1","mini_magic_bolt");
            var shot=shots(p).getFirst();
            for(int i=1;i<=200;i++) {
                shot.tickCount=i;
                SpellProgress.orbit(shot,p,new Vec3(1,0,0));
                h.assertTrue(done(p,"orbit")==(i==200),"orbit "+i);
            }
        } finally {
            shots(p).forEach(Projectile::discard);
            p.server.getPlayerList().remove(p);
        }
        h.succeed();
    }
}
