package com.hkin.programmable_staff.item;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProgrammableStaff.MODID);

    public static final DeferredItem<Item> APPRENTICE_STAFF = ITEMS.register("apprentice_staff_v2",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(250)
                    .rarity(Rarity.UNCOMMON),
                    new StaffItem.StaffStats(100, 2, 5, 4, 250, 1, 0.80D, false,
                            "tooltip.programmable_staff.staff_role.apprentice")));

    public static final DeferredItem<Item> SORCERER_STAFF = ITEMS.register("sorcerer_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(350)
                    .rarity(Rarity.UNCOMMON),
                    new StaffItem.StaffStats(200, 5, 5, 6, 350, 2, 1.00D, false,
                            "tooltip.programmable_staff.staff_role.sorcerer")));

    public static final DeferredItem<Item> EXPERT_STAFF = ITEMS.register("expert_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(500)
                    .rarity(Rarity.RARE),
                    new StaffItem.StaffStats(400, 10, 4, 8, 500, 3, 1.20D, false,
                            "tooltip.programmable_staff.staff_role.expert")));

    public static final DeferredItem<Item> MASTER_STAFF = ITEMS.register("master_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(800)
                    .rarity(Rarity.EPIC),
                    new StaffItem.StaffStats(800, 20, 3, 10, 800, 4, 1.40D, false,
                            "tooltip.programmable_staff.staff_role.master")));

    public static final List<DeferredItem<Item>> NUMBERED_STAFFS = registerNumberedStaffs();

    public static final DeferredItem<Item> GALE_STAFF = ITEMS.register("gale_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(320)
                    .rarity(Rarity.UNCOMMON),
                    new StaffItem.StaffStats(160, 18, 1, 5, 320, 1, 1.80D, false,
                            "tooltip.programmable_staff.staff_role.gale")));

    public static final DeferredItem<Item> WEAVER_STAFF = ITEMS.register("weaver_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(480)
                    .rarity(Rarity.RARE),
                    new StaffItem.StaffStats(360, 8, 4, 12, 480, 2, 0.85D, false,
                            "tooltip.programmable_staff.staff_role.weaver")));

    public static final DeferredItem<Item> SIEGE_STAFF = ITEMS.register("siege_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(650)
                    .rarity(Rarity.RARE),
                    new StaffItem.StaffStats(900, 3, 8, 8, 650, 6, 0.60D, false,
                            "tooltip.programmable_staff.staff_role.siege")));

    public static final DeferredItem<Item> CONDUIT_STAFF = ITEMS.register("conduit_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(500)
                    .rarity(Rarity.RARE),
                    new StaffItem.StaffStats(300, 30, 3, 8, 500, 2, 1.35D, false,
                            "tooltip.programmable_staff.staff_role.conduit")));

    public static final DeferredItem<Item> CHAOS_STAFF = ITEMS.register("chaos_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(550)
                    .rarity(Rarity.EPIC),
                    new StaffItem.StaffStats(650, 12, 3, 14, 550, 4, 1.10D, true,
                            "tooltip.programmable_staff.staff_role.chaos")));

    public static final DeferredItem<Item> TEST_STAFF = ITEMS.register("test_staff",
            () -> new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(9999)
                    .rarity(Rarity.EPIC),
                    new StaffItem.StaffStats(1_000_000, 1_000_000, 0, 64, 9999, 64, 10.00D, false,
                            "tooltip.programmable_staff.staff_role.test")));

    public static final DeferredItem<Item> SLOT_UPGRADE = ITEMS.register("slot_upgrade_component",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.programmable_staff.slot_template_purpose"));
                }
            });

    public static final DeferredItem<Item> SPELL_RUNE = spell("spell_rune_v2", "spark", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SPARK_COLLISION = spell("rune_spark_collision", "spark_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SPARK_TIMER = spell("rune_spark_timer", "spark_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SPARK_EXPIRE = spell("rune_spark_expire", "spark_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_FIREBALL = spell("rune_fireball", "fireball", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_FIREBALL_COLLISION = spell("rune_fireball_collision", "fireball_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_FIREBALL_TIMER = spell("rune_fireball_timer", "fireball_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_FIREBALL_EXPIRE = spell("rune_fireball_expire", "fireball_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_ARROW = spell("rune_arrow", "arrow", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ARROW_COLLISION = spell("rune_arrow_collision", "arrow_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ARROW_TIMER = spell("rune_arrow_timer", "arrow_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ARROW_EXPIRE = spell("rune_arrow_expire", "arrow_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_TNT = spell("rune_tnt", "tnt", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_TNT_COLLISION = spell("rune_tnt_collision", "tnt_collision", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_TNT_TIMER = spell("rune_tnt_timer", "tnt_timer", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_TNT_EXPIRE = spell("rune_tnt_expire", "tnt_expire", Rarity.RARE);

    public static final DeferredItem<Item> RUNE_MAGIC_ARROW = spell("rune_magic_arrow", "magic_arrow", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_ARROW_COLLISION = spell("rune_magic_arrow_collision", "magic_arrow_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_ARROW_TIMER = spell("rune_magic_arrow_timer", "magic_arrow_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_ARROW_EXPIRE = spell("rune_magic_arrow_expire", "magic_arrow_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_MAGIC_BOLT = spell("rune_magic_bolt", "magic_bolt", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_BOLT_COLLISION = spell("rune_magic_bolt_collision", "magic_bolt_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_BOLT_TIMER = spell("rune_magic_bolt_timer", "magic_bolt_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_MAGIC_BOLT_EXPIRE = spell("rune_magic_bolt_expire", "magic_bolt_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_SAW_BLADE = spell("rune_saw_blade", "saw_blade", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SAW_BLADE_COLLISION = spell("rune_saw_blade_collision", "saw_blade_collision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SAW_BLADE_TIMER = spell("rune_saw_blade_timer", "saw_blade_timer", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SAW_BLADE_EXPIRE = spell("rune_saw_blade_expire", "saw_blade_expire", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_TIME_STOP = spell("rune_time_stop", "time_stop", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_SUPERNOVA = spell("rune_supernova", "supernova", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_SCARLET_WASTES = spell("rune_scarlet_wastes", "scarlet_wastes", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_HEAVEN_GATE = spell("rune_heaven_gate", "heaven_gate", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_LIGHTSABER = spell("rune_lightsaber", "lightsaber", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_LIGHTSABER_COLLISION = spell("rune_lightsaber_collision", "lightsaber_collision", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_LIGHTSABER_TIMER = spell("rune_lightsaber_timer", "lightsaber_timer", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_LIGHTSABER_EXPIRE = spell("rune_lightsaber_expire", "lightsaber_expire", Rarity.RARE);

    public static final DeferredItem<Item> RUNE_DAMAGE_BOOST = ITEMS.register("rune_damage_boost",
            () -> new ModifierRuneItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON), "damage_boost"));

    public static final DeferredItem<Item> RUNE_EFFECT_AMP = ITEMS.register("rune_effect_amp",
            () -> new ModifierRuneItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON), "effect_amp"));

    public static final DeferredItem<Item> RUNE_HOMING = ITEMS.register("rune_homing",
            () -> new ModifierRuneItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.RARE), "homing"));

    public static final DeferredItem<Item> RUNE_SPEED_BOOST = ITEMS.register("rune_speed_boost",
            () -> new ModifierRuneItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON), "speed_boost"));

    public static final DeferredItem<Item> RUNE_SPEED_REDUCE = ITEMS.register("rune_speed_reduce",
            () -> new ModifierRuneItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON), "speed_reduce"));

    public static final DeferredItem<Item> RUNE_SPLIT_TWO = ITEMS.register("rune_split_two",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "split_two"));

    public static final DeferredItem<Item> RUNE_SPLIT_THREE = ITEMS.register("rune_split_three",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "split_three"));

    public static final DeferredItem<Item> RUNE_SPLIT_TEN = ITEMS.register("rune_split_ten",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE), "split_ten"));

    public static final DeferredItem<Item> RUNE_TRIGGER_BURN = ITEMS.register("rune_trigger_burn",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "trigger_burn"));

    public static final DeferredItem<Item> RUNE_TRIGGER_HASTE = ITEMS.register("rune_trigger_haste",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "trigger_haste"));

    public static final DeferredItem<Item> RUNE_MANA_RESTORE = ITEMS.register("rune_mana_restore",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "mana_restore"));

    public static final DeferredItem<Item> RUNE_COOLDOWN_REDUCE = ITEMS.register("rune_cooldown_reduce",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "cooldown_reduce"));

    public static final DeferredItem<Item> RUNE_HEAL_SELF = ITEMS.register("rune_heal_self",
            () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "heal_self"));

    public static final DeferredItem<Item> RUNE_CHARGE_REDUCE = modifier("rune_charge_reduce", "charge_reduce", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EXTRA_MANA = modifier("rune_extra_mana", "extra_mana", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_PHASING = modifier("rune_phasing", "phasing", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_NO_GRAVITY = modifier("rune_no_gravity", "no_gravity", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_GRAVITY = modifier("rune_gravity", "gravity", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_SHORT_HOMING = modifier("rune_short_homing", "short_homing", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_ACCELERATE_HOMING = modifier("rune_accelerate_homing", "accelerate_homing", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_BLINK_HOMING = modifier("rune_blink_homing", "blink_homing", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_PIERCING = modifier("rune_piercing", "piercing", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_HARMLESS = modifier("rune_harmless", "harmless", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_NO_BLAST = modifier("rune_no_blast", "no_blast", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_HOVER = modifier("rune_hover", "hover", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_TRUE_STRIKE = modifier("rune_true_strike", "true_strike", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_LIFETIME_EXTEND = modifier("rune_lifetime_extend", "lifetime_extend", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_LIFETIME_REDUCE = modifier("rune_lifetime_reduce", "lifetime_reduce", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ETERNAL = modifier("rune_eternal", "eternal", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_POTENT = modifier("rune_potent", "potent", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_PERSISTENT = modifier("rune_persistent", "persistent", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_PURIFY = modifier("rune_purify", "purify", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ILLUMINATE = modifier("rune_illuminate", "illuminate", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_DELEGATE = modifier("rune_delegate", "delegate", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_DELEGATE_2 = modifier("rune_delegate_2", "delegate_2", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_DELEGATE_3 = modifier("rune_delegate_3", "delegate_3", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_DELEGATE_4 = modifier("rune_delegate_4", "delegate_4", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_DELEGATE_5 = modifier("rune_delegate_5", "delegate_5", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_REFINE = modifier("rune_refine", "refine", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_TELEPORT = modifier("rune_teleport", "teleport", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_REPEL = modifier("rune_repel", "repel", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ORBIT_1 = modifier("rune_orbit_1", "orbit_1", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ORBIT_2 = modifier("rune_orbit_2", "orbit_2", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ORBIT_3 = modifier("rune_orbit_3", "orbit_3", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ORBIT_4 = modifier("rune_orbit_4", "orbit_4", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_ORBIT = modifier("rune_orbit", "orbit", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_ORBIT_5 = modifier("rune_orbit_5", "orbit_5", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_MAGIC_EATER = modifier("rune_magic_eater", "magic_eater", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_WORLD_HEART = modifier("rune_world_heart", "world_heart", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_LIGHTNING_RING = modifier("rune_lightning_ring", "lightning_ring", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_FARSIGHT_1 = modifier("rune_farsight_1", "farsight_1", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_FARSIGHT_2 = modifier("rune_farsight_2", "farsight_2", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_FARSIGHT_3 = modifier("rune_farsight_3", "farsight_3", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_FARSIGHT_4 = modifier("rune_farsight_4", "farsight_4", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_FARSIGHT_5 = modifier("rune_farsight_5", "farsight_5", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_1 = modifier("rune_wide_perception_1", "wide_perception_1", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_2 = modifier("rune_wide_perception_2", "wide_perception_2", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_3 = modifier("rune_wide_perception_3", "wide_perception_3", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_4 = modifier("rune_wide_perception_4", "wide_perception_4", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_5 = modifier("rune_wide_perception_5", "wide_perception_5", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_EFFECT_WEAKNESS = modifier("rune_effect_weakness", "effect_weakness", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_POISON = modifier("rune_effect_poison", "effect_poison", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_WITHER = modifier("rune_effect_wither", "effect_wither", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_GLOWING = modifier("rune_effect_glowing", "effect_glowing", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_BLINDNESS = modifier("rune_effect_blindness", "effect_blindness", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_NIGHT_VISION = modifier("rune_effect_night_vision", "effect_night_vision", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_JUMP = modifier("rune_effect_jump", "effect_jump", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_SPEED = modifier("rune_effect_speed", "effect_speed", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_SLOWNESS = modifier("rune_effect_slowness", "effect_slowness", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_WATER_BREATHING = modifier("rune_effect_water_breathing", "effect_water_breathing", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_HEAL = modifier("rune_effect_heal", "effect_heal", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_HARM = modifier("rune_effect_harm", "effect_harm", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_REGENERATION = modifier("rune_effect_regeneration", "effect_regeneration", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_STRENGTH = modifier("rune_effect_strength", "effect_strength", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_SLOW_FALLING = modifier("rune_effect_slow_falling", "effect_slow_falling", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_LUCK = modifier("rune_effect_luck", "effect_luck", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_CONDUIT_POWER = modifier("rune_effect_conduit_power", "effect_conduit_power", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_DOLPHINS_GRACE = modifier("rune_effect_dolphins_grace", "effect_dolphins_grace", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_UNLUCK = modifier("rune_effect_unluck", "effect_unluck", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_BAD_OMEN = modifier("rune_effect_bad_omen", "effect_bad_omen", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_HERO_OF_THE_VILLAGE = modifier("rune_effect_hero_of_the_village", "effect_hero_of_the_village", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_DARKNESS = modifier("rune_effect_darkness", "effect_darkness", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_RESISTANCE = modifier("rune_effect_resistance", "effect_resistance", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_NAUSEA = modifier("rune_effect_nausea", "effect_nausea", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_INVISIBILITY = modifier("rune_effect_invisibility", "effect_invisibility", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_HUNGER = modifier("rune_effect_hunger", "effect_hunger", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_EFFECT_HEALTH_BOOST = modifier("rune_effect_health_boost", "effect_health_boost", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_ABSORPTION = modifier("rune_effect_absorption", "effect_absorption", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_SATURATION = modifier("rune_effect_saturation", "effect_saturation", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_EFFECT_LEVITATION = modifier("rune_effect_levitation", "effect_levitation", Rarity.RARE);

    public static final DeferredItem<Item> RUNE_CAST_DOUBLE = modifier("rune_cast_double", "cast_double", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_CAST_TRIPLE = modifier("rune_cast_triple", "cast_triple", Rarity.UNCOMMON);
    public static final DeferredItem<Item> RUNE_CAST_QUAD = modifier("rune_cast_quad", "cast_quad", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_CAST_OCTAL = modifier("rune_cast_octal", "cast_octal", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_CAST_EXHAUST = modifier("rune_cast_exhaust", "cast_exhaust", Rarity.EPIC);
    public static final DeferredItem<Item> RUNE_SPELL_COPY = modifier("rune_spell_copy", "spell_copy", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_ALPHA = modifier("rune_alpha", "alpha", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_SELF_ISOLATION = modifier("rune_self_isolation", "self_isolation", Rarity.RARE);
    public static final DeferredItem<Item> RUNE_SELF_PROTECTION = modifier("rune_self_protection", "self_protection", Rarity.UNCOMMON);

    public static final DeferredItem<Item> RUNE_DIGIT_1 = digit("rune_digit_1", 1);
    public static final DeferredItem<Item> RUNE_DIGIT_2 = digit("rune_digit_2", 2);
    public static final DeferredItem<Item> RUNE_DIGIT_3 = digit("rune_digit_3", 3);
    public static final DeferredItem<Item> RUNE_DIGIT_4 = digit("rune_digit_4", 4);
    public static final DeferredItem<Item> RUNE_DIGIT_5 = digit("rune_digit_5", 5);
    public static final DeferredItem<Item> RUNE_DIGIT_6 = digit("rune_digit_6", 6);
    public static final DeferredItem<Item> RUNE_DIGIT_7 = digit("rune_digit_7", 7);
    public static final DeferredItem<Item> RUNE_DIGIT_8 = digit("rune_digit_8", 8);
    public static final DeferredItem<Item> RUNE_DIGIT_9 = digit("rune_digit_9", 9);
    public static final DeferredItem<Item> RUNE_DIGIT_10 = digit("rune_digit_10", 10);
    public static final List<DeferredItem<Item>> TOOL_RUNES = registerToolRunes();
    public static final List<SpawnRuneDef> SPAWN_RUNE_DEFS = List.of(
            "blaze", "bogged", "breeze", "creeper", "elder_guardian",
            "endermite", "ghast", "guardian", "evoker", "hoglin",
            "husk", "magma_cube", "zoglin", "phantom", "piglin_brute",
            "shulker", "silverfish", "skeleton", "pillager", "ravager",
            "slime", "stray", "vex", "warden", "witch",
            "wither_skeleton", "vindicator", "zombified_piglin", "zombie", "zombie_villager",
            "allay", "armor_stand", "armadillo", "bat", "camel",
            "chicken", "cod", "donkey", "glow_squid", "horse",
            "mooshroom", "mule", "parrot", "pig", "rabbit",
            "salmon", "sheep", "skeleton_horse", "sniffer", "squid",
            "strider", "tadpole", "tropical_fish", "turtle", "wandering_trader",
            "zombie_horse", "goat", "pufferfish", "villager", "axolotl",
            "cat", "frog", "ocelot", "snow_golem", "bee",
            "dolphin", "fox", "iron_golem", "llama", "panda",
            "polar_bear", "trader_llama", "wolf", "cave_spider", "drowned",
            "enderman", "piglin", "spider", "ender_dragon", "wither",
            "happy_ghast", "copper_golem", "nautilus", "zombie_nautilus", "creaking"
    ).stream().map(SpawnRuneDef::new).toList();
    public static final List<DeferredItem<Item>> SPAWN_RUNES = registerSpawnRunes();
    private static final Set<String> UNAVAILABLE_1_21_1_SPAWN_ENTITY_KEYS = Set.of(
            "happy_ghast", "copper_golem", "nautilus", "zombie_nautilus", "creaking"
    );

    private static DeferredItem<Item> digit(String name, int value) {
        return ITEMS.register(name, () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), "digit_" + value));
    }

    private static DeferredItem<Item> spell(String name, String runeType, Rarity rarity) {
        return ITEMS.register(name, () -> new SpellRuneItem(new Item.Properties().stacksTo(16).rarity(rarity), runeType));
    }

    private static DeferredItem<Item> modifier(String name, String modifierType, Rarity rarity) {
        return ITEMS.register(name, () -> new ModifierRuneItem(new Item.Properties().stacksTo(16).rarity(rarity), modifierType));
    }

    private static List<DeferredItem<Item>> registerToolRunes() {
        List<DeferredItem<Item>> runes = new ArrayList<>();
        for (ToolRuneItem.ToolKind kind : ToolRuneItem.ToolKind.values()) {
            for (ToolRuneItem.ToolTier tier : ToolRuneItem.ToolTier.values()) {
                String name = "rune_tool_" + kind.id() + "_" + tier.id();
                runes.add(ITEMS.register(name, () -> new ToolRuneItem(
                        new Item.Properties().stacksTo(16).rarity(tier.rarity()), kind, tier)));
            }
        }
        return List.copyOf(runes);
    }

    public static final List<DeferredItem<Item>> BASE_CREATIVE_ITEMS = List.of(
            APPRENTICE_STAFF, SORCERER_STAFF, EXPERT_STAFF, MASTER_STAFF,
            SLOT_UPGRADE,
            SPELL_RUNE, RUNE_SPARK_COLLISION, RUNE_SPARK_TIMER, RUNE_SPARK_EXPIRE,
            RUNE_FIREBALL, RUNE_FIREBALL_COLLISION, RUNE_FIREBALL_TIMER, RUNE_FIREBALL_EXPIRE,
            RUNE_ARROW, RUNE_ARROW_COLLISION, RUNE_ARROW_TIMER, RUNE_ARROW_EXPIRE,
            RUNE_TNT, RUNE_TNT_COLLISION, RUNE_TNT_TIMER, RUNE_TNT_EXPIRE,
            RUNE_MAGIC_ARROW, RUNE_MAGIC_ARROW_COLLISION, RUNE_MAGIC_ARROW_TIMER, RUNE_MAGIC_ARROW_EXPIRE,
            RUNE_MAGIC_BOLT, RUNE_MAGIC_BOLT_COLLISION, RUNE_MAGIC_BOLT_TIMER, RUNE_MAGIC_BOLT_EXPIRE,
            RUNE_SAW_BLADE, RUNE_SAW_BLADE_COLLISION, RUNE_SAW_BLADE_TIMER, RUNE_SAW_BLADE_EXPIRE,
            RUNE_HEAVEN_GATE, RUNE_SCARLET_WASTES, RUNE_SUPERNOVA, RUNE_TIME_STOP,
            RUNE_LIGHTSABER, RUNE_LIGHTSABER_COLLISION, RUNE_LIGHTSABER_TIMER, RUNE_LIGHTSABER_EXPIRE,
            RUNE_DAMAGE_BOOST, RUNE_HOMING, RUNE_SPEED_BOOST, RUNE_SPEED_REDUCE,
            RUNE_SPLIT_TWO, RUNE_SPLIT_THREE, RUNE_SPLIT_TEN,
            RUNE_TRIGGER_BURN, RUNE_TRIGGER_HASTE,
            RUNE_MANA_RESTORE, RUNE_COOLDOWN_REDUCE, RUNE_HEAL_SELF,
            RUNE_CHARGE_REDUCE, RUNE_EXTRA_MANA, RUNE_PHASING, RUNE_NO_GRAVITY, RUNE_GRAVITY,
            RUNE_SHORT_HOMING, RUNE_ACCELERATE_HOMING, RUNE_BLINK_HOMING, RUNE_PIERCING,
            RUNE_HARMLESS, RUNE_NO_BLAST, RUNE_HOVER, RUNE_TRUE_STRIKE,
            RUNE_LIFETIME_EXTEND, RUNE_LIFETIME_REDUCE, RUNE_ETERNAL, RUNE_POTENT, RUNE_PERSISTENT,
            RUNE_PURIFY, RUNE_ILLUMINATE, RUNE_DELEGATE, RUNE_DELEGATE_2, RUNE_DELEGATE_3,
            RUNE_DELEGATE_4, RUNE_DELEGATE_5, RUNE_REFINE, RUNE_TELEPORT, RUNE_REPEL,
            RUNE_ORBIT_1, RUNE_ORBIT_2, RUNE_ORBIT_3, RUNE_ORBIT_4, RUNE_ORBIT_5,
            RUNE_MAGIC_EATER, RUNE_WORLD_HEART, RUNE_LIGHTNING_RING,
            RUNE_FARSIGHT_1, RUNE_FARSIGHT_2, RUNE_FARSIGHT_3, RUNE_FARSIGHT_4, RUNE_FARSIGHT_5,
            RUNE_WIDE_PERCEPTION_1, RUNE_WIDE_PERCEPTION_2, RUNE_WIDE_PERCEPTION_3,
            RUNE_WIDE_PERCEPTION_4, RUNE_WIDE_PERCEPTION_5,
            RUNE_EFFECT_WEAKNESS, RUNE_EFFECT_POISON, RUNE_EFFECT_WITHER, RUNE_EFFECT_GLOWING, RUNE_EFFECT_BLINDNESS,
            RUNE_EFFECT_NIGHT_VISION, RUNE_EFFECT_JUMP, RUNE_EFFECT_SPEED, RUNE_EFFECT_SLOWNESS,
            RUNE_EFFECT_WATER_BREATHING, RUNE_EFFECT_HEAL, RUNE_EFFECT_HARM, RUNE_EFFECT_REGENERATION,
            RUNE_EFFECT_STRENGTH, RUNE_EFFECT_SLOW_FALLING, RUNE_EFFECT_LUCK, RUNE_EFFECT_CONDUIT_POWER,
            RUNE_EFFECT_DOLPHINS_GRACE, RUNE_EFFECT_UNLUCK, RUNE_EFFECT_BAD_OMEN, RUNE_EFFECT_HERO_OF_THE_VILLAGE,
            RUNE_EFFECT_DARKNESS, RUNE_EFFECT_RESISTANCE,
            RUNE_EFFECT_NAUSEA, RUNE_EFFECT_INVISIBILITY, RUNE_EFFECT_HUNGER, RUNE_EFFECT_HEALTH_BOOST,
            RUNE_EFFECT_ABSORPTION, RUNE_EFFECT_SATURATION, RUNE_EFFECT_LEVITATION,
            RUNE_CAST_DOUBLE, RUNE_CAST_TRIPLE, RUNE_CAST_QUAD, RUNE_CAST_OCTAL, RUNE_CAST_EXHAUST,
            RUNE_SPELL_COPY, RUNE_ALPHA, RUNE_SELF_ISOLATION, RUNE_SELF_PROTECTION,
            RUNE_DIGIT_1, RUNE_DIGIT_2, RUNE_DIGIT_3, RUNE_DIGIT_4, RUNE_DIGIT_5,
            RUNE_DIGIT_6, RUNE_DIGIT_7, RUNE_DIGIT_8, RUNE_DIGIT_9, RUNE_DIGIT_10);
    public static final List<DeferredItem<Item>> CREATIVE_ITEMS = creativeItems();

    public static boolean isRuneItem(Item item) {
        return item instanceof SpellRuneItem || item instanceof ModifierRuneItem || item instanceof ToolRuneItem;
    }

    public static ResourceLocation getRuneId(Item item) {
        if (isRuneItem(item)) {
            return BuiltInRegistries.ITEM.getKey(item);
        }
        return null;
    }

    public static String spawnEntityKey(String modifierType) {
        return modifierType.startsWith("spawn_") ? modifierType.substring("spawn_".length()) : null;
    }

    public static boolean isAvailableSpawnRune(String entityKey) {
        return !UNAVAILABLE_1_21_1_SPAWN_ENTITY_KEYS.contains(entityKey);
    }

    private static List<DeferredItem<Item>> registerSpawnRunes() {
        List<DeferredItem<Item>> runes = new ArrayList<>();
        for (SpawnRuneDef def : SPAWN_RUNE_DEFS) {
            String name = "rune_spawn_" + def.entityKey();
            String modifierType = "spawn_" + def.entityKey();
            runes.add(modifier(name, modifierType, Rarity.UNCOMMON));
        }
        return List.copyOf(runes);
    }

    private static List<DeferredItem<Item>> creativeItems() {
        List<DeferredItem<Item>> items = new ArrayList<>(BASE_CREATIVE_ITEMS);
        items.addAll(TOOL_RUNES);
        for (int index = 0; index < SPAWN_RUNE_DEFS.size(); index++) {
            if (isAvailableSpawnRune(SPAWN_RUNE_DEFS.get(index).entityKey())) {
                items.add(SPAWN_RUNES.get(index));
            }
        }
        return List.copyOf(items);
    }

    private static List<DeferredItem<Item>> registerNumberedStaffs() {
        List<DeferredItem<Item>> staffs = new ArrayList<>();
        for (int index = 1; index <= 17; index++) {
            int staffIndex = index;
            String suffix = staffIndex < 10 ? "0" + staffIndex : Integer.toString(staffIndex);
            staffs.add(ITEMS.register("material_staff_" + suffix, () -> numberedStaff(staffIndex)));
        }
        return List.copyOf(staffs);
    }

    private static StaffItem numberedStaff(int index) {
        if (index <= 6) {
            return new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(350)
                    .rarity(Rarity.UNCOMMON),
                    new StaffItem.StaffStats(200, 5, 5, 6, 350, 2, 1.00D, false,
                            "tooltip.programmable_staff.staff_role.sorcerer"));
        }
        if (index <= 12) {
            return new StaffItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(500)
                    .rarity(Rarity.RARE),
                    new StaffItem.StaffStats(400, 10, 4, 8, 500, 3, 1.20D, false,
                            "tooltip.programmable_staff.staff_role.expert"));
        }
        return new StaffItem(new Item.Properties()
                .stacksTo(1)
                .durability(800)
                .rarity(Rarity.EPIC),
                new StaffItem.StaffStats(800, 20, 3, 10, 800, 4, 1.40D, false,
                        "tooltip.programmable_staff.staff_role.master"));
    }

    public record SpawnRuneDef(String entityKey) {
    }
}
