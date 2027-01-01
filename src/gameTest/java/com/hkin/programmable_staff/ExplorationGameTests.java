package com.hkin.programmable_staff;

import com.hkin.programmable_staff.component.*;
import com.hkin.programmable_staff.content.ExplorationLoot;
import com.hkin.programmable_staff.content.StaffCatalog;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.menu.StaffEditMenu;
import com.hkin.programmable_staff.spell.ModEffects;
import com.hkin.programmable_staff.spell.StaffCasting;
import io.netty.buffer.Unpooled;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public final class ExplorationGameTests {
    private static StaffData data(ItemStack stack) { return stack.get(ModDataComponents.STAFF_DATA.get()); }
    private static ItemStack example(String name, int count) {
        var design = ExplorationLoot.pools().values().stream().flatMap(List::stream)
                .filter(d -> d.id().equals(name)).findFirst().orElseThrow();
        var random = RandomSource.create(557);
        for (int i = 0; i < 100; i++) {
            var stack = design.roll(random);
            if (Exploration.of(stack).count() == count) return stack;
        }
        throw new AssertionError(name);
    }

    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void actualLootTables(GameTestHelper h) {
        var l = h.getLevel();
        var access = l.getServer().reloadableRegistries();
        var chest = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        var guardian = new ElderGuardian(EntityType.ELDER_GUARDIAN, l);
        var mob = new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.THIS_ENTITY, guardian)
                .withParameter(LootContextParams.DAMAGE_SOURCE, l.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        var names = new HashSet<String>();
        for (var e : ExplorationLoot.pools().entrySet()) {
            var table = access.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, e.getKey()));
            var missing = new HashSet<>(e.getValue());
            for (int i = 1; i <= 400 && !missing.isEmpty(); i++) {
                var items = table.getRandomItems(e.getKey().getPath().startsWith("entities/") ? mob : chest, i*98791L);
                int found = 0;
                for (var stack : items) {
                    if (Exploration.of(stack).count() == 0) continue;
                    found++;
                    h.assertTrue(stack.is(ModItems.ref("master_staff").get()) && Exploration.of(stack).appearance() > 0,
                            "Exploration drop must use a named master staff with a rolled appearance");
                    String key = ((net.minecraft.network.chat.contents.TranslatableContents)
                            stack.get(DataComponents.ITEM_NAME).getContents()).getKey();
                    var design = e.getValue().stream().filter(d -> key.equals("exploration.programmable_staff." + d.id()))
                            .findFirst().orElseThrow();
                    names.add(design.id());
                    missing.remove(design);
                }
                h.assertTrue(found <= 1, "Duplicate roll " + e.getKey());
            }
            h.assertTrue(missing.isEmpty(), "Missing drops at " + e.getKey() + " " + missing);
        }
        h.assertTrue(names.size() == 32, "Missing named staffs " + names);
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void allRollsAndPersistence(GameTestHelper h) {
        var rng = RandomSource.create(91);
        var access = h.getLevel().registryAccess();
        var designs = ExplorationLoot.pools().values().stream().flatMap(List::stream).distinct().toList();
        var meshes = new HashSet<String>();
        h.assertTrue(StaffCatalog.appearanceCount() == 22, "Numbered appearance count");
        for (int i = 1; i <= 22; i++) {
            String expected = i <= 17 ? String.format(Locale.ROOT, "material_staff_%02d", i)
                    : List.of("gale_staff", "weaver_staff", "siege_staff", "conduit_staff", "chaos_staff").get(i - 18);
            String id = StaffCatalog.meshId(i, "");
            h.assertTrue(id.equals(expected) && meshes.add(id) && !((StaffItem) ModItems.ref(id).get()).showInCreative(),
                    "Appearance " + i + " must refer to a distinct hidden mesh");
        }
        var old = new net.minecraft.nbt.CompoundTag();
        old.putInt("mask", 4);
        old.putInt("mana_delta", 20);
        old.putInt("regen_delta", -1);
        var legacy = Exploration.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
        h.assertTrue(legacy.equals(new Exploration(4, 20, -1, 0))
                && StaffCatalog.meshId(legacy.appearance(), "master_staff").equals("master_staff")
                && StaffCatalog.meshId(23, "master_staff").equals("master_staff"), "Legacy appearance fallback");
        int[][] frequencies = {new int[11], new int[12], new int[13]};
        for (var design : designs) {
            var seen = new HashSet<Integer>();
            var masks = new HashSet<Integer>();
            var stats = new HashSet<Integer>();
            for (int i = 0; i < 360; ++i) {
                var stack = design.roll(rng);
                var roll = Exploration.of(stack);
                var n = roll.count();
                var staff = (StaffItem)stack.getItem();
                var data = data(stack);
                int size = staff.slotCapacity(stack);
                masks.add(roll.mask());
                stats.add(staff.maxMana(stack));
                h.assertTrue(size == 10+n && data.runes().size() == size && data.filledRuneCount() == n
                        && n > 0 && n <= 3 && data.runes().contains(design.runes().get(design.signature())), design.id());
                for (int k = 0; k < size; ++k) {
                    h.assertTrue(roll.fixed(k) != StaffData.isEmptySlot(data.runes().get(k)), "Lock mismatch");
                    if (roll.fixed(k)) frequencies[n-1][k]++;
                }
                h.assertTrue(roll.appearance() >= 1 && roll.appearance() <= 22 && !staff.stats().shuffleRunes()
                        && stack.is(ModItems.ref("master_staff").get()), "Appearance changed base staff " + design.id());
                if (!seen.add(roll.appearance())) continue;
                var loaded = ItemStack.parse(access, stack.save(access)).orElseThrow();
                var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access, ConnectionType.NEOFORGE);
                try {
                    ItemStack.STREAM_CODEC.encode(buf, loaded);
                    h.assertTrue(ItemStack.matches(stack, ItemStack.STREAM_CODEC.decode(buf)), "Save or sync " + design.id());
                } finally { buf.release(); }
            }
            h.assertTrue(seen.size() == 22, "Missing appearances for " + design.id() + ": " + seen);
            h.assertTrue(masks.size() > 80 && stats.size() == 9, "Insufficient variety " + design.id());
        }
        System.out.println("Exploration appearance coverage: " + designs.size() + " designs x " + meshes.size() + " meshes, saved and synced");
        for (int[] counts : frequencies) {
            double mean = Arrays.stream(counts).average().orElseThrow();
            for (int count : counts) h.assertTrue(mean > 0 && Math.abs(count-mean) < mean*.22, Arrays.toString(counts));
            System.out.println("Exploration fixed positions: " + Arrays.toString(counts));
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void lockedEditorAndFreeSlots(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE, 400));
        var inv = p.getInventory();
        for (int n = 1; n <= 3; ++n) {
            inv.clearContent();
            var stack = example("thunder_emperor", n);
            var start = data(stack);
            var roll = Exploration.of(stack);
            inv.setItem(0, stack);
            var menu = new StaffEditMenu(1, inv, stack, 0);
            int end = menu.slotCapacity;
            var rune = ModItems.ref("rune_magic_arrow").get();
            inv.setItem(9, new ItemStack(rune, 11));
            for (int i = 0; i < end; ++i) if (roll.fixed(i)) {
                for (var type : ClickType.values()) menu.clicked(i, 1, type, p);
                h.assertTrue(menu.getCarried().isEmpty() && menu.quickMoveStack(p,i).isEmpty()
                        && !menu.getSlot(i).mayPlace(new ItemStack(rune)) && !menu.getSlot(i).mayPickup(p), "Fixed pickup");
                menu.setCarried(new ItemStack(rune));
                menu.clicked(i, 0, ClickType.PICKUP, p);
                h.assertTrue(menu.getCarried().is(rune), "Fixed swap");
                menu.setCarried(ItemStack.EMPTY);
            }
            for (int i = 0; i < 11; i++) menu.quickMoveStack(p, end);
            h.assertTrue(menu.filled() == end && inv.getItem(9).getCount() == 1, "Not ten free slots");
            for (int i = 0; i < end; ++i) menu.quickMoveStack(p, i);
            h.assertTrue(start.equals(data(stack)) && menu.filled() == n, "Fixed rune moved");
            h.assertTrue(roll.equals(Exploration.of(stack)), "Editing changed the appearance");
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void unopenedChest(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new net.minecraft.core.BlockPos(4, 8, 4));
        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(pos);
        for (long seed = 1; seed < 128; seed++) {
            chest.clearContent();
            chest.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.DESERT_PYRAMID, seed);
            chest.unpackLootTable(null);
            for (int i = 0; i < chest.getContainerSize(); i++) {
                var stack = chest.getItem(i);
                if (Exploration.of(stack).count() == 0) continue;
                var taken = chest.removeItem(i, 1);
                h.assertTrue(chest.getLootTable() == null && chest.getItem(i).isEmpty()
                        && taken.is(ModItems.ref("master_staff").get()), "Chest rerolled");
                h.succeed();
                return;
            }
        }
        h.fail("No desert chest generated an exploration staff");
    }

    @GameTest(template = "survival_qa_room", batch = "exploration")
    public static void survivalUse(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var l = h.getLevel();
        var s = example("fire_crystal", 3);
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
        p.setPos(h.absoluteVec(new Vec3(4, 8, 4)));
        var staff = (StaffItem)s.getItem();
        var original = staff.resolveData(s, l);
        var stats = staff.stats();
        h.assertTrue(original.mana() == 800 + Exploration.of(s).manaDelta(), "Rolled capacity");
        h.assertTrue(StaffCasting.performCast(l, p, InteractionHand.MAIN_HAND, s, original, original.runes(),
                stats.cooldownSeconds()*20, stats.castLimit(), new Vec3(0,1,0)) > 0, "Failed cast");
        h.assertTrue(data(s).mana() < original.mana() && s.getDamageValue() == 1
                && original.runes().equals(data(s).runes()), "Cost or fixed slots lost");
        h.succeed();
    }
}
