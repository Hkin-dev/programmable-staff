package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.item.*;
import net.minecraft.world.item.Item;
import java.util.*;
import static com.hkin.programmable_staff.spell.TrueNames.Field;

/** Definitions are immutable. Values and history belong to the physical slot, never to the registered item. */
final class RuneFields {
    private static final Map<Item,List<Field>> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    static List<Field> fields(Item item) {
        return item instanceof RuneItem rune && rune.available()
                ? CACHE.computeIfAbsent(item, i -> new RuneFields().build(rune)) : List.of();
    }

    private final List<Field> rows = new ArrayList<>();

    private List<Field> build(RuneItem rune) {
        if (rune instanceof ToolRuneItem tool) {
            switch (tool.toolKind()) {
                case SWORD -> add("attack swing");
                case AXE -> add("mining attack swing utility");
                case PICKAXE -> add("mining");
                default -> add("mining utility");
            }
            add("wear enabled");
        } else {
            rows.addAll(TrueNames.original(rune.getDefaultInstance()));
            if (rune instanceof SpellRuneItem spell) spell(spell);
            if (rune instanceof ModifierRuneItem mod) {
                if (mod.rule().directive() == ModifierRule.Directive.INACTIVE) return List.of();
                modifier(mod);
            }
            add("chant", rune.cost().chantTicks());
            add("enabled");
        }
        return List.copyOf(rows);
    }

    private void spell(SpellRuneItem rune) {
        var d = rune.definition();
        String k = d.kind();
        if (d.field() != null) {
            if (d.damage() > 0) add("power", Math.round(d.damage()));
            switch (k) {
                case "heaven_gate" -> add("outerPower gateBeams gateRadius skyOnly hostileOnly");
                case "time_stop" -> add("freezeTime freezeRadius ownerSafe");
                case "scarlet_wastes" -> add("bloomTime bloomRadius ownerSafe");
                case "supernova" -> add("novaForce novaPull novaBlast terrain");
                case "solar_descent" -> add("sunLife");
                case "star_blades" -> add("bladeCount");
                case "skyfall", "permafrost" -> add("terrain");
            }
            add("fieldDistance fieldHarmless");
            return;
        }
        if (d.damage() > 0 && !Set.of("saw_blade","fireball","tnt").contains(k))
            add("power", Math.round(d.damage()));
        if (d.creature() != null) {
            if (d.ritual() == null) add("summons formation spacing health stay friendly");
            add("facing height");
        }
        switch (k) {
            case "icicle" -> add("shards shardPower shardSpeed shardLife fan offsetShard repeatHit wallFan chill chillTime");
            case "black_hole" -> add("core coreHit interval pull force damping collapse collapseForce contact terrain");
            case "lightsaber" -> {
                add("reach");
                if (d.mode() == StaffCasting.TriggerMode.EXPIRE || d.mode() == StaffCasting.TriggerMode.TIMER)
                    rows.add(new Field("life", 10, 72000, 1, 1, Math.max(10,d.lifetimeTicks())));
            }
            case "spark" -> { if (!rune.isTrigger()) add("reach", 20); }
            case "fireball" -> { add("near blastPower ignite terrain"); add("contactBlast",Math.max(1,Math.round(d.radius()))); }
            case "tnt" -> { add("blastPower", 4); add("fuse ignite terrain"); }
            case "saw_blade" -> add("sawFactor sawMin spin");
            case "arrow","magic_arrow" -> add("critical knockArrow");
        }
        if (d.mode() == StaffCasting.TriggerMode.TIMER) add("timer timerRatio");
        if (d.mode() == StaffCasting.TriggerMode.COLLISION && !k.equals("lightsaber") && !k.equals("tnt"))
            add("collisionMob collisionWall contacts contactLoop");
        if (rune.isConsumable()) add("consume");
        add("angleYaw anglePitch");
        if (!k.equals("lightsaber") && !(k.equals("spark") && !rune.isTrigger())) add("origin");
    }

