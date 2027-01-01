package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class WorldHeartGameTests {
    private static ResourceLocation rune(String name) {
        return ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_" + name);
    }

    @GameTest(template = "survival_qa_room", batch = "world_heart", timeoutTicks = 30000)
    public static void relayAcrossUnloadedTerrain(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var origin = h.absoluteVec(new Vec3(4.5, 140, 4.5));
        p.moveTo(origin, 0, 0);
        var stack = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var slots = new ArrayList<ResourceLocation>();
        slots.add(rune("world_heart"));
        slots.add(rune("no_gravity"));
        slots.addAll(Collections.nCopies(6, rune("magic_arrow_timer")));
        slots.add(rune("magic_arrow"));
        var data = new StaffData(800, (int)level.getGameTime(), 0, 0, slots);
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        BlockPos middle = BlockPos.containing(origin.add(512, 0, 0));
        h.assertFalse(level.hasChunkAt(middle), "middle of flight must start unloaded");
        h.assertTrue(StaffCasting.performCast(level, p, InteractionHand.MAIN_HAND, stack, data,
                slots, 60, 4, new Vec3(1, 0, 0)) == 60, "launch");
        String tag = StaffCasting.TAG_CASTER_UUID_PREFIX + p.getUUID();
        // Put the target near the far edge of its chunk. Don't load it on behalf of the arrow.
        int x = ((BlockPos.containing(origin).getX() + 1016) & ~15) + 13;
        BlockPos end = new BlockPos(x, middle.getY() + 1, middle.getZ());
        h.assertFalse(level.hasChunkAt(end), "target must start unloaded");
        class Watch implements Runnable {
            Husk target;
            boolean hit;

            @Override public void run() {
                if (!hit && h.getTick() % 1000 == 0) {
                    double farthest = 0;
                    for (var e : level.getAllEntities()) {
                        if (e instanceof Arrow && e.getTags().contains(tag)) {
                            farthest = Math.max(farthest, e.getX() - origin.x);
                        }
                    }
                    LogUtils.getLogger().info("WorldHeart probe tick={} range={} target={}", h.getTick(), farthest, target);
                }
                if (!hit && target == null && level.isPositionEntityTicking(end)) {
                    target = EntityType.HUSK.create(level);
                    target.setNoAi(true);
                    target.setNoGravity(true);
                    target.setPersistenceRequired();
                    target.moveTo(Vec3.atBottomCenterOf(end));
                    h.assertTrue(level.addFreshEntity(target), "target spawn");
                }
                if (!hit && target != null && target.getHealth() < target.getMaxHealth()) {
                    var damage = target.getLastDamageSource();
                    h.assertTrue(damage != null && damage.getDirectEntity() instanceof Arrow arrow
                            && arrow.getTags().contains(tag) && arrow.getTags().contains(StaffCasting.TAG_WORLD_HEART),
                            "expected World Heart relay arrow");
                    h.assertFalse(level.hasChunkAt(middle), "released trail still held");
                    LogUtils.getLogger().info("WorldHeart relay range={} damage={} middleLoaded=false tick={}",
                            target.getX() - origin.x, target.getMaxHealth() - target.getHealth(), h.getTick());
                    target.discard();
                    hit = true;
                }
                h.assertTrue(hit, "waiting for arrow impact");
                h.assertFalse(level.hasChunkAt(end), "target chunk still loaded");
                LogUtils.getLogger().info("WorldHeart target chunk released tick={}", h.getTick());
            }
        }
        h.succeedWhen(new Watch());
    }

    @GameTest(template = "survival_qa_room", batch = "world_heart", timeoutTicks = 6000)
    public static void sharedChunkAndCleanup(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var start = h.absolutePos(new BlockPos(0, 135, 0)).offset(0, 0, -2048);
        h.assertFalse(level.hasChunkAt(start), "test needs an unloaded area");
        var a = new MagicBoltProjectile(p, level);
        var b = new MagicBoltProjectile(p, level);
        for (var shot : new MagicBoltProjectile[]{a, b}) {
            shot.setPos(Vec3.atCenterOf(start));
            shot.addTag(StaffCasting.TAG_WORLD_HEART);
            h.assertTrue(level.addFreshEntity(shot), "remote spawn");
        }
        h.onEachTick(() -> {
            if (!a.isRemoved() && b.tickCount > 5) a.discard();
            if (!b.isRemoved() && b.tickCount > 135) {
                h.assertTrue(a.isRemoved() && level.isPositionEntityTicking(start), "shared ticket lost");
                b.discard();
            }
            if (b.isRemoved() && !level.hasChunkAt(start)) {
                LogUtils.getLogger().info("WorldHeart shared chunk released after {} ticks", b.tickCount);
                h.succeed();
            }
        });
    }
}
