package com.hkin.programmable_staff.datagen;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ToolRuneItem;
import com.hkin.programmable_staff.recipe.StaffUpgradeRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider implements IConditionBuilder {

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        saveFoundationalRecipes(output);
        saveStaffRecipes(output);
        saveProjectileRecipes(output);
        saveModifierRecipes(output);
        saveStatusEffectRecipes(output);
        saveMulticastAndSpecialRecipes(output);
        saveToolRuneRecipes(output);
        saveSummonRecipes(output);
        saveStaffUpgradeRecipe(output, "staff_slot_upgrade", ModItems.APPRENTICE_STAFF, Items.AMETHYST_SHARD, null, 0);
        saveStaffUpgradeRecipe(output, "staff_slot_upgrade_second", ModItems.APPRENTICE_STAFF, Items.DIAMOND, null, 1);
    }

    private void saveFoundationalRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SLOT_UPGRADE.get())
                .pattern("CAC")
                .pattern("ALA")
                .pattern("CAC")
                .define('C', Items.COPPER_INGOT)
                .define('A', Items.AMETHYST_SHARD)
                .define('L', Items.LAPIS_LAZULI)
                .unlockedBy("has_amethyst", has(Items.AMETHYST_SHARD))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.SPELL_RUNE.get(), 3)
                .requires(Items.LAPIS_LAZULI)
                .requires(Items.REDSTONE)
                .unlockedBy("has_lapis", has(Items.LAPIS_LAZULI))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.RUNE_DAMAGE_BOOST.get(), 3)
                .pattern(" N ")
                .pattern("NRN")
                .pattern(" N ")
                .define('N', Items.NETHERITE_SCRAP)
                .define('R', ModItems.SPELL_RUNE.get())
                .unlockedBy("has_rune", has(ModItems.SPELL_RUNE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.RUNE_HOMING.get(), 3)
                .pattern(" E ")
                .pattern("ERE")
                .pattern(" E ")
                .define('E', Items.ENDER_EYE)
                .define('R', ModItems.SPELL_RUNE.get())
                .unlockedBy("has_rune", has(ModItems.SPELL_RUNE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.RUNE_SPEED_BOOST.get(), 3)
                .pattern(" S ")
                .pattern("SRS")
                .pattern(" S ")
                .define('S', Items.SUGAR)
                .define('R', ModItems.SPELL_RUNE.get())
                .unlockedBy("has_rune", has(ModItems.SPELL_RUNE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.RUNE_SPEED_REDUCE.get(), 3)
                .pattern(" I ")
                .pattern("IRI")
                .pattern(" I ")
                .define('I', Items.ICE)
                .define('R', ModItems.SPELL_RUNE.get())
                .unlockedBy("has_rune", has(ModItems.SPELL_RUNE.get()))
                .save(output);
    }

    private void saveStaffRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.APPRENTICE_STAFF.get())
                .pattern(" CI")
                .pattern(" S ")
                .pattern("S  ")
                .define('C', Items.COPPER_INGOT)
                .define('I', Items.IRON_INGOT)
                .define('S', Items.STICK)
                .unlockedBy("has_iron", has(Items.IRON_INGOT))
                .save(output);

        saveStaffUpgradeRecipe(output, "sorcerer_staff", ModItems.APPRENTICE_STAFF, Items.GOLD_INGOT, ModItems.SORCERER_STAFF, 0);
        saveStaffUpgradeRecipe(output, "expert_staff", ModItems.SORCERER_STAFF, Items.NETHERITE_INGOT, ModItems.EXPERT_STAFF, 0);
        saveStaffUpgradeRecipe(output, "master_staff", ModItems.EXPERT_STAFF, Items.NETHER_STAR, ModItems.MASTER_STAFF, 0);
    }

    private void saveProjectileRecipes(RecipeOutput output) {
        saveProjectileVariants(output, ModItems.SPELL_RUNE, ModItems.RUNE_SPARK_COLLISION,
                ModItems.RUNE_SPARK_TIMER, ModItems.RUNE_SPARK_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_FIREBALL, Items.FIRE_CHARGE, Items.BLAZE_POWDER);
        saveProjectileVariants(output, ModItems.RUNE_FIREBALL, ModItems.RUNE_FIREBALL_COLLISION,
                ModItems.RUNE_FIREBALL_TIMER, ModItems.RUNE_FIREBALL_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_ARROW, Items.ARROW);
        saveProjectileVariants(output, ModItems.RUNE_ARROW, ModItems.RUNE_ARROW_COLLISION,
                ModItems.RUNE_ARROW_TIMER, ModItems.RUNE_ARROW_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_TNT, Items.TNT, Items.BLAZE_ROD);
        saveProjectileVariants(output, ModItems.RUNE_TNT, ModItems.RUNE_TNT_COLLISION,
                ModItems.RUNE_TNT_TIMER, ModItems.RUNE_TNT_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_MAGIC_ARROW, Items.SPECTRAL_ARROW);
        saveProjectileVariants(output, ModItems.RUNE_MAGIC_ARROW, ModItems.RUNE_MAGIC_ARROW_COLLISION,
                ModItems.RUNE_MAGIC_ARROW_TIMER, ModItems.RUNE_MAGIC_ARROW_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_MAGIC_BOLT, Items.AMETHYST_SHARD);
        saveProjectileVariants(output, ModItems.RUNE_MAGIC_BOLT, ModItems.RUNE_MAGIC_BOLT_COLLISION,
                ModItems.RUNE_MAGIC_BOLT_TIMER, ModItems.RUNE_MAGIC_BOLT_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_SAW_BLADE, Items.IRON_INGOT, Items.FLINT);
        saveProjectileVariants(output, ModItems.RUNE_SAW_BLADE, ModItems.RUNE_SAW_BLADE_COLLISION,
                ModItems.RUNE_SAW_BLADE_TIMER, ModItems.RUNE_SAW_BLADE_EXPIRE);

        saveRuneRecipe(output, ModItems.RUNE_TIME_STOP, Items.NETHER_STAR, Items.CLOCK, Items.AMETHYST_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_SUPERNOVA, Items.NETHER_STAR, Items.CRYING_OBSIDIAN, Items.END_CRYSTAL);
        saveRuneRecipe(output, ModItems.RUNE_SCARLET_WASTES, Items.NETHER_STAR, Items.WITHER_ROSE, Items.ROSE_BUSH);
        saveRuneRecipe(output, ModItems.RUNE_HEAVEN_GATE, Items.NETHER_STAR, Items.GOLD_BLOCK);
        saveRuneRecipe(output, ModItems.RUNE_LIGHTSABER, Items.DIAMOND_SWORD, Items.GLOWSTONE_DUST);
        saveProjectileVariants(output, ModItems.RUNE_LIGHTSABER, ModItems.RUNE_LIGHTSABER_COLLISION,
                ModItems.RUNE_LIGHTSABER_TIMER, ModItems.RUNE_LIGHTSABER_EXPIRE);
    }

    private void saveModifierRecipes(RecipeOutput output) {
        saveRuneRecipe(output, ModItems.RUNE_SPLIT_TWO, Items.QUARTZ);
        saveDerivedRuneRecipe(output, ModItems.RUNE_SPLIT_THREE, ModItems.RUNE_SPLIT_TWO.get(), Items.LAPIS_LAZULI);
        saveDerivedRuneRecipe(output, ModItems.RUNE_SPLIT_TEN, ModItems.RUNE_SPLIT_THREE.get(), Items.ECHO_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_TRIGGER_BURN, Items.FIRE_CHARGE);
        saveRuneRecipe(output, ModItems.RUNE_TRIGGER_HASTE, Items.BLAZE_POWDER);
        saveRuneRecipe(output, ModItems.RUNE_MANA_RESTORE, Items.LAPIS_LAZULI);
        saveRuneRecipe(output, ModItems.RUNE_COOLDOWN_REDUCE, Items.REDSTONE);
        saveRuneRecipe(output, ModItems.RUNE_HEAL_SELF, Items.GOLDEN_APPLE);
        saveRuneRecipe(output, ModItems.RUNE_CHARGE_REDUCE, Items.SUGAR);
        saveRuneRecipe(output, ModItems.RUNE_EXTRA_MANA, Items.LAPIS_BLOCK);
        saveRuneRecipe(output, ModItems.RUNE_PHASING, Items.CHORUS_FRUIT);
        saveRuneRecipe(output, ModItems.RUNE_NO_GRAVITY, Items.FEATHER);
        saveRuneRecipe(output, ModItems.RUNE_GRAVITY, Items.ANVIL);
        saveRuneRecipe(output, ModItems.RUNE_SHORT_HOMING, Items.ENDER_PEARL);
        saveRuneRecipe(output, ModItems.RUNE_ACCELERATE_HOMING, Items.BREEZE_ROD);
        saveDerivedRuneRecipe(output, ModItems.RUNE_BLINK_HOMING, ModItems.RUNE_HOMING.get(), Items.ECHO_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_PIERCING, Items.CROSSBOW);
        saveRuneRecipe(output, ModItems.RUNE_HARMLESS, Items.WHITE_WOOL);
        saveRuneRecipe(output, ModItems.RUNE_NO_BLAST, Items.OBSIDIAN);
        saveRuneRecipe(output, ModItems.RUNE_HOVER, Items.PHANTOM_MEMBRANE);
        saveRuneRecipe(output, ModItems.RUNE_TRUE_STRIKE, Items.SPECTRAL_ARROW);
        saveRuneRecipe(output, ModItems.RUNE_LIFETIME_EXTEND, Items.CLOCK);
        saveRuneRecipe(output, ModItems.RUNE_LIFETIME_REDUCE, Items.FERMENTED_SPIDER_EYE);
        saveRuneRecipe(output, ModItems.RUNE_ETERNAL, Items.TOTEM_OF_UNDYING);
        saveRuneRecipe(output, ModItems.RUNE_POTENT, Items.GLOWSTONE_DUST);
        saveRuneRecipe(output, ModItems.RUNE_PERSISTENT, Items.REDSTONE_BLOCK);
        saveRuneRecipe(output, ModItems.RUNE_PURIFY, Items.MILK_BUCKET);
        saveRuneRecipe(output, ModItems.RUNE_ILLUMINATE, Items.GLOW_INK_SAC);
        saveRuneRecipe(output, ModItems.RUNE_DELEGATE, Items.HOPPER);
        saveDerivedRuneRecipe(output, ModItems.RUNE_DELEGATE_2, ModItems.RUNE_DELEGATE.get(), Items.COPPER_INGOT);
        saveDerivedRuneRecipe(output, ModItems.RUNE_DELEGATE_3, ModItems.RUNE_DELEGATE_2.get(), Items.IRON_INGOT);
        saveDerivedRuneRecipe(output, ModItems.RUNE_DELEGATE_4, ModItems.RUNE_DELEGATE_3.get(), Items.GOLD_INGOT);
        saveDerivedRuneRecipe(output, ModItems.RUNE_DELEGATE_5, ModItems.RUNE_DELEGATE_4.get(), Items.DIAMOND);
        saveRuneRecipe(output, ModItems.RUNE_REFINE, Items.EXPERIENCE_BOTTLE);
        saveRuneRecipe(output, ModItems.RUNE_TELEPORT, Items.ENDER_EYE, Items.CHORUS_FRUIT);
        saveRuneRecipe(output, ModItems.RUNE_REPEL, Items.SHIELD);
        saveRuneRecipe(output, ModItems.RUNE_ORBIT_1, Items.COMPASS);
        saveDerivedRuneRecipe(output, ModItems.RUNE_ORBIT_2, ModItems.RUNE_ORBIT_1.get(), Items.AMETHYST_SHARD);
        saveDerivedRuneRecipe(output, ModItems.RUNE_ORBIT_3, ModItems.RUNE_ORBIT_2.get(), Items.ENDER_PEARL);
        saveDerivedRuneRecipe(output, ModItems.RUNE_ORBIT_4, ModItems.RUNE_ORBIT_3.get(), Items.ENDER_EYE);
        saveDerivedRuneRecipe(output, ModItems.RUNE_ORBIT_5, ModItems.RUNE_ORBIT_4.get(), Items.ECHO_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_MAGIC_EATER, Items.END_CRYSTAL);
        saveRuneRecipe(output, ModItems.RUNE_WORLD_HEART, Items.RECOVERY_COMPASS, Items.ECHO_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_LIGHTNING_RING, Items.LIGHTNING_ROD, Items.AMETHYST_SHARD);

        saveRuneRecipe(output, ModItems.RUNE_FARSIGHT_1, Items.SPYGLASS);
        saveDerivedRuneRecipe(output, ModItems.RUNE_FARSIGHT_2, ModItems.RUNE_FARSIGHT_1.get(), Items.AMETHYST_SHARD);
        saveDerivedRuneRecipe(output, ModItems.RUNE_FARSIGHT_3, ModItems.RUNE_FARSIGHT_2.get(), Items.ENDER_PEARL);
        saveDerivedRuneRecipe(output, ModItems.RUNE_FARSIGHT_4, ModItems.RUNE_FARSIGHT_3.get(), Items.ENDER_EYE);
        saveDerivedRuneRecipe(output, ModItems.RUNE_FARSIGHT_5, ModItems.RUNE_FARSIGHT_4.get(), Items.ECHO_SHARD);
        saveRuneRecipe(output, ModItems.RUNE_WIDE_PERCEPTION_1, Items.SCULK_SENSOR);
        saveDerivedRuneRecipe(output, ModItems.RUNE_WIDE_PERCEPTION_2, ModItems.RUNE_WIDE_PERCEPTION_1.get(), Items.AMETHYST_SHARD);
        saveDerivedRuneRecipe(output, ModItems.RUNE_WIDE_PERCEPTION_3, ModItems.RUNE_WIDE_PERCEPTION_2.get(), Items.ENDER_PEARL);
        saveDerivedRuneRecipe(output, ModItems.RUNE_WIDE_PERCEPTION_4, ModItems.RUNE_WIDE_PERCEPTION_3.get(), Items.ENDER_EYE);
        saveDerivedRuneRecipe(output, ModItems.RUNE_WIDE_PERCEPTION_5, ModItems.RUNE_WIDE_PERCEPTION_4.get(), Items.ECHO_SHARD);
    }

    private void saveStatusEffectRecipes(RecipeOutput output) {
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_WEAKNESS, Items.FERMENTED_SPIDER_EYE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_POISON, Items.SPIDER_EYE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_WITHER, Items.WITHER_ROSE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_GLOWING, Items.GLOW_INK_SAC);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_BLINDNESS, Items.INK_SAC);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_NIGHT_VISION, Items.GOLDEN_CARROT);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_JUMP, Items.RABBIT_FOOT);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_SPEED, Items.SUGAR);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_SLOWNESS, Items.PACKED_ICE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_WATER_BREATHING, Items.PUFFERFISH);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_HEAL, Items.GLISTERING_MELON_SLICE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_HARM, Items.POISONOUS_POTATO);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_REGENERATION, Items.GHAST_TEAR);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_STRENGTH, Items.BLAZE_POWDER);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_SLOW_FALLING, Items.PHANTOM_MEMBRANE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_LUCK, Items.EMERALD);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_CONDUIT_POWER, Items.PRISMARINE_CRYSTALS);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_DOLPHINS_GRACE, Items.HEART_OF_THE_SEA);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_UNLUCK, Items.ROTTEN_FLESH);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_BAD_OMEN, Items.OMINOUS_BOTTLE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_HERO_OF_THE_VILLAGE, Items.EMERALD_BLOCK);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_DARKNESS, Items.SCULK);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_RESISTANCE, Items.TURTLE_SCUTE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_NAUSEA, Items.SUSPICIOUS_STEW);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_INVISIBILITY, Items.FERMENTED_SPIDER_EYE, Items.GLASS);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_HUNGER, Items.ROTTEN_FLESH, Items.SPIDER_EYE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_HEALTH_BOOST, Items.GOLDEN_APPLE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_ABSORPTION, Items.ENCHANTED_GOLDEN_APPLE);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_SATURATION, Items.COOKED_BEEF);
        saveRuneRecipe(output, ModItems.RUNE_EFFECT_LEVITATION, Items.SHULKER_SHELL);
    }

    private void saveMulticastAndSpecialRecipes(RecipeOutput output) {
        saveRuneRecipe(output, ModItems.RUNE_CAST_DOUBLE, Items.QUARTZ);
        saveDerivedRuneRecipe(output, ModItems.RUNE_CAST_TRIPLE, ModItems.RUNE_CAST_DOUBLE.get(), Items.LAPIS_LAZULI);
        saveDerivedRuneRecipe(output, ModItems.RUNE_CAST_QUAD, ModItems.RUNE_CAST_TRIPLE.get(), Items.REDSTONE_BLOCK, Items.QUARTZ_BLOCK);
        saveDerivedRuneRecipe(output, ModItems.RUNE_CAST_OCTAL, ModItems.RUNE_CAST_QUAD.get(), Items.DIAMOND, Items.BLAZE_ROD);
        saveDerivedRuneRecipe(output, ModItems.RUNE_CAST_EXHAUST, ModItems.RUNE_CAST_OCTAL.get(), Items.NETHER_STAR);
        saveRuneRecipe(output, ModItems.RUNE_SPELL_COPY, Items.WRITABLE_BOOK, Items.AMETHYST_SHARD, Items.QUARTZ);
        saveRuneRecipe(output, ModItems.RUNE_ALPHA, Items.END_CRYSTAL);
        saveRuneRecipe(output, ModItems.RUNE_SELF_ISOLATION, Items.OBSIDIAN, Items.SHIELD);
        saveRuneRecipe(output, ModItems.RUNE_SELF_PROTECTION, Items.SHIELD, Items.GOLDEN_APPLE);

        List<DeferredItem<Item>> digits = List.of(
                ModItems.RUNE_DIGIT_1, ModItems.RUNE_DIGIT_2, ModItems.RUNE_DIGIT_3, ModItems.RUNE_DIGIT_4,
                ModItems.RUNE_DIGIT_5, ModItems.RUNE_DIGIT_6, ModItems.RUNE_DIGIT_7, ModItems.RUNE_DIGIT_8,
                ModItems.RUNE_DIGIT_9, ModItems.RUNE_DIGIT_10
        );
        ItemLike[] dyes = {
                Items.WHITE_DYE, Items.ORANGE_DYE, Items.MAGENTA_DYE, Items.LIGHT_BLUE_DYE, Items.YELLOW_DYE,
                Items.LIME_DYE, Items.PINK_DYE, Items.GRAY_DYE, Items.CYAN_DYE, Items.PURPLE_DYE
        };
        for (int index = 0; index < digits.size(); index++) {
            saveRuneRecipe(output, digits.get(index), Items.PAPER, dyes[index]);
        }
    }

    private void saveToolRuneRecipes(RecipeOutput output) {
        int index = 0;
        for (ToolRuneItem.ToolKind kind : ToolRuneItem.ToolKind.values()) {
            for (ToolRuneItem.ToolTier tier : ToolRuneItem.ToolTier.values()) {
                saveRuneRecipe(output, ModItems.TOOL_RUNES.get(index++), toolItem(kind, tier));
            }
        }
    }

    private void saveSummonRecipes(RecipeOutput output) {
        for (int index = 0; index < ModItems.SPAWN_RUNE_DEFS.size(); index++) {
            String entity = ModItems.SPAWN_RUNE_DEFS.get(index).entityKey();
            if (!ModItems.isAvailableSpawnRune(entity)) continue;
            ItemLike catalyst = switch (entity) {
                case "blaze" -> Items.BLAZE_ROD;
                case "bogged" -> Items.BROWN_MUSHROOM;
                case "breeze" -> Items.BREEZE_ROD;
                case "creeper" -> Items.GUNPOWDER;
                case "elder_guardian" -> Items.WET_SPONGE;
                case "endermite" -> Items.ENDER_EYE;
                case "ghast" -> Items.GHAST_TEAR;
                case "guardian" -> Items.PRISMARINE_SHARD;
                case "evoker" -> Items.TOTEM_OF_UNDYING;
                case "hoglin" -> Items.CRIMSON_FUNGUS;
                case "husk" -> Items.SANDSTONE;
                case "magma_cube" -> Items.MAGMA_CREAM;
                case "zoglin" -> Items.CRYING_OBSIDIAN;
                case "phantom" -> Items.PHANTOM_MEMBRANE;
                case "piglin_brute" -> Items.GOLD_BLOCK;
                case "shulker" -> Items.SHULKER_SHELL;
                case "silverfish" -> Items.CRACKED_STONE_BRICKS;
                case "skeleton" -> Items.BONE;
                case "pillager" -> Items.CROSSBOW;
                case "ravager" -> Items.SADDLE;
                case "slime" -> Items.SLIME_BALL;
                case "stray" -> Items.PACKED_ICE;
                case "vex" -> Items.AMETHYST_BLOCK;
                case "warden" -> Items.SCULK_CATALYST;
                case "witch" -> Items.GLOWSTONE_DUST;
                case "wither_skeleton" -> Items.WITHER_SKELETON_SKULL;
                case "vindicator" -> Items.IRON_AXE;
                case "zombified_piglin" -> Items.GOLD_NUGGET;
                case "zombie" -> Items.ROTTEN_FLESH;
                case "zombie_villager" -> Items.GOLDEN_APPLE;
                case "allay" -> Items.NOTE_BLOCK;
                case "armor_stand" -> Items.ARMOR_STAND;
                case "armadillo" -> Items.ARMADILLO_SCUTE;
                case "bat" -> Items.POINTED_DRIPSTONE;
                case "camel" -> Items.CACTUS;
                case "chicken" -> Items.EGG;
                case "cod" -> Items.COD;
                case "donkey" -> Items.CHEST;
                case "glow_squid" -> Items.GLOW_INK_SAC;
                case "horse" -> Items.LEATHER_HORSE_ARMOR;
                case "mooshroom" -> Items.RED_MUSHROOM;
                case "mule" -> Items.HAY_BLOCK;
                case "parrot" -> Items.COCOA_BEANS;
                case "pig" -> Items.CARROT;
                case "rabbit" -> Items.RABBIT_HIDE;
                case "salmon" -> Items.SALMON;
                case "sheep" -> Items.WHITE_WOOL;
                case "skeleton_horse" -> Items.BONE_BLOCK;
                case "sniffer" -> Items.TORCHFLOWER_SEEDS;
                case "squid" -> Items.INK_SAC;
                case "strider" -> Items.WARPED_FUNGUS;
                case "tadpole" -> Items.TADPOLE_BUCKET;
                case "tropical_fish" -> Items.TROPICAL_FISH;
                case "turtle" -> Items.TURTLE_SCUTE;
                case "wandering_trader" -> Items.BLUE_DYE;
                case "zombie_horse" -> Items.GOLDEN_CARROT;
                case "goat" -> Items.GOAT_HORN;
                case "pufferfish" -> Items.PUFFERFISH;
                case "villager" -> Items.EMERALD;
                case "axolotl" -> Items.AXOLOTL_BUCKET;
                case "cat" -> Items.STRING;
                case "frog" -> Items.OCHRE_FROGLIGHT;
                case "ocelot" -> Items.JUNGLE_SAPLING;
                case "snow_golem" -> Items.CARVED_PUMPKIN;
                case "bee" -> Items.HONEYCOMB;
                case "dolphin" -> Items.NAUTILUS_SHELL;
                case "fox" -> Items.SWEET_BERRIES;
                case "iron_golem" -> Items.IRON_BLOCK;
                case "llama" -> Items.LEAD;
                case "panda" -> Items.BAMBOO;
                case "polar_bear" -> Items.SNOW_BLOCK;
                case "trader_llama" -> Items.BLUE_CARPET;
                case "wolf" -> Items.WOLF_ARMOR;
                case "cave_spider" -> Items.COBWEB;
                case "drowned" -> Items.COPPER_INGOT;
                case "enderman" -> Items.ENDER_PEARL;
                case "piglin" -> Items.GOLD_INGOT;
                case "spider" -> Items.SPIDER_EYE;
                case "ender_dragon" -> Items.DRAGON_BREATH;
                case "wither" -> Items.NETHER_STAR;
                default -> throw new IllegalArgumentException("Missing survival material for " + entity);
            };
            ShapelessRecipeBuilder recipe = ShapelessRecipeBuilder.shapeless(
                            RecipeCategory.MISC, ModItems.SPAWN_RUNES.get(index).get(), 2)
                    .requires(ModItems.SPELL_RUNE.get()).requires(catalyst);
            if (entity.equals("ender_dragon")) recipe.requires(Items.END_CRYSTAL);
            if (entity.equals("wither")) recipe.requires(Items.SOUL_SAND);
            recipe.unlockedBy("has_summon_material", has(catalyst)).save(output);
        }
    }

    private void saveProjectileVariants(RecipeOutput output, DeferredItem<Item> base,
                                        DeferredItem<Item> collision, DeferredItem<Item> timer,
                                        DeferredItem<Item> expire) {
        saveDerivedRuneRecipe(output, collision, base.get(), Items.FLINT);
        saveDerivedRuneRecipe(output, timer, base.get(), Items.CLOCK);
        ItemLike catalyst = base == ModItems.RUNE_FIREBALL || base == ModItems.RUNE_TNT || base == ModItems.RUNE_LIGHTSABER
                ? Items.ECHO_SHARD : Items.SCULK;
        saveDerivedRuneRecipe(output, expire, base.get(), catalyst);
    }

    private void saveRuneRecipe(RecipeOutput output, DeferredItem<Item> result, ItemLike... catalysts) {
        ShapelessRecipeBuilder builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, result.get())
                .requires(ModItems.SPELL_RUNE.get());
        for (ItemLike catalyst : catalysts) {
            builder.requires(catalyst);
        }
        builder.unlockedBy("has_catalyst", has(catalysts[catalysts.length - 1])).save(output);
    }

    private void saveDerivedRuneRecipe(RecipeOutput output, DeferredItem<Item> result,
                                       ItemLike previousRune, ItemLike... catalysts) {
        ShapelessRecipeBuilder builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, result.get())
                .requires(previousRune);
        for (ItemLike catalyst : catalysts) {
            builder.requires(catalyst);
        }
        builder.unlockedBy("has_previous_rune", has(previousRune)).save(output);
    }

    private ItemLike toolItem(ToolRuneItem.ToolKind kind, ToolRuneItem.ToolTier tier) {
        return switch (kind) {
            case PICKAXE -> switch (tier) {
                case WOOD -> Items.WOODEN_PICKAXE;
                case STONE -> Items.STONE_PICKAXE;
                case IRON -> Items.IRON_PICKAXE;
                case GOLD -> Items.GOLDEN_PICKAXE;
                case DIAMOND -> Items.DIAMOND_PICKAXE;
                case NETHERITE -> Items.NETHERITE_PICKAXE;
            };
            case AXE -> switch (tier) {
                case WOOD -> Items.WOODEN_AXE;
                case STONE -> Items.STONE_AXE;
                case IRON -> Items.IRON_AXE;
                case GOLD -> Items.GOLDEN_AXE;
                case DIAMOND -> Items.DIAMOND_AXE;
                case NETHERITE -> Items.NETHERITE_AXE;
            };
            case SHOVEL -> switch (tier) {
                case WOOD -> Items.WOODEN_SHOVEL;
                case STONE -> Items.STONE_SHOVEL;
                case IRON -> Items.IRON_SHOVEL;
                case GOLD -> Items.GOLDEN_SHOVEL;
                case DIAMOND -> Items.DIAMOND_SHOVEL;
                case NETHERITE -> Items.NETHERITE_SHOVEL;
            };
            case HOE -> switch (tier) {
                case WOOD -> Items.WOODEN_HOE;
                case STONE -> Items.STONE_HOE;
                case IRON -> Items.IRON_HOE;
                case GOLD -> Items.GOLDEN_HOE;
                case DIAMOND -> Items.DIAMOND_HOE;
                case NETHERITE -> Items.NETHERITE_HOE;
            };
            case SWORD -> switch (tier) {
                case WOOD -> Items.WOODEN_SWORD;
                case STONE -> Items.STONE_SWORD;
                case IRON -> Items.IRON_SWORD;
                case GOLD -> Items.GOLDEN_SWORD;
                case DIAMOND -> Items.DIAMOND_SWORD;
                case NETHERITE -> Items.NETHERITE_SWORD;
            };
        };
    }

    private void saveStaffUpgradeRecipe(RecipeOutput output, String id, DeferredItem<Item> base,
                                        ItemLike catalyst, DeferredItem<Item> result, int requiredUpgrades) {
        var recipe = new StaffUpgradeRecipe(
                Ingredient.of(ModItems.SLOT_UPGRADE.get()), Ingredient.of(base.get()), Ingredient.of(catalyst),
                Optional.ofNullable(result).map(item -> new ItemStack(item.get())), requiredUpgrades);
        output.accept(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, id), recipe, null);
    }
}
