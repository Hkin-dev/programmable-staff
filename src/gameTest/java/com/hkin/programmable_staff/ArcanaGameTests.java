package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.event.ArcanaEvents;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.StaffArcana;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.network.connection.ConnectionType;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.hkin.programmable_staff.item.StaffArcana.*;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public class ArcanaGameTests {
    // Test-only subclass registered independently of ModItems and without a staff-like ID.
    private static final ResourceLocation PROBE = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "arcana_probe");

    private static final class Probe extends StaffItem {
        Probe() {
            super(new Item.Properties().durability(100),
                    new StaffStats(100, 2, 5, 4, 100, 1, 1, false, "tooltip.programmable_staff.staff_role.apprentice"));
        }
    }

    @SubscribeEvent
    public static void registerProbe(RegisterEvent event) {
        event.register(Registries.ITEM, PROBE, Probe::new);
    }

    private static Player player(GameTestHelper h) {
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setNoGravity(true);
        p.moveTo(h.absoluteVec(new Vec3(4.5, 14, 3.5)), 0, 0);
        return p;
    }

    private static ItemStack staff(Player p, int mana, ResourceLocation... slots) {
        var s = new ItemStack(ContentFixtures.MASTER_STAFF.get());
        s.set(ModDataComponents.STAFF_DATA.get(), new StaffData(mana, (int)p.level().getGameTime(), 0, 0, List.of(slots)));
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
        return s;
    }

    private static void add(Player p, ItemStack s, ResourceKey<Enchantment> key, int level) {
        s.enchant(p.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key), level);
    }

    private static int mana(ItemStack s) {
        return s.get(ModDataComponents.STAFF_DATA.get()).mana();
    }

    @GameTest(template = "survival_qa_room")
    public static void enchantingTableAndBooks(GameTestHelper h) {
        var p = player(h);
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var stack = staff(p, 333, ContentFixtures.SPELL_RUNE.getId());
        for (var key : StaffArcana.ALL) {
            var holder = registry.getHolderOrThrow(key);
            int rank = holder.value().getMaxLevel();
            h.assertTrue(holder.is(EnchantmentTags.IN_ENCHANTING_TABLE)
                    && !new ItemStack(Items.DIAMOND_SWORD).supportsEnchantment(holder), "table tag and scope " + key);
            var supported = holder.value().definition().supportedItems();
            var listed = supported.stream().map(net.minecraft.core.Holder::value).collect(java.util.stream.Collectors.toSet());
            for (var item : BuiltInRegistries.ITEM) {
                h.assertTrue(listed.contains(item) == (item instanceof StaffItem), "type list " + BuiltInRegistries.ITEM.getKey(item));
                if (!(item instanceof StaffItem)) continue;
                var candidate = item.getDefaultInstance();
                h.assertTrue(candidate.supportsEnchantment(holder) && candidate.isPrimaryItemFor(holder),
                        "staff " + BuiltInRegistries.ITEM.getKey(item));
            }
            h.assertTrue(!EnchantmentHelper.getAvailableEnchantmentResults(30, stack,
                    java.util.stream.Stream.of(holder)).isEmpty(), "available at 30 " + key);
            var menu = new AnvilMenu(1, p.getInventory());
            menu.getSlot(0).set(stack.copy());
            menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, rank)));
            menu.createResult();
            var enchanted = menu.getSlot(2).getItem().copy();
            h.assertTrue(!enchanted.isEmpty() && StaffEnchantments.level(enchanted, key) == rank
                    && ((StaffItem) enchanted.getItem()).maxMana(enchanted) == 800 + rank * 50 && mana(enchanted) == 333,
                    "book and mana " + key);
            if (key.equals(SOULBOUND)) {
                var curse = registry.getHolderOrThrow(Enchantments.VANISHING_CURSE);
                menu.getSlot(0).set(enchanted);
                menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(curse, 1)));
                menu.createResult();
                var combined = menu.getSlot(2).getItem();
                h.assertTrue(!combined.isEmpty() && !Enchantment.areCompatible(curse, holder)
                        && combined.getTagEnchantments().getLevel(curse) == 1
                        && combined.getTagEnchantments().getLevel(holder) == 1
                        && ((StaffItem) combined.getItem()).maxMana(combined) == 900
                        && !EnchantmentHelper.has(combined, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP),
                        "Soulbound protects a cursed staff without changing global compatibility");
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void staffDiscoveryAndAssets(GameTestHelper h) {
        var probe = (Probe) BuiltInRegistries.ITEM.get(PROBE);
        var discovered = ModItems.registeredStaffs().toList();
        h.assertTrue(discovered.contains(probe) && !probe.showInCreative()
                && probe.thumbnail().equals(PROBE.withPath("textures/item/arcana_probe_thumbnail.png")),
                "Independent staff must be picked up by the model generator and renderer, hidden by default");
        for (var item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(ProgrammableStaff.MODID)) continue;
            h.assertTrue(discovered.contains(item) == (item instanceof StaffItem), "Wrong staff selection " + id);
            if (!(item instanceof StaffItem staff) || item == probe) continue;
            String assets = "/assets/" + id.getNamespace() + "/";
            for (String resource : List.of("models/item/" + id.getPath() + ".json",
                    "staff_meshes/" + id.getPath() + ".json", staff.thumbnail().getPath())) {
                h.assertTrue(StaffItem.class.getResource(assets + resource) != null, "Missing staff asset " + resource);
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void staffRepairMaterials(GameTestHelper h) {
        var materials = java.util.Map.of(ContentFixtures.APPRENTICE_STAFF.get(), Items.COPPER_INGOT,
                ContentFixtures.SORCERER_STAFF.get(), Items.AMETHYST_SHARD, ContentFixtures.EXPERT_STAFF.get(), Items.QUARTZ,
                ContentFixtures.MASTER_STAFF.get(), Items.BLAZE_ROD);
        for (var staff : materials.keySet()) {
            for (var material : materials.values()) {
                h.assertTrue(staff.isValidRepairItem(staff.getDefaultInstance(), material.getDefaultInstance())
                        == (materials.get(staff) == material), "Repair mismatch " + staff + " / " + material);
            }
        }
        var probe = (Probe) BuiltInRegistries.ITEM.get(PROBE);
        h.assertTrue(!probe.isValidRepairItem(probe.getDefaultInstance(), Items.COPPER_INGOT.getDefaultInstance()),
                "Hidden staff should not inherit apprentice repair material");
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void newStaffNeedsNoList(GameTestHelper h) {
        var p = player(h);
        var probe = BuiltInRegistries.ITEM.get(PROBE).getDefaultInstance();
        h.assertTrue(probe.getItem() instanceof Probe, "test subclass missing");
        var registry = p.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (var key : StaffArcana.ALL) {
            var holder = registry.getHolderOrThrow(key);
            h.assertTrue(!EnchantmentHelper.getAvailableEnchantmentResults(30, probe,
                    java.util.stream.Stream.of(holder)).isEmpty(), "probe table " + key);
            var menu = new AnvilMenu(1, p.getInventory());
            menu.getSlot(0).set(probe.copy());
            menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, 1)));
            menu.createResult();
            var result = menu.getSlot(2).getItem();
            h.assertTrue(result.is(probe.getItem()) && result.getEnchantmentLevel(holder) == 1
                    && ((StaffItem) result.getItem()).maxMana(result) == 150, "probe anvil " + key);
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void enchantmentTypeSurvivesSync(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var registry = access.registryOrThrow(Registries.ENCHANTMENT);
        var probe = BuiltInRegistries.ITEM.getHolderOrThrow(ResourceKey.create(Registries.ITEM, PROBE));
        var codec = ByteBufCodecs.holderSet(Registries.ITEM);
        var ops = access.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (var key : StaffArcana.ALL) {
            var enchantment = registry.getHolderOrThrow(key).value();
            var encoded = Enchantment.DIRECT_CODEC.encodeStart(ops, enchantment).getOrThrow();
            var decoded = Enchantment.DIRECT_CODEC.parse(ops, encoded).getOrThrow();
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access, ConnectionType.NEOFORGE);
            try {
                codec.encode(buf, decoded.definition().supportedItems());
                var items = codec.decode(buf);
                h.assertTrue(items.contains(probe) && !items.contains(Items.STICK.builtInRegistryHolder())
                        && !buf.isReadable(), "staff type sync " + key);
            } finally {
                buf.release();
            }
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void pactPaysOnceAndOnlyOnSuccess(GameTestHelper h) {
        var p = player(h);
        var s = staff(p, 5, ContentFixtures.RUNE_CAST_DOUBLE.getId(), ContentFixtures.RUNE_ICICLE.getId(), ContentFixtures.RUNE_MAGIC_BOLT.getId());
        add(p, s, BLOOD_PACT, 2);
        add(p, s, MANA_BARRIER, 4);
        var item = (StaffItem)s.getItem();
        var level = h.getLevel();
        p.setHealth(3);
        item.use(level, p, InteractionHand.MAIN_HAND);
        h.assertTrue(!p.isUsingItem() && mana(s) == 5 && p.getHealth() == 3, "never spend the last half-heart");
        p.setHealth(4);
        item.use(level, p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.isUsingItem(), "can pay 55 missing with three health");
        p.releaseUsingItem();
        h.assertTrue(mana(s) == 5 && p.getHealth() == 4 && s.getDamageValue() == 0, "cancelled chant");
        item.use(level, p, InteractionHand.MAIN_HAND);
        item.releaseUsing(s, level, p, item.getUseDuration(s, p) - item.chantDurationTicks(s));
        h.assertTrue(mana(s) == 0 && p.getHealth() == 1 && s.getDamageValue() == 1, "paid once for both spells");
        p.stopUsingItem();
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void automaticPactAndInfinity(GameTestHelper h) {
        var p = player(h);
        // Allow for mana regenerated during the chant. The full cost requires five health,
        // whereas the former discount would only have required four.
        var s = staff(p, 0, ContentFixtures.RUNE_AUTO_CAST.getId(), ContentFixtures.RUNE_HARMLESS.getId(),
                ContentFixtures.SPELL_RUNE.getId());
        add(p, s, BLOOD_PACT, 3);
        add(p, s, Enchantments.INFINITY, 1);
        s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        for (int tick = 1; tick < 10; tick++) h.runAfterDelay(tick, p::tick);
        h.runAfterDelay(10, () -> {
            h.assertTrue(s.getDamageValue() == 1 && p.getHealth() == 15 && mana(s) == 0,
                    "135 mana with regeneration and blood pact, health " + p.getHealth() + ", mana " + mana(s));
            p.releaseUsingItem();
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void barrierAndFocus(GameTestHelper h) {
        var p = player(h);
        var s = staff(p, 100, ContentFixtures.SPELL_RUNE.getId());
        add(p, s, MANA_BARRIER, 4);
        add(p, s, BATTLE_FOCUS, 3);
        var off = s.copy();
        p.setItemInHand(InteractionHand.OFF_HAND, off);
        s.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        p.tick();
        h.assertTrue(StaffArcana.focus(p) == 3, "channeling");
        p.setDeltaMovement(Vec3.ZERO);
        p.knockback(1, 1, 0);
        h.assertTrue(Math.abs(p.getDeltaMovement().x + .4) < .01, "60 percent less knockback");
        p.hurt(h.getLevel().damageSources().generic(), 10);
        h.assertTrue(Math.abs(p.getHealth() - 15.8) < .01 && mana(s) == 72 && mana(off) == 100,
                "focus then one barrier " + p.getHealth() + " " + mana(s));
        for (int i = 0; i < 16; i++) p.tick();
        h.assertTrue(StaffArcana.focus(p) == 0, "no permanent focus when holding ready");
        p.stopUsingItem();
        var key = ModDataComponents.STAFF_DATA.get();
        s.set(key, s.get(key).withMana(7, (int) h.getLevel().getGameTime()));
        p.invulnerableTime = 0;
        float before = p.getHealth();
        p.hurt(h.getLevel().damageSources().generic(), 5);
        h.assertTrue(mana(s) == 0 && Math.abs(before - p.getHealth() - 4.3) < .01, "partial barrier");
        h.succeed();
    }

    // The level normally increments tickCount before Player.tick. Detached test players need both.
    private static void tickPlayer(Player player) {
        player.tickCount++;
        player.tick();
    }

    private static final ResourceKey<Enchantment> OLD_SIPHON = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "mana_siphon"));

    @GameTest(template = "survival_qa_room")
    public static void retiredSiphonCannotBeObtained(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(h);
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var old = registry.getHolderOrThrow(OLD_SIPHON);
        h.assertTrue(StaffArcana.disabled(old) && !old.is(EnchantmentTags.IN_ENCHANTING_TABLE)
                && !old.is(EnchantmentTags.TRADEABLE) && !old.is(EnchantmentTags.ON_RANDOM_LOOT), "Disabled tags");
        for (var item : ModItems.registeredStaffs().toList()) {
            var stack = item.getDefaultInstance();
            h.assertTrue(!stack.supportsEnchantment(old) && !stack.isPrimaryItemFor(old),
                    "No enchantment eligibility " + item);
        }
        var book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(old, 3));
        var menu = new AnvilMenu(1, p.getInventory());
        menu.getSlot(0).set(staff(p, 100));
        menu.getSlot(1).set(book);
        menu.createResult();
        h.assertTrue(menu.getSlot(2).getItem().isEmpty(), "Old book applied");
        var live = registry.getHolderOrThrow(BLOOD_PACT);
        book.enchant(live, 1);
        menu.getSlot(1).set(book.copy());
        menu.createResult();
        var result = menu.getSlot(2).getItem();
        h.assertTrue(!result.isEmpty() && result.getTagEnchantments().getLevel(old) == 0
                && result.getEnchantmentLevel(live) == 1, "Other book effects must survive");
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getOrThrow(net.minecraft.world.item.CreativeModeTabs.INGREDIENTS);
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
        for (var entries : List.of(tab.getDisplayItems(), tab.getSearchTabDisplayItems())) {
            h.assertTrue(entries.stream().noneMatch(stack -> EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(old) > 0)
                    && entries.stream().anyMatch(stack -> EnchantmentHelper.getEnchantmentsForCrafting(stack).getLevel(live) > 0),
                    "Creative book visibility");
        }
        h.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void retiredSiphonDoesNotRecharge(GameTestHelper h) {
        var p = player(h);
        var level = h.getLevel();
        var original = staff(p, 970, ContentFixtures.RUNE_MANA_SIPHON.getId());
        add(p, original, OLD_SIPHON, 3);
        add(p, original, BLOOD_PACT, 1);
        var old = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(OLD_SIPHON);
        var stack = ItemStack.parse(level.registryAccess(), original.save(level.registryAccess())).orElseThrow();
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var item = (StaffItem) stack.getItem();
        h.assertTrue(item.maxMana(stack) == 850 && stack.getEnchantmentLevel(old) == 0
                && stack.getTagEnchantments().getLevel(old) == 3 && StaffEnchantments.level(stack, BLOOD_PACT) == 1,
                "Saved staff effects or maximum mana incorrect");
        item.inventoryTick(stack, level, p, 0, true);
        h.assertTrue(mana(stack) == 850, "Clamp mana at the active capacity");
        var key = ModDataComponents.STAFF_DATA.get();
        int start = (int)level.getGameTime();
        stack.set(key, stack.get(key).withMana(5, start));
        var spare = stack.copy();
        p.getInventory().setItem(12, spare);
        var pos = p.blockPosition().east();
        level.setBlockAndUpdate(pos, Blocks.ENCHANTING_TABLE.defaultBlockState());
        level.setBlockAndUpdate(pos.south(2), Blocks.BOOKSHELF.defaultBlockState());
        for (int tick = 1; tick <= 40; tick++) h.runAfterDelay(tick, () -> tickPlayer(p));
        h.runAfterDelay(41, () -> {
            int expected = 5 + (int)level.getGameTime() - start;
            for (var wand : List.of(stack, spare)) {
                var data = item.resolveData(wand, level);
                h.assertTrue(data.mana() == expected && data.runes().contains(ContentFixtures.RUNE_MANA_SIPHON.getId()),
                        "Only natural mana regeneration expected " + expected + " got " + data.mana());
            }
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos.south(2), Blocks.AIR.defaultBlockState());
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room")
    public static void soulboundSurvivesDeath(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(h.absoluteVec(new Vec3(4, 14, 4)));
        var stack = staff(p, 327, ContentFixtures.RUNE_ICICLE.getId());
        add(p, stack, SOULBOUND, 1);
        stack.setDamageValue(15);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Arcana"));
        var expected = stack.copy();
        var second = new ItemStack(ContentFixtures.APPRENTICE_STAFF.get());
        add(p, second, Enchantments.VANISHING_CURSE, 1);
        add(p, second, SOULBOUND, 1);
        p.setItemInHand(InteractionHand.OFF_HAND, second);
        p.getInventory().setItem(3, new ItemStack(Items.APPLE));
        boolean keep = level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        p.die(level.damageSources().generic());
        var drops = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3));
        h.assertTrue(drops.stream().noneMatch(e -> e.getItem().is(ContentFixtures.MASTER_STAFF.get()))
                && drops.stream().anyMatch(e -> e.getItem().is(Items.APPLE)) != keep, "filtered death drops");
        var replacement = h.makeMockServerPlayerInLevel();
        replacement.restoreFrom(p, false);
        ArcanaEvents.onClone(new PlayerEvent.Clone(replacement, p, true));
        h.assertTrue(replacement.getInventory().countItem(ContentFixtures.MASTER_STAFF.get()) == 1
                && replacement.getInventory().countItem(ContentFixtures.APPRENTICE_STAFF.get()) == 1, "each bound staff exactly once");
        var actual = replacement.getInventory().getItem(0);
        h.assertTrue(ItemStack.isSameItemSameComponents(actual, expected), "all staff components restored");
        drops.forEach(ItemEntity::discard);
        h.succeed();
    }
}
