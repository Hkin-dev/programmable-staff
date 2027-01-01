package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.network.SaberPathPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.function.Consumer;
import java.util.Arrays;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class SaberPathGameTests {
    private static final Vec3 EAST = new Vec3(1,0,0);
    private static Player caster(GameTestHelper h, int height) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(h.absoluteVec(new Vec3(2.5, height, 3.5)), -90, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ContentFixtures.MASTER_STAFF.get()));
        return player;
    }

    private static LivingEntity victim(Player player, double x, double y, double z) {
        var mob = EntityType.PILLAGER.create(player.level());
        mob.moveTo(player.getEyePosition().add(x, y - mob.getBbHeight() / 2, z));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        player.level().addFreshEntity(mob);
        return mob;
    }

    private static void cast(Player p, Vec3 view, String... names) {
        var slots = Arrays.stream(names).map(n -> ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_" + n)).toList();
        var data = new StaffData(800, (int)p.level().getGameTime(), 0, 0, slots);
        StaffCasting.performCast(p.level(), p, InteractionHand.MAIN_HAND, p.getMainHandItem(), data, slots, 0, 1, view);
    }

    private static void curved(GameTestHelper h, int y, String name, double x, double dy, double dz) {
        var p = caster(h, y);
        var straight = victim(p, x, 0, 0);
        var curved = victim(p, x, dy, dz);
        cast(p, EAST, name, "lightsaber");
        h.assertTrue(curved.getHealth() == curved.getMaxHealth() - 7 && straight.getHealth() == straight.getMaxHealth(),
                name + " must damage only the off-axis target, got " + curved.getHealth() + "/" + straight.getHealth());
        curved.discard();
        straight.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "saber_reach")
    public static void saberRangeAppliesToMiningAndAllTriggers(GameTestHelper h) {
        var p = caster(h, 115);
        var level = h.getLevel();
        // The first wall face is 4.9 blocks from the eye, the second 5.1.
        var wall = p.blockPosition().above().east(5);
        for (var name : List.of("lightsaber", "lightsaber_collision", "lightsaber_timer", "lightsaber_expire")) {
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            p.setPos(wall.getX() - 5.1, p.getY(), p.getZ());
            cast(p, EAST, "blast", name);
            h.assertTrue(!level.isEmptyBlock(wall), name + " mined past five blocks");
            p.setPos(wall.getX() - 4.9, p.getY(), p.getZ());
            cast(p, EAST, "blast", name);
            h.assertTrue(level.isEmptyBlock(wall), name + " failed to mine inside five blocks");
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "saber_reach")
    public static void saberDoesNotShortenSparkInSameCast(GameTestHelper h) {
        var p = caster(h, 122);
        var mob = victim(p, 6, 0, 0);
        var slots = List.of(ContentFixtures.RUNE_LIGHTSABER.getId(), ContentFixtures.SPELL_RUNE.getId());
        var data = new StaffData(800, (int)p.level().getGameTime(), 0, 0, slots);
        StaffCasting.performCast(p.level(), p, InteractionHand.MAIN_HAND, p.getMainHandItem(), data, slots, 0, 2,
                EAST, List.of(), 72);
        h.assertTrue(mob.getHealth() == mob.getMaxHealth() - 3, "Only the spark should reach the distant target");
        mob.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void saberWaveHitsCrest(GameTestHelper h) {
        curved(h, 84, "wave", 1.7, 0, .8);
    }

    @GameTest(template = "survival_qa_room")
    public static void saberHelixHitsOffAxis(GameTestHelper h) {
        curved(h, 94, "spiral", 1.3, -.6, .56);
    }

    @GameTest(template = "survival_qa_room")
    public static void saberReflectionHitsOnlyAfterWall(GameTestHelper h) {
        var p = caster(h, 104);
        var wall = BlockPos.containing(p.getEyePosition().add(2,0,1));
        h.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var reflected = victim(p, .55, 0, 1.25);
        var behind = victim(p, 3, 0, 1.5);
        cast(p, new Vec3(1,0,.5), "ricochet", "lightsaber");
        h.assertTrue(reflected.getHealth() == reflected.getMaxHealth() - 7 && behind.getHealth() == behind.getMaxHealth(),
                "Reflected path missed target or leaked through wall");
        reflected.discard();
        behind.discard();
        h.getLevel().removeBlock(wall, false);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void saberHomingBendsAndStopsAtCover(GameTestHelper h) {
        var p = caster(h, 154);
        var mob = victim(p, 3.6, 0, 1.6);
        var wall = BlockPos.containing(p.getEyePosition().add(3,0,0));
        for (int z=-1; z<=3; z++) h.getLevel().setBlockAndUpdate(wall.offset(0,0,z), Blocks.STONE.defaultBlockState());
        cast(p, EAST, "homing_5", "lightsaber");
        h.assertTrue(mob.getHealth() == mob.getMaxHealth(), "Homing cut through cover");
        for (int z=-1; z<=3; z++) h.getLevel().removeBlock(wall.offset(0,0,z), false);
        cast(p, EAST, "homing_5", "lightsaber");
        h.assertTrue(mob.getHealth() == mob.getMaxHealth()-7, "Uncovered homing missed");
        mob.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void saberReturnDoesNotDoubleHit(GameTestHelper h) {
        var p = caster(h, 114);
        var mob = victim(p, 2, 0, 0);
        var state = new StaffCasting.CastState();
        state.flight.add(FlightRune.TURNBACK);
        state.enchantments = new SpellEnchantments(false, 0, 1, SpellDamage.NONE);
        var origin = p.getEyePosition();
        var result = new SaberTrace(h.getLevel(),p,state,origin).trace(origin,EAST);
        h.assertTrue(result.hits().size()==1 && result.end().point().distanceTo(origin)<.001 &&
                result.points().stream().anyMatch(v -> v.distanceTo(origin.add(2.5,0,0)) < .001),
                "Half-range turnaround or one-hit-per-ray failed");
        mob.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void saberRangeWithFarsightAndPacketRoundTrip(GameTestHelper h) {
        var p = caster(h, 124);
        var state = new StaffCasting.CastState(800,List.of(),72);
        state.flight.addAll(List.of(FlightRune.SPIRAL,FlightRune.WAVE));
        var from = p.getEyePosition();
        var points = new SaberTrace(h.getLevel(),p,state,from).trace(from,new Vec3(0,1,0)).points();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
        try {
            var message = new SaberPathPayload(h.getLevel().dimension().location(),points);
            SaberPathPayload.CODEC.encode(buf,message);
            h.assertTrue(buf.readableBytes() < 1500, "Excessive packet size");
            var decoded = SaberPathPayload.CODEC.decode(buf);
            double length = 0;
            for (int i=1;i<points.size();i++) {
                length += points.get(i).distanceTo(points.get(i-1));
                h.assertTrue(points.get(i).distanceTo(decoded.points().get(i)) < .0023, "Path packet lost precision");
            }
            h.assertTrue(Math.abs(length-5)<.001 && buf.readableBytes()==0, "Modified saber must travel five blocks even with 72-block targeting");
        } finally { buf.release(); }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void curvedCollisionReleasesOnceAtContact(GameTestHelper h) {
        var p = caster(h, 138);
        var target = victim(p, 1.7, 0, .8);
        var state = new StaffCasting.CastState();
        state.flight.add(FlightRune.WAVE);
        var origin = p.getEyePosition();
        var first = new SaberTrace(h.getLevel(),p,state,origin).trace(origin,EAST).first();
        h.assertTrue(first != null && first.point().z - origin.z > .5, "Expected off-axis contact");
        var expected = first.point().add(first.direction().scale(.5)).add(0,-.1,0);
        var arrivals = new ArrayList<Vec3>();
        Consumer<EntityJoinLevelEvent> listener = e -> {
            var shot = e.getEntity();
            if (shot.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)
                    && shot.getTags().contains(StaffCasting.TAG_CASTER_UUID_PREFIX+p.getUUID())) {
                arrivals.add(shot.position());
            }
        };
        cast(p,EAST,"wave","lightsaber_collision","magic_bolt");
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,listener);
        h.runAfterDelay(4, () -> {
            NeoForge.EVENT_BUS.unregister(listener);
            target.discard();
            h.assertTrue(arrivals.size()==1 && arrivals.getFirst().distanceTo(expected)<.001,
                    "Wrong release origin or duplicate child: " + arrivals);
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void saberFocusAndGlideRespectWalls(GameTestHelper h) {
        var p = caster(h, 172);
        Vec3 origin = p.getEyePosition();
        var state = new StaffCasting.CastState();
        state.focus = origin.add(4,0,0);
        var focused = new SaberTrace(h.getLevel(),p,state,origin).trace(origin,new Vec3(1,0,.4));
        h.assertTrue(focused.points().stream().anyMatch(v -> v.z-origin.z > .35)
                && focused.points().stream().anyMatch(v -> v.x > origin.x+3.8 && Math.abs(v.z-origin.z)<.05),
                "Fan must open and then converge");
        var wall = BlockPos.containing(origin.add(3,0,0));
        h.getLevel().setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
        state.focus = null;
        state.flight.add(FlightRune.WALL_GLIDE);
        var glide = new SaberTrace(h.getLevel(),p,state,origin).trace(origin,EAST);
        h.assertTrue(Math.abs(glide.end().point().y - origin.y - 2.5) < .001 && glide.end().point().x <= wall.getX(),
                "Normal wall contact must climb without passing through");
        h.getLevel().removeBlock(wall,false);
        h.succeed();
    }
}
