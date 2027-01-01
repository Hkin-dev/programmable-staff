package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.content.Definition;
import com.hkin.programmable_staff.entity.ModEntities;

import static com.hkin.programmable_staff.spell.StaffCasting.*;

/** Reusable launch implementations. The content ID and the behavior key are independent. */
final class SpellBehaviors {
    private SpellBehaviors() {}

    static Shot shot(Definition row, String name) {
        return switch (name) {
            case "mini_magic_bolt" -> elemental(() -> ModEntities.MINI_MAGIC_BOLT.get());
            case "icicle" -> elemental(() -> ModEntities.ICICLE.get());
            case "black_hole" -> elemental(() -> ModEntities.BLACK_HOLE.get());
            case "spark" -> StaffCasting::castSpark;
            case "fireball" -> StaffCasting::castFireball;
            case "arrow" -> arrow(false);
            case "tnt" -> StaffCasting::castTnt;
            case "magic_arrow" -> arrow(true);
            case "magic_bolt" -> StaffCasting::castMagicBolt;
            case "saw_blade" -> StaffCasting::castSawBlade;
            case "lightsaber" -> StaffCasting::castLightsaber;
            default -> throw row.error("Unknown launch behavior " + name);
        };
    }

    static ProjectileDef field(Definition row, String kind) {
        String name = row.text("field");
        return switch (name) {
            case "heaven_gate" -> ProjectileDef.field(kind, 40.0F, 0, HeavenGate.DURATION, 0, 0, 0,
                    new Field(false, "gate_active", HeavenGate::active, (level, caster, eye, view, s) ->
                            HeavenGate.open(level, caster, eye, view, s.triggered, s.damageBoost, s.enchantments.damage().forCast(s.progress), s.harmless || s.field("fieldHarmless",0)!=0, s.fieldSettings)));
            case "scarlet_wastes" -> ProjectileDef.field(kind, 0, 0, ScarletWastes.DURATION, 0, 0, 0,
                    new Field(false, "bloom_active", ScarletWastes::active, (level, caster, eye, view, s) ->
                            ScarletWastes.open(level, caster, eye, view, s.triggered, s.harmless || s.field("fieldHarmless",0)!=0, s.fieldSettings)));
            case "supernova" -> ProjectileDef.field(kind, Supernova.DAMAGE, 0, Supernova.DURATION, 0, 0, 0,
                    new Field(true, "supernova_active", Supernova::active, (level, caster, eye, view, s) ->
                            Supernova.open(level, caster, eye, view, s.triggered, s.damageBoost, s.enchantments.damage().forCast(s.progress), s.harmless || s.field("fieldHarmless",0)!=0, s.noBlast || s.field("terrain",1)==0, s.fieldSettings)));
            case "time_stop" -> ProjectileDef.field(kind, 0, 0, TimeStop.DURATION, 0, 0, 0,
                    new Field(false, "time_stop_active", TimeStop::active, (level, caster, eye, view, s) ->
                            TimeStop.open(level, caster, eye, view, s.triggered, s.harmless || s.field("fieldHarmless",0)!=0, s.fieldSettings)));
            case "solar_descent", "permafrost", "skyfall", "star_blades" -> CelestialSpell.definition(kind, name);
            default -> throw row.error("Unknown field behavior " + name);
        };
    }
}