    private void modifier(ModifierRuneItem mod) {
        var r = mod.rule();
        var k = mod.getModifierType();
        if (r.target() != null) {
            if (r.target().range() > 0) add("targetRange", r.target().range());
            else { add("cone", r.target().angle()); add("targets", r.target().count()); }
        } else if (r.effectLabel() != null) {
            add("statusLevel");
            if (!Set.of("effect_heal","effect_harm","effect_saturation").contains(k)) add("statusTime refresh");
            add("chance receiver");
        } else switch (r.directive()) {
            case HOMING -> add("homing", r.value());
            case PERIODIC -> add("period pulseStart pulseLimit");
            case DIGIT, REVERSE_DIGIT -> {
                add("digit", r.value());
                add("reverseRead", r.directive() == ModifierRule.Directive.DIGIT ? 0 : 1);
            }
            case MORE -> add("more", r.value());
            case EXHAUST -> add("readLimit");
            case FRONT_BACK -> add("rearAngle");
            case COPY -> add("skip copies inherit");
            case ALPHA, GAMMA, TAU, OMEGA, PHI, MU -> {
                add("skip");
                add("copies", switch(r.directive()) { case ALPHA, GAMMA -> 1; case TAU -> 2; default -> 0; });
                if (!k.equals("phi") && !k.equals("mu")) add("filter");
                add("inherit");
            }
            case ZETA -> add("filter");
            case AUTO -> add("autoDelay");
            default -> {
                var defaults = new StaffCasting.CastState();
                r.action().accept(defaults);
                if (defaults.split > 1) { add("split", defaults.split); add("pattern"); }
                if (defaults.orbit) add("orbit",defaults.orbitRange);
                if (defaults.delegate) add("pickup",defaults.delegateRange);
                switch (k) {
                    case "potent" -> add("amp");
                    case "trigger_burn" -> add("burnTime");
                    case "repel" -> add("repelRadius repelForce");
                    case "magic_eater" -> add("eatRadius");
                    case "mana_restore", "extra_mana" -> add("manaBack");
                    case "illuminate" -> add("glow sparks");
                    case "invisible_shot" -> add("hiddenBody visibleTrail");
                    case "purify" -> add("cleanse");
                    case "refine" -> add("xpRate keepLoot");
                    case "teleport" -> add("landing landRadius");
                    case "blast" -> add("mineTier mineDrops");
                    case "harmless", "no_blast", "true_strike", "eternal", "world_heart",
                         "self_protection", "self_isolation" -> add("proc");
                    case "focus" -> add("focusDelay");
                    case "diverge" -> add("divergence");
                    case "adhesive" -> add("stickMob stickWall");
                    case "hover" -> add("hoverLift hoverDrag");
                    case "stationary" -> add("holdStill");
                    case "piercing" -> add("pierceLimit");
                    case "phasing" -> add("phaseLimit");
                    case "lightning_ring" -> add("boltChance");
                    case "turnback" -> add("turnRatio");
                    case "spiral" -> add("spiralPeriod spiralAmp");
                    case "wave" -> add("wavePeriod waveAmp");
                    case "erratic" -> add("errMin errRand");
                    case "decay" -> add("decayFrom decayTo");
                    case "kinetic" -> add("kineticCap kineticRate");
                    case "stored_force" -> add("chargeTime chargeFactor");
                    case "life_steal" -> add("leech");
                    case "mana_siphon" -> add("siphon");
                    case "heavy" -> add("kick");
                    case "inertia" -> add("inheritSpeed");
                    case "scatter" -> add("scatterScale");
                    case "ricochet" -> add("bounce");
                    case "wall_glide" -> add("glide");
                    case "vertical" -> add("verticalAngle");
                    case "reverse" -> add("reverseAngle");
                }
            }
        }
    }

