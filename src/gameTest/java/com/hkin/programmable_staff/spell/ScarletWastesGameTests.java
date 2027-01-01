package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class ScarletWastesGameTests {
    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, Vec3 pos) {
        var mob = type.create(level);
        mob.setPos(pos);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = "survival_qa_room")
    public static void scarletRecipeAndCures(GameTestHelper test) {
        var level = test.getLevel();
        test.assertTrue(ScarletWastes.inDisk(192,0) && ScarletWastes.inDisk(-130,130)
                && !ScarletWastes.inDisk(192.01,0) && !ScarletWastes.inDisk(136,136), "Circular rain boundary");
        var input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.WITHER_ROSE), new ItemStack(Items.NETHER_STAR),
                new ItemStack(Items.ROSE_BUSH), new ItemStack(ModItems.BLANK_RUNE.get())));
        test.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).isEmpty(),
                "Retired SCARLET_WASTES ingredients should not craft anything");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        FlowerRot.infect(level, player, player.getUUID());
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
        Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET), level, player);
        test.assertTrue(player.hasEffect(FlowerRot.ROT) && !player.hasEffect(MobEffects.POISON), "Milk must only cure poison");
        player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);
        player.removeAllEffects();
        player.removeEffect(FlowerRot.ROT);
        test.assertTrue(player.hasEffect(FlowerRot.ROT) && player.getEffect(FlowerRot.ROT).isInfiniteDuration(), "Rot cured");
        for (var mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
            var safe = test.makeMockPlayer(mode);
            FlowerRot.infect(level, safe, player.getUUID());
            test.assertTrue(!safe.hasEffect(FlowerRot.ROT), "Game mode exemption");
        }
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "rose_harmless", timeoutTicks = ScarletWastes.BLOOM+80)
    public static void harmlessBloom(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absoluteVec(new Vec3(4.5, 255, 4.5));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin);
        Mob witness = spawn(level, EntityType.COW, origin);
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
        var data = new StaffData(1000, 0, 0, 0, List.of(ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_HARMLESS.getId(), ContentFixtures.RUNE_SCARLET_WASTES.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), data);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        StaffCasting.performCast(level, player, InteractionHand.MAIN_HAND, staff, data, data.runes(), 60, 4, new Vec3(0,1,0));
        test.runAfterDelay(ScarletWastes.BLOOM+35, () -> {
            test.assertTrue(ScarletWastes.active(level, player.getUUID()) && !witness.hasEffect(FlowerRot.ROT),
                    "Harmless modifier must preserve the bloom without infection");
            witness.discard();
            test.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "rose_death")
    public static void roseOnAnyDeath(GameTestHelper test) {
        var level = test.getLevel();
        var foot = test.absolutePos(new BlockPos(3, 14, 3));
        var stone = foot.east(2);
        level.setBlockAndUpdate(foot.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(stone.below(), Blocks.STONE.defaultBlockState());
        for (var pos : List.of(foot, stone)) {
            Mob cow = spawn(level, EntityType.COW, Vec3.atBottomCenterOf(pos));
            FlowerRot.infect(level, cow, cow.getUUID());
            cow.hurt(level.damageSources().generic(), 100);
        }
        test.assertTrue(level.getBlockState(foot).is(Blocks.ROSE_BUSH)
                && level.getBlockState(foot.above()).is(Blocks.ROSE_BUSH), "Rose not planted");
        test.assertTrue(level.getBlockState(stone.below()).is(Blocks.STONE) && level.isEmptyBlock(stone), "Stone overwritten");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(stone).inflate(.5), e -> e.getItem().is(Items.ROSE_BUSH));
        test.assertTrue(drops.size()==1 && drops.getFirst().getItem().getCount()==1, "Expected one fallback rose");
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "rose_lifecycle", timeoutTicks = ScarletWastes.DURATION + 150)
    public static void petalsAndCarriers(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        // Keep the persistent spell well above all other fixtures.
        var origin = test.absoluteVec(new Vec3(4.5, 104, 4.5));
        player.setPos(origin);
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
        var data = new StaffData(1000, 0, 0, 0, List.of(ContentFixtures.RUNE_SCARLET_WASTES.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(), data);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        for (int i=0; i<2; i++) {
            var current = staff.get(ModDataComponents.STAFF_DATA.get());
            int delay = StaffCasting.performCast(level, player, InteractionHand.MAIN_HAND, staff, current,
                    current.runes(), 60, 4, new Vec3(0,1,0));
            test.assertTrue(delay==(i==0?60:0) && staff.get(ModDataComponents.STAFF_DATA.get()).mana()==0,
                    "Duplicate bloom or incorrect mana");
        }
        var cow = spawn(level, EntityType.COW, origin);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
        cow.setHealth(600);
        var remote = origin.add(0,ScarletWastes.HEIGHT+12,0);
        var pig = spawn(level, EntityType.PIG, remote.add(2.5,0,0));
        var sheep = spawn(level, EntityType.SHEEP, remote.add(5,0,0));
        test.runAfterDelay(ScarletWastes.BLOOM-15, () -> test.assertTrue(!cow.hasEffect(FlowerRot.ROT), "Infected before bloom"));
        test.runAfterDelay(ScarletWastes.BLOOM+15, () -> {
            test.assertTrue(cow.hasEffect(FlowerRot.ROT) && !pig.hasEffect(FlowerRot.ROT), "Field bounds");
            var clone = EntityType.COW.create(level);
            clone.load(cow.saveWithoutId(new CompoundTag()));
            clone.removeAllEffects();
            test.assertTrue(clone.hasEffect(FlowerRot.ROT), "Carrier lost rot on save/load");
            cow.setPos(remote);
        });
        test.runAfterDelay(ScarletWastes.BLOOM+38, () -> test.assertTrue(pig.hasEffect(FlowerRot.ROT) && !sheep.hasEffect(FlowerRot.ROT),
                "First contact outside field"));
        test.runAfterDelay(ScarletWastes.BLOOM+79, () -> test.assertTrue(sheep.hasEffect(FlowerRot.ROT) && cow.getHealth()<600,
                "Missing secondary spread or damage"));
        test.runAfterDelay(ScarletWastes.BLOOM+160, () -> test.assertTrue(cow.position().distanceToSqr(remote)<.01, "Rot knocked carrier away"));
        test.runAfterDelay(500, cow::discard);
        test.runAfterDelay(ScarletWastes.BLOOM + 2*60*60*20, () ->
                test.assertTrue(ScarletWastes.active(level, player.getUUID()), "Bloom lost after two hours"));
        // Enter late so the carrier survives until after the five-second observation window.
        test.runAfterDelay(ScarletWastes.DURATION-100, () -> {
            var carrier = spawn(level, EntityType.COW, origin);
            test.runAfterDelay(95, () -> {
                test.assertTrue(ScarletWastes.active(level, player.getUUID()) && carrier.hasEffect(FlowerRot.ROT),
                        "Late exposure or early bloom expiry");
                carrier.setPos(remote);
            });
            test.runAfterDelay(105, () -> {
                test.assertTrue(!ScarletWastes.active(level, player.getUUID()) && carrier.hasEffect(FlowerRot.ROT),
                        "Flower did not expire independently");
                var late = spawn(level, EntityType.COW, remote.add(-2,0,0));
                var clean = spawn(level, EntityType.COW, origin);
                test.runAfterDelay(35, () -> {
                    test.assertTrue(late.hasEffect(FlowerRot.ROT) && !clean.hasEffect(FlowerRot.ROT),
                            "Expired flower infected targets or carrier stopped spreading");
                    late.discard();
                    clean.discard();
                    carrier.discard();
                    test.succeed();
                });
            });
        });
    }
}
