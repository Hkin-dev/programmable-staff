package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.spell.HeavenGate;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class HeavenGateGameTests {
    @GameTest(template = "survival_qa_room", timeoutTicks = 400)
    public static void gateLifecycle(GameTestHelper helper) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 1, List.of(new ItemStack(Items.NETHER_STAR),
                new ItemStack(ModItems.BLANK_RUNE.get()), new ItemStack(Items.GOLD_BLOCK)));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).isEmpty(),
                "Retired HEAVEN_GATE ingredients should not craft anything");
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        var p = helper.absoluteVec(new Vec3(4.5, 16, 4.5));
        player.setNoGravity(true);
        player.setPos(p);
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        var data = new StaffData(800, 0, 0, 0, List.of(ContentFixtures.RUNE_HEAVEN_GATE.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), data);
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.BANE_OF_ARTHROPODS), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        var roof = BlockPos.containing(p.add(2, 4, 0));
        level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        Mob enemy = EntityType.VINDICATOR.create(level), covered = EntityType.VINDICATOR.create(level),
                cow = EntityType.COW.create(level), spider = EntityType.SPIDER.create(level);
        int i=1;
        for (Mob mob : List.of(enemy, covered, cow, spider)) {
            mob.setPos(p.add(mob == spider ? -1.5 : i++, 0, 0));
            mob.setNoGravity(true);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            mob.setHealth(100);
            level.addFreshEntity(mob);
        }
        for (int attempt=0; attempt<2; attempt++) {
            var current = staff.get(ModDataComponents.STAFF_DATA.get());
            int cooldown = StaffCasting.performCast(level, player, InteractionHand.MAIN_HAND, staff, current,
                    current.runes(), 60, 4, new Vec3(0,1,0));
            helper.assertTrue(cooldown == (attempt==0 ? 60 : 0), "Unexpected duplicate gate");
            helper.assertTrue(staff.get(ModDataComponents.STAFF_DATA.get()).mana()==200, "Mana charge");
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(HeavenGate.active(level, player.getUUID()), "Gate did not start");
        helper.runAfterDelay(250, () -> helper.assertTrue(enemy.getHealth()==100, "Main hit before expansion"));
        helper.runAfterDelay(320, () -> {
            helper.assertTrue(spider.getHealth() == 50, "Gate must preserve Bane IV after hand swap " + spider.getHealth());
            helper.assertTrue(enemy.getHealth()==60, "Expected one main strike, health " + enemy.getHealth());
            helper.assertTrue(cow.getHealth()==100 && covered.getHealth()==100, "Shelter or passive safety");
            helper.assertTrue(level.getBlockState(roof).is(Blocks.STONE), "Destroyed cover");
            helper.assertTrue(!HeavenGate.active(level, player.getUUID()), "Gate not cleared");
            level.removeBlock(roof, false);
            for (Mob mob : List.of(enemy, covered, cow, spider)) mob.discard();
            helper.succeed();
        });
    }
}