    private void add(String keys) {
        for (String key : keys.split(" ")) rows.add(field(key));
    }
    private void add(String key, int initial) {
        Field f = field(key);
        rows.add(new Field(key, f.min(), f.max(), f.step(), f.scale(), initial));
    }
    private static Field field(String key) {
        return switch (key) {
            case "focusDelay" -> new Field(key, 0, 100, 1, 1, 25);
            case "divergence" -> new Field(key, 0, 500, 1, 100, 100);
            case "stickMob" -> new Field(key, 0, 1, 1, 1, 1);
            case "stickWall" -> new Field(key, 0, 1, 1, 1, 1);
            case "hoverLift" -> new Field(key, 0, 200, 1, 100, 3);
            case "hoverDrag" -> new Field(key, 0, 200, 1, 1, 85);
            case "holdStill" -> new Field(key, 0, 72000, 1, 1, 0);
            case "pierceLimit" -> new Field(key, 0, 128, 1, 1, 0);
            case "phaseLimit" -> new Field(key, 0, 128, 1, 1, 0);
            case "boltChance" -> new Field(key, 0, 100, 1, 1, 100);
            case "contactBlast" -> new Field(key, 0, 6, 1, 1, 1);
            case "contacts" -> new Field(key, 1, 128, 1, 1, 1);
            case "contactLoop" -> new Field(key, 0, 1, 1, 1, 1);
            case "manaBack" -> new Field(key, 0, 1000, 1, 1, 0);
            case "proc" -> new Field(key, 0, 100, 1, 1, 100);
            case "cleanse" -> new Field(key, 0, 2, 1, 1, 0);
            case "glow" -> new Field(key, 0, 1, 1, 1, 1);
            case "sparks" -> new Field(key, 0, 8, 1, 1, 1);
            case "visibleTrail" -> new Field(key, 0, 1, 1, 1, 0);
            case "hiddenBody" -> new Field(key, 0, 1, 1, 1, 1);
            case "xpRate" -> new Field(key, 0, 10, 1, 1, 2);
            case "keepLoot" -> new Field(key, 0, 1, 1, 1, 0);
            case "landing" -> new Field(key, 0, 1, 1, 1, 0);
            case "landRadius" -> new Field(key, 0, 12, 1, 1, 3);
            case "mineTier" -> new Field(key, 0, 2, 1, 1, 1);
            case "mineDrops" -> new Field(key, 0, 1, 1, 1, 1);
            case "enabled" -> new Field(key, 0, 1, 1, 1, 1);
            case "chant" -> new Field(key, -200, 600, 1, 1, 0);
            case "wear" -> new Field(key, 0, 16, 1, 1, 1);
            case "mining" -> new Field(key, 1, 500, 1, 10, 10);
            case "attack" -> new Field(key, -4, 100, 1, 1, 0);
            case "swing" -> new Field(key, -10, 40, 1, 10, 0);
            case "utility" -> new Field(key, 0, 1, 1, 1, 1);
            case "power" -> new Field(key, 0, 100, 1, 1, 0);
            case "angleYaw" -> new Field(key, -180, 180, 1, 1, 0);
            case "anglePitch" -> new Field(key, -90, 90, 1, 1, 0);
            case "reach" -> new Field(key, 1, 96, 1, 1, 5);
            case "fuse" -> new Field(key, 0, 32767, 1, 1, 0);
            case "timer" -> new Field(key, 0, 72000, 1, 1, 0);
            case "timerRatio" -> new Field(key, 1, 100, 1, 1, 50);
            case "collisionMob" -> new Field(key, 0, 1, 1, 1, 1);
            case "collisionWall" -> new Field(key, 0, 1, 1, 1, 1);
            case "blastPower" -> new Field(key, 0, 6, 1, 1, 2);
            case "near" -> new Field(key, 0, 100, 1, 10, 25);
            case "ignite" -> new Field(key, 0, 1, 1, 1, 0);
            case "sawFactor" -> new Field(key, 0, 200, 1, 10, 20);
            case "sawMin" -> new Field(key, 0, 100, 1, 1, 1);
            case "spin" -> new Field(key, -180, 180, 5, 1, 45);
            case "shards" -> new Field(key, 0, 16, 1, 1, 3);
            case "shardPower" -> new Field(key, 0, 50, 1, 1, 2);
            case "shardSpeed" -> new Field(key, 1, 400, 5, 100, 112);
            case "shardLife" -> new Field(key, 1, 1200, 1, 1, 10);
            case "fan" -> new Field(key, 0, 1800, 5, 10, 485);
            case "offsetShard" -> new Field(key, 0, 100, 1, 100, 8);
            case "repeatHit" -> new Field(key, 0, 1, 1, 1, 0);
            case "wallFan" -> new Field(key, 0, 1, 1, 1, 1);
            case "chill" -> new Field(key, 0, 10, 1, 1, 1);
            case "chillTime" -> new Field(key, 1, 72000, 5, 1, 40);
            case "pull" -> new Field(key, 1, 16, 1, 1, 4);
            case "force" -> new Field(key, 0, 50, 1, 10, 10);
            case "core" -> new Field(key, 1, 200, 1, 100, 24);
            case "coreHit" -> new Field(key, 0, 100, 1, 1, 2);
            case "interval" -> new Field(key, 1, 200, 1, 1, 10);
            case "collapse" -> new Field(key, 1, 16, 1, 1, 3);
            case "collapseForce" -> new Field(key, 0, 300, 1, 100, 64);
            case "damping" -> new Field(key, 0, 100, 1, 1, 82);
            case "contact" -> new Field(key, 5, 100, 1, 100, 45);
            case "terrain" -> new Field(key, 0, 1, 1, 1, 1);
            case "summons" -> new Field(key, 1, 8, 1, 1, 1);
            case "formation" -> new Field(key, 0, 2, 1, 1, 0);
            case "spacing" -> new Field(key, 5, 80, 1, 10, 20);
            case "health" -> new Field(key, 1, 100, 1, 10, 10);
            case "stay" -> new Field(key, 0, 72000, 20, 1, 0);
            case "facing" -> new Field(key, -1, 359, 1, 1, -1);
            case "height" -> new Field(key, -40, 40, 1, 10, 0);
            case "friendly" -> new Field(key, 0, 1, 1, 1, 0);
            case "period" -> new Field(key, 1, 1200, 1, 1, 10);
            case "pulseStart" -> new Field(key, 0, 1200, 1, 1, 0);
            case "pulseLimit" -> new Field(key, 0, 1000, 1, 1, 0);
            case "split" -> new Field(key, 1, 32, 1, 1, 2);
            case "pattern" -> new Field(key, 0, 3, 1, 1, 0);
            case "homing" -> new Field(key, 1, 64, 1, 1, 6);
            case "orbit" -> new Field(key, 1, 64, 1, 1, 2);
            case "pickup" -> new Field(key, 1, 16, 1, 1, 1);
            case "amp" -> new Field(key, 0, 10, 1, 1, 1);
            case "statusLevel" -> new Field(key, 1, 10, 1, 1, 1);
            case "statusTime" -> new Field(key, 1, 72000, 20, 1, 1200);
            case "chance" -> new Field(key, 0, 100, 5, 1, 100);
            case "receiver" -> new Field(key, 0, 2, 1, 1, 0);
            case "refresh" -> new Field(key, 0, 2, 1, 1, 0);
            case "burnTime" -> new Field(key, 1, 72000, 20, 1, 1200);
            case "targetRange" -> new Field(key, 1, 96, 1, 1, 20);
            case "cone" -> new Field(key, 1, 75, 1, 1, 12);
            case "targets" -> new Field(key, 1, 24, 1, 1, 2);
            case "digit" -> new Field(key, 1, 128, 1, 1, 1);
            case "reverseRead" -> new Field(key, 0, 1, 1, 1, 0);
            case "more" -> new Field(key, 0, 32, 1, 1, 1);
            case "readLimit" -> new Field(key, 0, 128, 1, 1, 0);
            case "rearAngle" -> new Field(key, -180, 180, 1, 1, 180);
            case "skip" -> new Field(key, 0, 128, 1, 1, 0);
            case "copies" -> new Field(key, 0, 128, 1, 1, 0);
            case "inherit" -> new Field(key, 0, 1, 1, 1, 1);
            case "filter" -> new Field(key, 0, 2, 1, 1, 0);
            case "autoDelay" -> new Field(key, 0, 1200, 1, 1, 0);
            case "consume" -> new Field(key, 0, 1, 1, 1, 1);
            case "turnRatio" -> new Field(key, 1, 100, 1, 1, 50);
            case "spiralPeriod" -> new Field(key, 1, 200, 1, 1, 12);
            case "spiralAmp" -> new Field(key, -300, 300, 2, 100, 38);
            case "wavePeriod" -> new Field(key, 1, 200, 1, 1, 16);
            case "waveAmp" -> new Field(key, -300, 300, 5, 100, 45);
            case "errMin" -> new Field(key, 1, 100, 1, 1, 3);
            case "errRand" -> new Field(key, 0, 100, 1, 1, 4);
            case "decayFrom" -> new Field(key, 0, 500, 5, 1, 175);
            case "decayTo" -> new Field(key, 0, 500, 5, 1, 50);
            case "kineticCap" -> new Field(key, 0, 500, 5, 1, 100);
            case "kineticRate" -> new Field(key, 0, 200, 1, 1, 25);
            case "chargeTime" -> new Field(key, 1, 1200, 1, 1, 20);
            case "chargeFactor" -> new Field(key, 10, 100, 1, 10, 20);
            case "repelRadius" -> new Field(key, 1, 64, 1, 1, 10);
            case "repelForce" -> new Field(key, 0, 100, 1, 100, 8);
            case "eatRadius" -> new Field(key, 1, 16, 1, 1, 4);
            case "leech" -> new Field(key, 0, 100, 5, 1, 20);
            case "siphon" -> new Field(key, 1, 100, 1, 1, 5);
            case "kick" -> new Field(key, 0, 100, 1, 10, 10);
            case "inheritSpeed" -> new Field(key, -50, 50, 1, 10, 10);
            case "scatterScale" -> new Field(key, 0, 300, 2, 100, 62);
            case "bounce" -> new Field(key, 0, 200, 5, 1, 100);
            case "glide" -> new Field(key, 0, 200, 5, 1, 100);
            case "verticalAngle" -> new Field(key, -90, 90, 1, 1, 90);
            case "reverseAngle" -> new Field(key, -180, 180, 1, 1, 180);
            case "outerPower" -> new Field(key, 0, 100, 1, 1, 10);
            case "skyOnly" -> new Field(key, 0, 1, 1, 1, 1);
            case "hostileOnly" -> new Field(key, 0, 1, 1, 1, 1);
            case "ownerSafe" -> new Field(key, 0, 1, 1, 1, 0);
            case "freezeTime" -> new Field(key, 1, 2400, 20, 1, 600);
            case "freezeRadius" -> new Field(key, 1, 128, 1, 1, 128);
            case "bloomTime" -> new Field(key, 1, 21600, 60, 1, 10800);
            case "bloomRadius" -> new Field(key, 1, 192, 1, 1, 192);
            case "novaForce" -> new Field(key, 0, 50, 1, 10, 10);
            case "novaPull" -> new Field(key, 1, 84, 1, 1, 84);
            case "novaBlast" -> new Field(key, 1, 90, 1, 1, 90);
            case "sunLife" -> new Field(key, 10, 72000, 10, 1, 320);
            case "fieldHarmless" -> new Field(key, 0, 1, 1, 1, 0);
            case "fieldDistance" -> new Field(key, -64, 64, 1, 1, 0);
            case "gateBeams" -> new Field(key, 0, 24, 1, 1, 12);
            case "gateRadius" -> new Field(key, 10, 611, 10, 10, 611);
            case "bladeCount" -> new Field(key, 1, 216, 1, 1, 216);
            case "critical" -> new Field(key, 0, 2, 1, 1, 0);
            case "knockArrow" -> new Field(key, 0, 10, 1, 1, 0);
            case "origin" -> new Field(key, 0, 300, 5, 100, 50);
            default -> throw new IllegalArgumentException(key);
        };
    }
}
