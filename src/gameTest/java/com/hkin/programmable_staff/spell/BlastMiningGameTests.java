package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.function.Consumer;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class BlastMiningGameTests {
    private static Player caster(GameTestHelper h, int y) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(2.5, y, 3.5)), -90, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, ModItems.ref("master_staff").get().getDefaultInstance());
        return p;
    }

    private static void cast(Player player, String... ids) {
        var slots = Arrays.stream(ids).map(id -> ModItems.ref(id).getId()).toList();
        var data = new StaffData(800, (int)player.level().getGameTime(), 0, 0, slots);
        var stack = player.getMainHandItem();
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        StaffCasting.performCast(player.level(), player, InteractionHand.MAIN_HAND, stack,
                data, slots, 0, 1, new Vec3(1, 0, 0));
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void blastRecipeCraftsExactlyOne(GameTestHelper h) {
        var level = h.getLevel();
        var cells = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 4 ? new ItemStack(ModItems.BLANK_RUNE.get())
                    : new ItemStack(i % 2 == 0 ? Items.GUNPOWDER : Items.IRON_INGOT));
        }
        var input = CraftingInput.of(3, 3, cells);
        var matches = level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.value().matches(input, level)).toList();
        h.assertTrue(matches.size() == 1, "Expected one recipe for the Blast grid");
        var item = matches.getFirst().value().assemble(input, level.registryAccess());
        h.assertTrue(item.is(ModItems.ref("rune_blast").get()) && item.getCount() == 1, "Expected one Blast rune");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void blastRayMinesOneAndDropsOre(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 183);
        var wall = p.blockPosition().above().east(4);
        level.setBlockAndUpdate(wall, Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(wall.east(), Blocks.STONE.defaultBlockState());
        cast(p, "rune_lightsaber");
        h.assertTrue(level.getBlockState(wall).is(Blocks.DIAMOND_ORE), "Ordinary saber must leave ore alone");
        cast(p, "rune_blast", "rune_lightsaber");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(wall).inflate(.5));
        h.assertTrue(level.isEmptyBlock(wall) && level.getBlockState(wall.east()).is(Blocks.STONE)
                && drops.size() == 1 && drops.getFirst().getItem().is(Items.DIAMOND), "Mine just the ore and drop a diamond");
        drops.forEach(ItemEntity::discard);
        cast(p, "rune_blast", "spell_rune_v2");
        h.assertTrue(level.isEmptyBlock(wall.east()), "Spark ray can mine stone");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void blastUsesActualCurveAndStopsAtLivingTargets(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 191);
        var front = p.blockPosition().above().east(2);
        var side = front.south();
        level.setBlockAndUpdate(front, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(side, Blocks.STONE.defaultBlockState());
        cast(p, "rune_blast", "rune_wave", "rune_lightsaber");
        h.assertTrue(level.isEmptyBlock(side) && !level.isEmptyBlock(front), "Wave hits the off-axis block");
        var cow = EntityType.COW.create(level);
        cow.moveTo(p.position().add(.95, .5, 0));
        cow.setNoAi(true);
        level.addFreshEntity(cow);
        cast(p, "rune_blast", "rune_lightsaber");
        h.assertTrue(!level.isEmptyBlock(front) && cow.getHealth() < cow.getMaxHealth(), "Cannot mine behind a mob");
        cow.discard();
        level.removeBlock(front, false);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void blastRespectsProtectionAndVetoes(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 199);
        var wall = p.blockPosition().above().east(3);
        for (var block : java.util.List.of(Blocks.BEDROCK, Blocks.OBSIDIAN, Blocks.CHEST)) {
            level.setBlockAndUpdate(wall, block.defaultBlockState());
            cast(p, "rune_blast", "rune_lightsaber");
            h.assertTrue(level.getBlockState(wall).is(block), "Protected or too hard " + block);
        }
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        for (var veto : java.util.List.of("rune_no_blast", "rune_harmless", "rune_phasing")) {
            cast(p, "rune_blast", veto, "rune_lightsaber");
            cast(p, veto, "rune_blast", "rune_lightsaber");
            h.assertTrue(!level.isEmptyBlock(wall), "Must respect " + veto);
        }
        int[] checks = {0};
        Consumer<BlockEvent.BreakEvent> blockBreak = event -> {
            if (event.getPlayer() == p && event.getPos().equals(wall)) {
                checks[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, blockBreak);
        try { cast(p, "rune_blast", "rune_lightsaber"); }
        finally { NeoForge.EVENT_BUS.unregister(blockBreak); }
        h.assertTrue(checks[0] == 1 && !level.isEmptyBlock(wall), "Respect cancelled break");
        p.getAbilities().mayBuild = false;
        cast(p, "rune_blast", "rune_lightsaber");
        h.assertTrue(!level.isEmptyBlock(wall), "No build permission");
        level.removeBlock(wall, false);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void projectileMinesAndStillBounces(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 207);
        var wall = p.blockPosition().above().east(2);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        cast(p, "rune_blast", "rune_ricochet", "rune_mini_magic_bolt");
        var shot = level.getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(3),
                e -> e.getOwner() == p).getFirst();
        shot.tick();
        FlightRune.after(shot);
        h.assertTrue(level.isEmptyBlock(wall) && shot.isAlive() && shot.getDeltaMovement().x < 0,
                "Block impact must mine and reflect");
        shot.discard();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void movingWellDropsTheOreItTouches(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 215);
        var wall = p.blockPosition().above().east(3);
        level.setBlockAndUpdate(wall, Blocks.IRON_ORE.defaultBlockState());
        cast(p, "rune_blast", "rune_black_hole");
        var shot = level.getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(3),
                e -> e.getOwner() == p).getFirst();
        for (int i = 0; i < 9 && !level.isEmptyBlock(wall); i++) shot.tick();
        shot.discard();
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(wall).inflate(.5));
        h.assertTrue(level.isEmptyBlock(wall) && drops.size() == 1 && drops.getFirst().getItem().is(Items.RAW_IRON),
                "Well should harvest an ore once instead of deleting it");
        drops.forEach(ItemEntity::discard);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "blast_mining")
    public static void primedTntMinesOnContactOnlyOnce(GameTestHelper h) {
        var level = h.getLevel();
        var p = caster(h, 223);
        var wall = p.blockPosition().above().east(3);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wall.east(), Blocks.STONE.defaultBlockState());
        cast(p, "rune_blast", "rune_tnt");
        var tnt = level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class,
                p.getBoundingBox().inflate(3), e -> e.getOwner() == p).getFirst();
        for (int i = 0; i < 6; i++) {
            FlightRune.before(tnt);
            tnt.tick();
            FlightRune.after(tnt);
        }
        h.assertTrue(level.isEmptyBlock(wall) && !FlightRune.has(tnt, FlightRune.BLAST)
                && !level.isEmptyBlock(wall.east()), "TNT should mine once before its normal detonation");
        tnt.discard();
        level.removeBlock(wall.east(), false);
        h.succeed();
    }
}
