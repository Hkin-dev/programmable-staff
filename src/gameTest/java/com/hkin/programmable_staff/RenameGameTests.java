package com.hkin.programmable_staff;

import com.hkin.programmable_staff.spell.ContentFixtures;
import static com.hkin.programmable_staff.spell.TriggerFixtures.*;
import com.google.gson.JsonParser;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.entity.ModEntities;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.spell.StaffCasting;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@GameTestHolder(ProgrammableStaff.MODID)
@PrefixGameTestTemplate(false)
public class RenameGameTests {
    @GameTest(template = "survival_qa_room")
    public static void mergedHealingRune(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        for (String namespace : List.of(OLD, ProgrammableStaff.MODID)) {
            String legacy = namespace + ":rune_heal_self";
            CompoundTag stack = new CompoundTag();
            stack.putString("id", legacy);
            stack.putInt("count", 3);
            var loaded = ItemStack.parse(access, stack).orElseThrow();
            helper.assertTrue(loaded.is(ContentFixtures.RUNE_EFFECT_HEAL.get()) && loaded.getCount() == 3,
                    "Legacy healing stack lost");
            var program = new CompoundTag();
            program.putInt("upgradeCount", 1);
            program.put("runes", strings(legacy, namespace + ":spell_rune_v2"));
            var data = StaffData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, program).getOrThrow();
            helper.assertTrue(data.runes().equals(List.of(ContentFixtures.RUNE_EFFECT_HEAL.getId(), ContentFixtures.SPELL_RUNE.getId())),
                    "Legacy healing slot lost");
            var target = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            target.setHealth(4);
            StaffCasting.applyHitEffects(data, target, 0);
            helper.assertTrue(target.getHealth() == 8 && !target.hasEffect(net.minecraft.world.effect.MobEffects.HEAL),
                    "Healing must be instant and leave no ticking effect");
            StaffCasting.applyHitEffects(data, target, 1);
            helper.assertTrue(target.getHealth() == 16, "Amplified healing failed");
            CompoundTag entity = new CompoundTag();
            String prefix = namespace + "_payload_runes_";
            entity.put("Tags", strings(prefix + legacy));
            com.hkin.programmable_staff.compat.PreviousRelease.readEntity(entity);
            helper.assertTrue(entity.getList("Tags", 8).getString(0).equals(
                    ProgrammableStaff.MODID + "_payload_runes_" + ContentFixtures.RUNE_EFFECT_HEAL.getId()), "Payload lost");
        }
        helper.succeed();
    }

    private static final String OLD = "noitastaff";

    @GameTest(template = "survival_qa_room")
    public static void oldStaffAndProgramRoundTrip(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        CompoundTag item = new CompoundTag();
        item.putString("id", OLD + ":apprentice_staff_v2");
        item.putInt("count", 1);
        CompoundTag components = new CompoundTag();
        components.putInt("minecraft:damage", 17);
        CompoundTag program = new CompoundTag();
        program.putInt("mana", 62);
        program.putInt("lastRegenTick", 100);
        program.putInt("cooldownUntilTick", 127);
        program.putInt("upgradeCount", 1);
        program.put("runes", strings(OLD + ":spell_rune_v2", OLD + ":empty_slot", OLD + ":rune_spark_collision"));
        components.put(OLD + ":staff_data", program);
        item.put("components", components);

        var loaded = ItemStack.parse(access, item).orElseThrow();
        helper.assertTrue(loaded.is(ContentFixtures.APPRENTICE_STAFF.get()) && loaded.getDamageValue() == 17, "Previous staff or damage lost");
        var expected = new StaffData(62, 100, 127, 1, List.of(
                ContentFixtures.SPELL_RUNE.getId(), StaffData.EMPTY_SLOT, RUNE_SPARK_COLLISION.getId()));
        helper.assertTrue(expected.equals(loaded.get(ModDataComponents.STAFF_DATA.get())), "Previous component or rune order lost");
        var saved = (CompoundTag) loaded.save(access);
        helper.assertTrue(saved.getString("id").equals(ContentFixtures.APPRENTICE_STAFF.getId().toString())
                && !saved.toString().contains(OLD), "Saved stack contains previous names");
        helper.assertTrue(expected.equals(ItemStack.parse(access, saved).orElseThrow().get(ModDataComponents.STAFF_DATA.get())),
                "Second load lost staff state");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void oldProjectileAndPayloadRoundTrip(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = ModEntities.MAGIC_BOLT.get().create(level);
        CompoundTag nbt = base.saveWithoutId(new CompoundTag());
        nbt.putString("id", OLD + ":magic_bolt_projectile");
        nbt.remove("Item");
        nbt.remove("SparkVariant");
        nbt.putBoolean("NoitaSparkVariant", true);
        nbt.put("Tags", strings(OLD + "_trigger_timer", OLD + "_payload_runes_" + OLD + ":spell_rune_v2|minecraft:stick",
                "other_mod_example"));
        var loaded = (MagicBoltProjectile) EntityType.create(nbt, level).orElseThrow();
        helper.assertTrue(loaded.isSparkVariant() && loaded.getTags().contains(StaffCasting.TAG_TRIGGER_TIMER)
                && loaded.getTags().contains(StaffCasting.TAG_PAYLOAD_RUNES_PREFIX + ContentFixtures.SPELL_RUNE.getId() + "|minecraft:stick")
                && loaded.getTags().contains("other_mod_example"), "Previous projectile state not restored");
        var saved = new CompoundTag();
        helper.assertTrue(loaded.save(saved) && !saved.toString().contains(OLD) && !saved.contains("NoitaSparkVariant")
                && saved.getString("id").equals(ModEntities.MAGIC_BOLT.getId().toString()) && saved.getBoolean("SparkVariant"),
                "Projectile saved under previous names");
        nbt.putString("id", OLD + ":saw_blade_projectile");
        var saw = EntityType.create(nbt, level).orElseThrow();
        var sawSave = new CompoundTag();
        helper.assertTrue(saw.save(sawSave) && sawSave.getString("id").equals(ModEntities.SAW_BLADE.getId().toString())
                && sawSave.getCompound("Item").getString("id").equals(ContentFixtures.RUNE_SAW_BLADE.getId().toString()),
                "Saw blade failed to save without a previously stored item");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void oldPlayerRecipesAndSummonsRoundTrip(GameTestHelper helper) {
        var player = testPlayer(helper);
        var saved = player.saveWithoutId(new CompoundTag());
        CompoundTag book = saved.getCompound("recipeBook");
        String oldRecipe = OLD + ":apprentice_staff_v2";
        book.put("recipes", strings(oldRecipe, "minecraft:stick"));
        book.put("toBeDisplayed", strings(oldRecipe));
        saved.put("recipeBook", book);
        CompoundTag custom = new CompoundTag();
        custom.putLongArray(OLD + "_live_summons", new long[]{200, 500});
        custom.putString("other_mod", "preserve");
        saved.put("NeoForgeData", custom);
        player.load(saved);
        var currentRecipe = helper.getLevel().getRecipeManager().byKey(ContentFixtures.APPRENTICE_STAFF.getId()).orElseThrow();
        helper.assertTrue(player.getRecipeBook().contains(currentRecipe) && player.getRecipeBook().willHighlight(currentRecipe)
                && player.getRecipeBook().contains(ResourceLocation.withDefaultNamespace("stick")), "Recipe book lost entries");
        helper.assertTrue(Arrays.equals(player.getPersistentData().getLongArray(ProgrammableStaff.MODID + "_live_summons"), new long[]{200, 500})
                && player.getPersistentData().getString("other_mod").equals("preserve"), "Summon timers or unrelated data lost");
        CompoundTag again = player.saveWithoutId(new CompoundTag());
        helper.assertTrue(!again.getCompound("recipeBook").toString().contains(OLD)
                && !again.getCompound("NeoForgeData").contains(OLD + "_live_summons"), "Player saved under previous names");
        helper.succeed();
    }

    @GameTest(template = "survival_qa_room")
    public static void oldAdvancementFileRoundTrip(GameTestHelper helper) throws Exception {
        var player = testPlayer(helper);
        var server = helper.getLevel().getServer();
        var manager = server.getAdvancements();
        String path = "recipes/combat/apprentice_staff_v2";
        var id = ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path);
        Path file = Files.createTempFile(Path.of("."), "previous-advancements-", ".json");
        Files.writeString(file, """
                {"DataVersion":3955,"%s:%s":{"criteria":{"has_iron":"2026-01-01 00:00:00 +0000"},"done":true}}
                """.formatted(OLD, path));
        var progress = new PlayerAdvancements(server.getFixerUpper(), server.getPlayerList(), manager, file, player);
        try {
            helper.assertTrue(progress.getOrStartProgress(manager.get(id)).isDone(), "Previous advancement missing");
            progress.save();
            var resaved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            helper.assertTrue(resaved.has(id.toString()) && !resaved.has(OLD + ":" + path)
                    && resaved.getAsJsonObject(id.toString()).getAsJsonObject("criteria").has("has_iron"),
                    "Advancement progress was not saved under current id");
        } finally {
            progress.stopListening();
        }
        helper.succeed();
    }

    private static ListTag strings(String... values) {
        ListTag result = new ListTag();
        for (String value : values) result.add(StringTag.valueOf(value));
        return result;
    }

    @GameTest(template = "survival_qa_room")
    public static void oldItemStatisticsRoundTrip(GameTestHelper helper) throws Exception {
        Path file = Files.createTempFile(Path.of("."), "previous-statistics-", ".json");
        Files.writeString(file, """
                {"DataVersion":3955,"stats":{"minecraft:used":{"%s:apprentice_staff_v2":17}}}
                """.formatted(OLD));
        var counter = new ServerStatsCounter(helper.getLevel().getServer(), file.toFile());
        helper.assertTrue(counter.getValue(Stats.ITEM_USED.get(ContentFixtures.APPRENTICE_STAFF.get())) == 17, "Previous item use count lost");
        counter.save();
        var saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                .getAsJsonObject("stats").getAsJsonObject("minecraft:used");
        helper.assertTrue(saved.get(ContentFixtures.APPRENTICE_STAFF.getId().toString()).getAsInt() == 17
                && !saved.has(OLD + ":apprentice_staff_v2"), "Statistics saved under previous id");
        helper.succeed();
    }

    private static ServerPlayer testPlayer(GameTestHelper helper) {
        var level = helper.getLevel();
        return new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "rename-test"), ClientInformation.createDefault());
    }
}
