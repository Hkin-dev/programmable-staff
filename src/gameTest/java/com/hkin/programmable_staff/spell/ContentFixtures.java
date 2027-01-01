package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** Fixed IDs used by existing loadout regression tests, independent of generation. */
public final class ContentFixtures {
    private ContentFixtures() {}

    private static DeferredItem<Item> item(String path) {
        return DeferredItem.createItem(ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, path));
    }

    public static final DeferredItem<Item> APPRENTICE_STAFF = item("apprentice_staff_v2");
    public static final DeferredItem<Item> SORCERER_STAFF = item("sorcerer_staff");
    public static final DeferredItem<Item> EXPERT_STAFF = item("expert_staff");
    public static final DeferredItem<Item> MASTER_STAFF = item("master_staff");
    public static final DeferredItem<Item> GALE_STAFF = item("gale_staff");
    public static final DeferredItem<Item> WEAVER_STAFF = item("weaver_staff");
    public static final DeferredItem<Item> SIEGE_STAFF = item("siege_staff");
    public static final DeferredItem<Item> CONDUIT_STAFF = item("conduit_staff");
    public static final DeferredItem<Item> CHAOS_STAFF = item("chaos_staff");
    public static final DeferredItem<Item> TEST_STAFF = item("test_staff");
    public static final DeferredItem<Item> RUNE_MINI_MAGIC_BOLT = item("rune_mini_magic_bolt");
    public static final DeferredItem<Item> RUNE_ICICLE = item("rune_icicle");
    public static final DeferredItem<Item> RUNE_BLACK_HOLE = item("rune_black_hole");
    public static final DeferredItem<Item> SPELL_RUNE = item("spell_rune_v2");
    public static final DeferredItem<Item> RUNE_FIREBALL = item("rune_fireball");
    public static final DeferredItem<Item> RUNE_ARROW = item("rune_arrow");
    public static final DeferredItem<Item> RUNE_TNT = item("rune_tnt");
    public static final DeferredItem<Item> RUNE_MAGIC_ARROW = item("rune_magic_arrow");
    public static final DeferredItem<Item> RUNE_MAGIC_BOLT = item("rune_magic_bolt");
    public static final DeferredItem<Item> RUNE_SAW_BLADE = item("rune_saw_blade");
    public static final DeferredItem<Item> RUNE_HEAVEN_GATE = item("rune_heaven_gate");
    public static final DeferredItem<Item> RUNE_SCARLET_WASTES = item("rune_scarlet_wastes");
    public static final DeferredItem<Item> RUNE_SUPERNOVA = item("rune_supernova");
    public static final DeferredItem<Item> RUNE_TIME_STOP = item("rune_time_stop");
    public static final DeferredItem<Item> RUNE_LIGHTSABER = item("rune_lightsaber");
    public static final DeferredItem<Item> RUNE_HOMING = item("rune_homing");
    public static final DeferredItem<Item> RUNE_SPEED_BOOST = item("rune_speed_boost");
    public static final DeferredItem<Item> RUNE_SPLIT_TWO = item("rune_split_two");
    public static final DeferredItem<Item> RUNE_SPLIT_THREE = item("rune_split_three");
    public static final DeferredItem<Item> RUNE_SPLIT_TEN = item("rune_split_ten");
    public static final DeferredItem<Item> RUNE_TRIGGER_BURN = item("rune_trigger_burn");
    public static final DeferredItem<Item> RUNE_MANA_RESTORE = item("rune_mana_restore");
    public static final DeferredItem<Item> RUNE_COOLDOWN_REDUCE = item("rune_cooldown_reduce");
    public static final DeferredItem<Item> RUNE_EXTRA_MANA = item("rune_extra_mana");
    public static final DeferredItem<Item> RUNE_PHASING = item("rune_phasing");
    public static final DeferredItem<Item> RUNE_NO_GRAVITY = item("rune_no_gravity");
    public static final DeferredItem<Item> RUNE_SHORT_HOMING = item("rune_short_homing");
    public static final DeferredItem<Item> RUNE_BLINK_HOMING = item("rune_blink_homing");
    public static final DeferredItem<Item> RUNE_PIERCING = item("rune_piercing");
    public static final DeferredItem<Item> RUNE_RICOCHET = item("rune_ricochet");
    public static final DeferredItem<Item> RUNE_TURNBACK = item("rune_turnback");
    public static final DeferredItem<Item> RUNE_SPIRAL = item("rune_spiral");
    public static final DeferredItem<Item> RUNE_WAVE = item("rune_wave");
    public static final DeferredItem<Item> RUNE_SCATTER = item("rune_scatter");
    public static final DeferredItem<Item> RUNE_FOCUS = item("rune_focus");
    public static final DeferredItem<Item> RUNE_DIVERGE = item("rune_diverge");
    public static final DeferredItem<Item> RUNE_VERTICAL = item("rune_vertical");
    public static final DeferredItem<Item> RUNE_REVERSE = item("rune_reverse");
    public static final DeferredItem<Item> RUNE_WALL_GLIDE = item("rune_wall_glide");
    public static final DeferredItem<Item> RUNE_INERTIA = item("rune_inertia");
    public static final DeferredItem<Item> RUNE_ERRATIC = item("rune_erratic");
    public static final DeferredItem<Item> RUNE_DECAY = item("rune_decay");
    public static final DeferredItem<Item> RUNE_ADHESIVE = item("rune_adhesive");
    public static final DeferredItem<Item> RUNE_STATIONARY = item("rune_stationary");
    public static final DeferredItem<Item> RUNE_INVISIBLE_SHOT = item("rune_invisible_shot");
    public static final DeferredItem<Item> RUNE_HEAVY = item("rune_heavy");
    public static final DeferredItem<Item> RUNE_KINETIC = item("rune_kinetic");
    public static final DeferredItem<Item> RUNE_STORED_FORCE = item("rune_stored_force");
    public static final DeferredItem<Item> RUNE_LIFE_STEAL = item("rune_life_steal");
    public static final DeferredItem<Item> RUNE_MANA_SIPHON = item("rune_mana_siphon");
    public static final DeferredItem<Item> RUNE_PERIODIC = item("rune_periodic");
    public static final DeferredItem<Item> RUNE_HARMLESS = item("rune_harmless");
    public static final DeferredItem<Item> RUNE_NO_BLAST = item("rune_no_blast");
    public static final DeferredItem<Item> RUNE_TRUE_STRIKE = item("rune_true_strike");
    public static final DeferredItem<Item> RUNE_LIFETIME_EXTEND = item("rune_lifetime_extend");
    public static final DeferredItem<Item> RUNE_LIFETIME_REDUCE = item("rune_lifetime_reduce");
    public static final DeferredItem<Item> RUNE_ETERNAL = item("rune_eternal");
    public static final DeferredItem<Item> RUNE_POTENT = item("rune_potent");
    public static final DeferredItem<Item> RUNE_PERSISTENT = item("rune_persistent");
    public static final DeferredItem<Item> RUNE_WIDE_PERCEPTION_5 = item("rune_wide_perception_5");
    public static final DeferredItem<Item> RUNE_TRIGGER_HASTE = item("rune_trigger_haste");
    public static final DeferredItem<Item> RUNE_EFFECT_HEAL = item("rune_effect_heal");
    public static final DeferredItem<Item> RUNE_EFFECT_HARM = item("rune_effect_harm");
    public static final DeferredItem<Item> RUNE_AUTO_CAST = item("rune_auto_cast");
    public static final DeferredItem<Item> RUNE_CAST_DOUBLE = item("rune_cast_double");
    public static final DeferredItem<Item> RUNE_CAST_TRIPLE = item("rune_cast_triple");
    public static final DeferredItem<Item> RUNE_CAST_QUAD = item("rune_cast_quad");
    public static final DeferredItem<Item> RUNE_CAST_OCTAL = item("rune_cast_octal");
    public static final DeferredItem<Item> RUNE_CAST_EXHAUST = item("rune_cast_exhaust");
    public static final DeferredItem<Item> RUNE_DIGIT_1 = item("rune_digit_1");
    public static final DeferredItem<Item> RUNE_DIGIT_3 = item("rune_digit_3");
    public static final DeferredItem<Item> RUNE_DIGIT_4 = item("rune_digit_4");
    public static final DeferredItem<Item> RUNE_DIGIT_5 = item("rune_digit_5");
    public static final DeferredItem<Item> RUNE_DIGIT_6 = item("rune_digit_6");
    public static final DeferredItem<Item> RUNE_DIGIT_10 = item("rune_digit_10");
}
