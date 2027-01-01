package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.network.TimeStopPayload;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class TimeStopGameTests {
    // GameTestHelper.makeMockServerPlayerInLevel hardcodes isCreative() even in survival mode.
    private static ServerPlayer player(ServerLevel level, GameType mode, Vec3 pos) {
        var profile = new GameProfile(UUID.randomUUID(), "clock_" + mode.getName());
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        player.setNoGravity(true);
        player.setPos(pos);
        return player;
    }

    private static Mob cow(ServerLevel level, Vec3 pos) {
        var mob = EntityType.COW.create(level);
        mob.setPos(pos);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "survival_qa_room")
    public static void timeStopRecipe(GameTestHelper test) {
        var level = test.getLevel();
        var input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.AMETHYST_SHARD),
                new ItemStack(Items.NETHER_STAR), new ItemStack(ModItems.BLANK_RUNE.get()), new ItemStack(Items.CLOCK)));
        test.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).isEmpty(),
                "Retired TIME_STOP ingredients should not craft anything");
        var runes = List.of(ContentFixtures.RUNE_TIME_STOP.getId());
        test.assertTrue(StaffCasting.getManaCost(runes) == 1000 && StaffCasting.getChantTicks(runes, 1.) == 110, "Cost");
        test.assertTrue(TimeStop.RADIUS == 128 && TimeStop.RELEASE - TimeStop.CHARGE == 600, "Space and time");
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "time_stop_preview", timeoutTicks = 740)
    public static void harmlessStopsNothing(GameTestHelper test) {
        var level = test.getLevel();
        var caster = test.makeMockPlayer(GameType.SURVIVAL);
        var base = test.absoluteVec(new Vec3(4.5, 5, 4.5)).with(Direction.Axis.Y, 157);
        caster.setPos(base);
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
        var data = new StaffData(1000, 0, 0, 0, List.of(ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_HARMLESS.getId(),
                ContentFixtures.RUNE_SPLIT_THREE.getId(), ContentFixtures.RUNE_TIME_STOP.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), data);
        caster.setItemInHand(InteractionHand.MAIN_HAND, staff);
        int result = StaffCasting.performCast(level, caster, InteractionHand.MAIN_HAND, staff,
                data, data.runes(), 60, 4, new Vec3(0, 1, 0));
        test.assertTrue(result == 60 && TimeStop.fields(level).size() == 1
                && TimeStop.fields(level).iterator().next().harmless(), "Single harmless preview");
        var cow = cow(level, base.add(2, 0, 0));
        test.runAfterDelay(410, () -> {
            test.assertTrue(!TimeStop.frozen(caster) && !TimeStop.frozen(cow) && cow.tickCount >= 405,
                    "Preview affected gameplay");
            test.assertTrue(TimeStop.delay(level, cow.blockPosition()) == 0, "Preview affected blocks");
        });
        test.runAfterDelay(708, () -> {
            test.assertTrue(TimeStop.fields(level).isEmpty(), "Leaking preview");
            cow.discard();
            test.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "time_stop_field", timeoutTicks = 905)
    public static void timeStopAndRelease(GameTestHelper test) {
        var level = test.getLevel();
        Vec3 base = test.absoluteVec(new Vec3(4.5, 4, 4.5)).with(Direction.Axis.Y, 163);
        var caster = player(level, GameType.SURVIVAL, base);
        var creative = player(level, GameType.CREATIVE, base.add(2, -3, 0));
        var observer = player(level, GameType.SPECTATOR, base.add(5, 2, 0));
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.POWER), 4);
        staff.set(ModDataComponents.STAFF_DATA.get(), new StaffData(-1, 0, 0, 0, List.of(ContentFixtures.RUNE_TIME_STOP.getId())));
        var staffItem = (com.hkin.programmable_staff.item.StaffItem) staff.getItem();
        test.assertTrue(staffItem.resolveData(staff, level).mana() == 1000, "Power IV pays for time stop without Infinity");
        caster.setItemInHand(InteractionHand.MAIN_HAND, staff);
        for (int i = 0; i < 2; i++) {
            var current = staff.get(ModDataComponents.STAFF_DATA.get());
            int result = StaffCasting.performCast(level, caster, InteractionHand.MAIN_HAND, staff,
                    current, current.runes(), 60, 4, new Vec3(0, 1, 0));
            test.assertTrue(result == (i == 0 ? 60 : 0), "Duplicate cast");
            test.assertTrue(staff.get(ModDataComponents.STAFF_DATA.get()).mana() == 0, "Duplicate cost");
        }
        TimeStopPayload packet = TimeStop.fields(level).iterator().next();
        test.assertTrue(packet.center().distanceTo(base) < .01, "Field did not target the caster plane");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            TimeStopPayload.CODEC.encode(buf, packet);
            test.assertTrue(buf.readableBytes() < 128 && packet.equals(TimeStopPayload.CODEC.decode(buf))
                    && !buf.isReadable(), "Late viewer sync");
        } finally {
            buf.release();
        }

        var victim = cow(level, base.add(2, -4, 0));
        var overlap = cow(level, base.add(0, 22, 0));
        var edge = cow(level, base.add(0, 128, 0));
        var outside = cow(level, base.add(3, 129, 0));
        var arrow = new Arrow(level, base.x, base.y - 6, base.z, new ItemStack(Items.ARROW), null);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(.055, 0, 0);
        level.addFreshEntity(arrow);
        var item = new ItemEntity(level, base.x, base.y - 8, base.z, new ItemStack(Items.GOLD_INGOT));
        item.setNoGravity(true);
        item.setDeltaMovement(0, 0, .02);
        level.addFreshEntity(item);
        var tnt = new PrimedTnt(level, base.x, base.y - 10, base.z, null);
        tnt.setFuse(480);
        tnt.setNoGravity(true);
        tnt.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(tnt);

        var furnacePos = BlockPos.containing(base).below(12);
        level.setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
        var furnace = (FurnaceBlockEntity) level.getBlockEntity(furnacePos);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON));
        furnace.setItem(1, new ItemStack(Items.COAL));
        var lamp = furnacePos.below(2);
        var water = lamp.below(2);
        var basin = List.of(water.below(2), water.below().east(), water.below().west(),
                water.below().north(), water.below().south(), water.east(), water.west(), water.south(), water.north());
        for (var pos : basin) level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
        test.runAfterDelay(50, () -> test.assertTrue(!TimeStop.frozen(caster) && arrow.tickCount > 40,
                "Time stopped before the dial finished charging"));
        test.runAfterDelay(70, () -> {
            test.assertTrue(TimeStop.frozen(caster) && TimeStop.frozen(victim)
                    && TimeStop.frozen(edge) && !TimeStop.frozen(outside), "128 block boundary " + List.of(caster, victim, edge, outside).stream().map(e -> e.position().subtract(packet.center()) + " " + e.isAlive() + " " + TimeStop.frozen(e)).toList() + " age " + (level.getGameTime() - packet.start()));
            var other = test.makeMockPlayer(GameType.SURVIVAL);
            other.setPos(base);
            boolean pvp = level.getServer().isPvpAllowed();
            var scoreboard = level.getScoreboard();
            var team = scoreboard.addPlayerTeam("clock_team");
            try {
                level.getServer().setPvpAllowed(false);
                test.assertTrue(TimeStop.frozen(caster) && !TimeStop.frozen(other), "PvP protection");
                level.getServer().setPvpAllowed(true);
                test.assertTrue(TimeStop.frozen(other), "Other survival player escaped");
                team.setAllowFriendlyFire(false);
                scoreboard.addPlayerToTeam(caster.getScoreboardName(), team);
                scoreboard.addPlayerToTeam(other.getScoreboardName(), team);
                test.assertTrue(!TimeStop.frozen(other), "Team protection");
            } finally {
                level.getServer().setPvpAllowed(pvp);
                level.getScoreboard().removePlayerTeam(team);
            }
            test.assertTrue(!TimeStop.frozen(creative) && !TimeStop.frozen(observer), "Creative / spectator");
            test.assertTrue(level.tickRateManager().isEntityFrozen(arrow) && level.tickRateManager().runsNormally(),
                    "Local suspension");
            var position = arrow.position();
            var velocity = arrow.getDeltaMovement();
            int arrowAge = arrow.tickCount, cowAge = victim.tickCount, casterAge = caster.tickCount;
            int itemAge = item.getAge(), fuse = tnt.getFuse(), outsideAge = outside.tickCount;
            level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            level.scheduleTick(lamp, Blocks.REDSTONE_LAMP, 4);
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            victim.hurt(level.damageSources().playerAttack(creative), 2);
            victim.hurt(level.damageSources().playerAttack(creative), 3);
            victim.hurt(level.damageSources().playerAttack(caster), 2);
            // This attacker is caught by the second field before its first hit is released.
            victim.hurt(level.damageSources().mobAttack(outside), 1);
            overlap.hurt(level.damageSources().playerAttack(creative), 1);
            test.runAfterDelay(50, () -> test.assertTrue(outside.tickCount - outsideAge >= 48, "Outside entity stopped"));
            test.runAfterDelay(580, () -> {
                test.assertTrue(arrow.tickCount == arrowAge && arrow.position().equals(position)
                        && arrow.getDeltaMovement().equals(velocity), "Arrow lost speed or drifted");
                test.assertTrue(victim.tickCount == cowAge && caster.tickCount == casterAge
                        && item.getAge() == itemAge && tnt.getFuse() == fuse, "Simulation advanced");
                test.assertTrue(victim.getHealth() == 10 && overlap.getHealth() == 10, "Premature damage");
                test.assertTrue(furnace.getItem(2).isEmpty() && level.getBlockState(lamp).getValue(BlockStateProperties.LIT)
                        && level.isEmptyBlock(water.below()), "Local blocks advanced");
            });
            test.runAfterDelay(605, () -> {
                test.assertTrue(!TimeStop.frozen(victim) && !TimeStop.frozen(caster) && victim.getHealth() == 4,
                        "Lost or duplicated melee damage");
                test.assertTrue(TimeStop.frozen(overlap) && overlap.getHealth() == 10, "Overlapping field released early");
                test.assertTrue(arrow.tickCount > arrowAge && arrow.getX() > position.x
                        && tnt.getFuse() < fuse && item.getAge() > itemAge, "Motion did not resume");
                test.assertTrue(!level.getBlockState(lamp).getValue(BlockStateProperties.LIT)
                        && !level.isEmptyBlock(water.below()), "Scheduled block/fluid tick lost");
                tnt.discard();
            });
        });
        test.runAfterDelay(100, () -> {
            TimeStop.open(level, creative, base.add(0, 130, 0), Vec3.ZERO, true, false);
            TimeStop.open(level, observer, base, Vec3.ZERO, true, true);
        });
        test.runAfterDelay(835, () -> {
            test.assertTrue(TimeStop.fields(level).isEmpty() && !TimeStop.frozen(overlap)
                    && overlap.getHealth() == 9 && victim.getHealth() == 4, "Residual field or duplicate hit");
            test.assertTrue(furnace.getItem(2).is(Items.IRON_INGOT), "Furnace did not resume");
            test.assertTrue(arrow.tickCount >= 233 && arrow.tickCount <= 237, "Wrong hold length: " + arrow.tickCount);
            for (var entity : List.of(item, arrow, victim, overlap, outside, edge)) entity.discard();
            for (BlockPos pos : List.of(furnacePos, lamp, water, water.below())) level.removeBlock(pos, false);
            for (var pos : basin) level.removeBlock(pos, false);
            test.succeed();
        });
    }
}
