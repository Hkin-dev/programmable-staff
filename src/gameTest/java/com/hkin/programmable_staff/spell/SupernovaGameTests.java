package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.network.StarFragmentPayload;
import com.hkin.programmable_staff.network.SupernovaPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SupernovaGameTests {
    private static BlockPos guarded;
    private static int denials;

    @SubscribeEvent
    public static void protect(BlockEvent.BreakEvent event) {
        if (event.getPos().equals(guarded)) {
            denials++;
            event.setCanceled(true);
        }
    }

    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> kind, Vec3 p) {
        var e = kind.create(level);
        e.setPos(p);
        e.setNoGravity(true);
        e.setNoAi(true);
        e.setPersistenceRequired();
        level.addFreshEntity(e);
        return e;
    }

    @GameTest(template = "survival_qa_room")
    public static void starRecipeAndClock(GameTestHelper test) {
        var level = test.getLevel();
        var input = CraftingInput.of(2, 2, List.of(new ItemStack(Items.END_CRYSTAL),
                new ItemStack(Items.CRYING_OBSIDIAN), new ItemStack(ModItems.BLANK_RUNE.get()),
                new ItemStack(Items.NETHER_STAR)));
        test.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).isEmpty(),
                "Retired SUPERNOVA ingredients should not craft anything");
        var runes = List.of(ContentFixtures.RUNE_SUPERNOVA.getId());
        test.assertTrue(StaffCasting.isSilentCast(runes), "Supernova should not play wand cues");
        test.assertTrue(StaffCasting.isSilentCast(List.of(ContentFixtures.RUNE_HARMLESS.getId(), runes.getFirst())),
                "Harmless preview should stay silent");
        test.assertTrue(!StaffCasting.isSilentCast(List.of(ContentFixtures.SPELL_RUNE.getId()))
                && !StaffCasting.isSilentCast(List.of(RUNE_SPARK_COLLISION.getId(), runes.getFirst())),
                "Other spells should keep their wand cues");
        test.assertTrue(StaffCasting.getManaCost(runes) == 1000 && StaffCasting.getChantTicks(runes, 1.) == 110, "Cost");
        test.assertTrue(Supernova.horizon(0) == 0 && Supernova.horizon(252) > 14
                && Supernova.horizon(298) == 0, "The shadow should vanish before the nova");
        test.assertTrue(Supernova.shock(300) == 0 && Supernova.shock(360) == 90, "Shock radius");
        test.assertTrue(Supernova.audioProgress(0) == 0
                && Math.abs(Supernova.audioProgress(Supernova.HUM) - .18f) < .0001
                && Math.abs(Supernova.audioProgress(Supernova.CRUSH) - .63f) < .0001
                && Supernova.audioProgress(Supernova.CUT) == 1
                && Supernova.FLASH - Supernova.CUT == 4, "Audio landmarks");
        for (int t = 0; t < Supernova.CUT; ++t)
            test.assertTrue(Supernova.audioProgress(t) < Supernova.audioProgress(t+1), "Audio progress stalled");
        for (int i=300; i<360; i++) test.assertTrue(Supernova.shock(i) < Supernova.shock(i+1), "Wave reversed");
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "nova_destruction", timeoutTicks = 480)
    public static void collapseAndCrater(GameTestHelper test) {
        var level = test.getLevel();
        Vec3 base = test.absoluteVec(new Vec3(4.5, 4., 4.5)).with(net.minecraft.core.Direction.Axis.Y, 181);
        var caster = test.makeMockServerPlayerInLevel();
        caster.setGameMode(GameType.SURVIVAL);
        caster.setNoGravity(true);
        caster.setPos(base);
        Vec3 core = base.add(0, Supernova.HEIGHT, 0);
        BlockPos p = BlockPos.containing(base);
        guarded = p.offset(3, 1, 1);
        denials = 0;
        level.setBlockAndUpdate(p.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(p.below(21), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(guarded, Blocks.CHEST.defaultBlockState());
        var protectedChest = (ChestBlockEntity) level.getBlockEntity(guarded);
        protectedChest.setItem(0, new ItemStack(Items.NETHERITE_INGOT, 51));
        level.setBlockAndUpdate(p.west(), Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(p.west());
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIAMOND, 64));
        var cow=spawn(level,EntityType.COW, core.add(15,0,0));
        var enemy=spawn(level,EntityType.VINDICATOR,core.add(-18,2,-3));
        var far=spawn(level,EntityType.SHEEP,core.add(0,95,0));
        var wave=spawn(level,EntityType.COW,core.add(0,87,0));
        var drop=new ItemEntity(level,core.x+4,core.y,core.z,new ItemStack(Items.EMERALD));
        drop.setNoGravity(true);
        drop.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(drop);
        var arrow=new Arrow(level,core.x,core.y+22,core.z,new ItemStack(Items.ARROW),null);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(.032,0,0);
        level.addFreshEntity(arrow);
        var cart = EntityType.CHEST_MINECART.create(level);
        cart.setPos(core.add(0, 89.6, 0));
        cart.setNoGravity(true);
        cart.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 51));
        level.addFreshEntity(cart);
        var staff = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
        var data = new StaffData(1000,0,0,0,List.of(ContentFixtures.RUNE_MANA_RESTORE.getId(),
                ContentFixtures.RUNE_SPLIT_THREE.getId(),ContentFixtures.RUNE_SUPERNOVA.getId()));
        staff.set(ModDataComponents.STAFF_DATA.get(),data);
        caster.setItemInHand(InteractionHand.MAIN_HAND, staff);
        for (int i=0;i<2;i++){
            var current=staff.get(ModDataComponents.STAFF_DATA.get());
            int cooldown=StaffCasting.performCast(level,caster,InteractionHand.MAIN_HAND,staff,current,
                    current.runes(),60,4,new Vec3(0,1,0));
            test.assertTrue(cooldown==(i==0?60:0),"Duplicate cast");
            test.assertTrue(staff.get(ModDataComponents.STAFF_DATA.get()).mana()==40,
                    "Duplicate mana cost");
        }
        test.runAfterDelay(40,()->test.assertTrue(cow.getX()==core.x+15 && !drop.isRemoved()
                && level.getBlockState(p.below()).is(Blocks.STONE),"Premature intake"));
        test.runAfterDelay(69,()->{
            test.assertTrue(cow.getX()<core.x+15 && Math.abs(cow.getZ()-core.z)>.5, "No inward spiral");
            test.assertTrue(arrow.tickCount > 45 && arrow.getY()<core.y+20 && arrow.getDeltaMovement().y<-.10, "Arrow velocity not deflected "+arrow.getDeltaMovement());
        });
        test.runAfterDelay(198,()->{
            test.assertTrue(!cow.isAlive() && !enemy.isAlive(), "Living entities survived intake");
            test.assertTrue(!arrow.isAlive(), "Arrow survived intake at " + arrow.position());
            test.assertTrue(!drop.isAlive(), "Drop survived intake");
            test.assertTrue(level.isEmptyBlock(p.below()) && level.isEmptyBlock(p.west()),"Crater did not open");
            test.assertTrue(chest.isEmpty() && level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(20),
                    e->e.getItem().is(Items.DIAMOND)).isEmpty(), "Chest contents survived");
            test.assertTrue(denials > 0 && level.getBlockEntity(guarded) == protectedChest
                    && protectedChest.getItem(0).getCount() == 51, "Ignored protection or emptied a protected chest");
            test.assertTrue(level.getBlockState(p.east()).is(Blocks.BEDROCK) &&
                    level.getBlockState(p.below(21)).is(Blocks.IRON_BLOCK), "Bedrock or bottom bound");
        });
        test.runAfterDelay(331,()->test.assertTrue(wave.getHealth()==wave.getMaxHealth(), "Wave hit before visible front"));
        test.runAfterDelay(363, () -> {
            test.assertTrue(cart.isRemoved() && cart.isEmpty(), "Cargo survived the wave");
            test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(cart.blockPosition()).inflate(8),
                    it -> it.getItem().is(Items.LAPIS_LAZULI)).isEmpty(), "Freight spilled behind the wave");
        });
        test.runAfterDelay(445,()->{
            test.assertTrue(!wave.isAlive() && far.getHealth()==far.getMaxHealth(),"Outer wave bound");
            test.assertTrue(!Supernova.active(level,caster.getUUID()),"Field leaked");
            protectedChest.clearContent();
            for(var pos:List.of(guarded,p.east(),p.below(21)))level.removeBlock(pos,false);
            guarded=null;
            far.discard();
            test.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "nova_lift")
    public static void genuineInfall(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.CREATIVE);
        BlockPos base = test.absolutePos(new BlockPos(3, 3, 3)).atY(199);
        player.setPos(base.getCenter());
        var crater = new StellarCrater(base.getCenter());
        var surface = new ArrayList<BlockPos>();
        var material = Blocks.BRICKS.defaultBlockState();
        try {
            for (int x = -36; x <= 36; ++x) for (int z = -36; z <= 36; ++z) {
                var pos = base.offset(x, 0, z);
                level.getChunkAt(pos);
                if (x*x + z*z > 34*34) continue;
                level.setBlockAndUpdate(pos, material);
                surface.add(pos);
            }
            test.assertTrue(Supernova.horizon(Supernova.INTAKE) == 0 && Supernova.horizon(80) > 6.,
                    "Shadow must follow infall");
            test.assertTrue(crater.lift(level, player, StellarCrater.LIFT-1, false).isEmpty(), "Early damage");
            var preview = new HashSet<BlockPos>();
            for (int age = StellarCrater.LIFT; age < StellarCrater.START; age++) {
                var batch = crater.lift(level, player, age, true);
                test.assertTrue(batch.size() <= StarFragmentPayload.MAX_PIECES, "Unbounded lift");
                for (var piece : batch) {
                    test.assertTrue(preview.add(piece.pos()) && piece.stateId() == Block.getId(material)
                            && level.getBlockState(piece.pos()) == material, "Duplicate, false or destructive preview");
                }
                if (age == Supernova.INTAKE) test.assertTrue(preview.size() >= 600, "Not enough debris before ignition");
            }
            test.assertTrue(preview.size() >= 900, "Sparse formation on an exposed plain");
            var it = preview.iterator();
            guarded = it.next();
            denials = 0;
            var rock = it.next();
            var chestPos = it.next();
            level.setBlockAndUpdate(rock, Blocks.BEDROCK.defaultBlockState());
            level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
            chest.setItem(0, new ItemStack(Items.DIAMOND, 17));
            player.getAbilities().mayBuild = false;
            test.assertTrue(crater.lift(level, player, StellarCrater.LIFT, false).isEmpty(), "No build permission");
            player.getAbilities().mayBuild = true;
            var removed = new HashSet<BlockPos>();
            int quadrants = 0;
            for (int age = StellarCrater.LIFT; age < StellarCrater.START; ++age) {
                var batch = crater.lift(level, player, age, false);
                for (var piece : batch) {
                    var pos = piece.pos();
                    int dx = pos.getX() - base.getX(), dz = pos.getZ() - base.getZ();
                    quadrants |= 1 << ((dx < 0 ? 1 : 0) | (dz < 0 ? 2 : 0));
                    test.assertTrue(removed.add(pos) && preview.contains(pos) && level.isEmptyBlock(pos)
                                    && piece.stateId() == Block.getId(material) && dx*dx + dz*dz <= StellarCrater.RADIUS*StellarCrater.RADIUS,
                            "Fragment must correspond to a distinct real removal inside the bowl");
                }
            }
            test.assertTrue(removed.size() == preview.size() - 3 && quadrants == 15, "Infall coverage");
            test.assertTrue(denials == 1 && level.getBlockState(guarded) == material &&
                    level.getBlockState(rock).is(Blocks.BEDROCK) && chest.getItem(0).getCount() == 17,
                    "Protected material, bedrock or block entity disturbed");
            test.assertTrue(crater.lift(level, player, StellarCrater.START, false).isEmpty(), "Overlapping batches");
            chest.clearContent();
        } finally {
            guarded = null;
            for (var pos : surface) level.removeBlock(pos, false);
        }
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "nova_lift")
    public static void fragmentBatches(GameTestHelper test) {
        var level = test.getLevel();
        var star = new SupernovaPayload(level.dimension().location(), new Vec3(-200.5, 64, 23.5), 11, .8f);
        var pieces = new ArrayList<StarFragmentPayload.Piece>();
        for (int i = 0; i < StarFragmentPayload.MAX_PIECES; ++i)
            pieces.add(new StarFragmentPayload.Piece(new BlockPos(-200 + i, 65, -110), Block.getId(Blocks.STONE.defaultBlockState())));
        var packet = new StarFragmentPayload(star, 23, pieces);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            StarFragmentPayload.CODEC.encode(buf, packet);
            test.assertTrue(buf.readableBytes() < 256 && packet.equals(StarFragmentPayload.CODEC.decode(buf))
                    && !buf.isReadable(), "Infall batch did not round-trip");
            for (int size : new int[] {0, StarFragmentPayload.MAX_PIECES + 1}) {
                buf.clear();
                SupernovaPayload.CODEC.encode(buf, star);
                buf.writeVarInt(23);
                buf.writeByte(size);
                boolean rejected = false;
                try {
                    StarFragmentPayload.CODEC.decode(buf);
                } catch (IllegalArgumentException expected) {
                    rejected = true;
                }
                test.assertTrue(rejected, "Invalid batch accepted");
            }
        } finally {
            buf.release();
        }
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "nova_surface")
    public static void extendedGroundWave(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.CREATIVE);
        BlockPos origin = test.absolutePos(new BlockPos(3, 3, 3)).atY(190);
        player.setPos(origin.getCenter());
        StellarCrater crater = new StellarCrater(origin.getCenter());
        var near = origin.east(50);
        var slope = origin.offset(120, 14, 0);
        var rim = origin.offset(160, -9, 0);
        var last = origin.east(159);
        var outside = origin.east(161);
        var diagonal = origin.offset(-96, 2, -128);
        var basement = origin.east(132);
        guarded = origin.east(122);
        denials = 0;
        var points = List.of(near, slope, rim, last, outside, diagonal, basement, guarded);
        for (BlockPos p : points) {
            for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2}) level.getChunkAt(p.offset(x, 0, z));
            for (int h = 0; h < 5; ++h) level.setBlockAndUpdate(p.below(h), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(basement, Blocks.BEDROCK.defaultBlockState());
        level.setBlockAndUpdate(guarded, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(guarded);
        chest.setItem(0, new ItemStack(Items.EMERALD, 23));
        test.assertTrue(Supernova.surfaceRadius(300) == 0 && Supernova.surfaceRadius(424) == 160
                && Supernova.shock(424) == 90, "Ground and entity bounds");
        try {
            for (int age = 300; age <= 424; ++age) {
                crater.sweep(level, player, age);
                if (age == 330) test.assertTrue(!level.isEmptyBlock(near), "Ground broke ahead of wave");
                if (age == 360) test.assertTrue(level.isEmptyBlock(near) && !level.isEmptyBlock(slope), "Near front");
                if (age == 400) test.assertTrue(level.isEmptyBlock(slope) && !level.isEmptyBlock(last), "Slope front");
                if (age == 423) test.assertTrue(level.isEmptyBlock(last) && !level.isEmptyBlock(rim), "159/160 boundary");
            }
            test.assertTrue(level.isEmptyBlock(diagonal) && level.isEmptyBlock(rim)
                    && !level.isEmptyBlock(outside), "160/161 boundary");
            for (BlockPos p : List.of(near, slope, rim, last, diagonal)) {
                int n = StellarCrater.stripDepth(p.getX() - origin.getX(), p.getZ() - origin.getZ());
                test.assertTrue(n >= 1 && n <= 3 && level.isEmptyBlock(p.below(n - 1))
                        && !level.isEmptyBlock(p.below(n)), "Repeated or missing erosion at " + p);
            }
            test.assertTrue(level.getBlockState(basement).is(Blocks.BEDROCK) &&
                    level.getBlockState(basement.below()).is(Blocks.STONE), "Tunnel under bedrock");
            test.assertTrue(denials == 1 && level.getBlockEntity(guarded) == chest &&
                    chest.getItem(0).getCount() == 23 && level.getBlockState(guarded.below()).is(Blocks.STONE),
                    "Protected ground or inventory changed");
            player.getAbilities().mayBuild = false;
            level.setBlockAndUpdate(rim, Blocks.STONE.defaultBlockState());
            crater.sweep(level, player, 424);
            test.assertTrue(level.getBlockState(rim).is(Blocks.STONE), "No build permission");
        } finally {
            chest.clearContent();
            guarded = null;
            for (BlockPos p : points) for (int h = 0; h < 5; ++h) level.removeBlock(p.below(h), false);
        }
        test.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "nova_modifiers", timeoutTicks = 460)
    public static void safeModifiers(GameTestHelper test) {
        var level = test.getLevel();
        Vec3 base = test.absoluteVec(new Vec3(4.5, 3., 4.5)).with(net.minecraft.core.Direction.Axis.Y, 225.);
        var visual=test.makeMockServerPlayerInLevel();
        var combat=test.makeMockServerPlayerInLevel();
        for (var player:List.of(visual,combat)) {
            player.setNoGravity(true);
            player.setGameMode(GameType.CREATIVE);
        }
        var other=base.add(0,-114,0);
        visual.setPos(base);
        combat.setPos(other);
        var first=spawn(level,EntityType.SHEEP,base.add(3,24,3));
        var second=spawn(level,EntityType.SHEEP,other.add(3,24,3));
        var item=new ItemEntity(level,other.x+5,other.y+24,other.z,new ItemStack(Items.GOLD_INGOT));
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        for (var caster:List.of(visual,combat)) {
            level.setBlockAndUpdate(caster.blockPosition().below(),Blocks.OAK_PLANKS.defaultBlockState());
            var staff=new ItemStack(ContentFixtures.MASTER_STAFF.get());
            staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
            staff.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 3);
            var modifier=caster==visual?ContentFixtures.RUNE_HARMLESS:ContentFixtures.RUNE_NO_BLAST;
            var data=new StaffData(1000,0,0,0,List.of(ContentFixtures.RUNE_MANA_RESTORE.getId(),
                    ContentFixtures.RUNE_MANA_RESTORE.getId(),
                    modifier.getId(),ContentFixtures.RUNE_SUPERNOVA.getId()));
            staff.set(ModDataComponents.STAFF_DATA.get(),data);
            caster.setItemInHand(InteractionHand.MAIN_HAND,staff);
            int result=StaffCasting.performCast(level,caster,InteractionHand.MAIN_HAND,staff,data,data.runes(),60,4,new Vec3(0,1,0));
            test.assertTrue(result==60,"Modifier prevented spell");
        }
        test.runAfterDelay(370,()->{
            test.assertTrue(first.getHealth()==first.getMaxHealth() && first.position().distanceTo(base.add(3,24,3))<.01,
                    "Harmless modifier moved or damaged a mob");
            test.assertTrue(!second.isAlive() && item.isAlive(),"No-blast should spare objects but keep combat");
            for (var caster:List.of(visual,combat)) {
                var block=caster.blockPosition().below();
                test.assertTrue(level.getBlockState(block).is(Blocks.OAK_PLANKS),"Protected terrain changed");
                level.removeBlock(block,false);
            }
            first.discard();
            item.discard();
        });
        test.runAfterDelay(445,()->test.succeed());
    }
}
