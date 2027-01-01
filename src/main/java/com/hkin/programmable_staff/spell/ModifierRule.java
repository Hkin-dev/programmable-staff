package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.content.Definition;
import com.hkin.programmable_staff.spell.StaffCasting.CastState;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

import java.util.Map;
import java.util.function.Consumer;

/** The reader and the executor share this definition, regardless of the item ID. */
public record ModifierRule(Directive directive, int value, Target target, String effectLabel, String statAmount,
                           FlightRune flight, Consumer<CastState> action) {
    public enum Directive {
        APPLY, HOMING, CHANT, AUTO, DIGIT, REVERSE_DIGIT, INACTIVE, MORE, FRONT_BACK, EXHAUST, PERIODIC, COPY,
        ALPHA, GAMMA, TAU, OMEGA, MU, PHI, ZETA;

        public boolean greek() {
            return switch (this) {
                case ALPHA, GAMMA, TAU, OMEGA, MU, PHI, ZETA -> true;
                default -> false;
            };
        }
    }
    public record Target(int level, int range, int angle, int count) {}

    static ModifierRule apply(Consumer<CastState> action) {
        return new ModifierRule(Directive.APPLY, 0, null, null, null, null, action);
    }

    static ModifierRule compile(Definition row, Map<String, Holder<MobEffect>> registry) {
        int value = row.integer("value", 0);
        if (row.has("directive")) {
            var directive = row.choice("directive", Directive.class);
            if (directive == Directive.HOMING) {
                if (value <= 0) throw row.error("Homing requires a positive range");
                return new ModifierRule(directive, value, null, null, null, null,
                        s -> s.homingRange = Math.max(s.homingRange, value));
            }
            if (directive == Directive.APPLY) throw row.error("Use effects for APPLY");
            if ((directive == Directive.DIGIT || directive == Directive.REVERSE_DIGIT
                    || directive == Directive.MORE) && value <= 0)
                throw row.error("Expected positive value for " + directive);
            return new ModifierRule(directive, value, null, null, null, null, s -> {});
        }
        if (row.has("target")) {
            var d = row.child("target");
            var target = new Target(d.integer("level"), d.integer("range"), d.integer("angle"), d.integer("count"));
            if (target.level() < 1 || target.angle() < 0 || target.range() < 0 || target.count() < 0)
                throw d.error("Invalid targeting parameters");
            d.finish();
            return new ModifierRule(Directive.APPLY, value, target, null, null, null, s -> {});
        }
        String statAmount = null;
        Consumer<CastState> action = null;
        if (row.has("effects")) {
            var effects = row.child("effects");
            if (row.has("statFrom")) {
                double amount = effects.peekNumber(row.text("statFrom"));
                double scale = row.has("statScale") ? row.number("statScale") : 1;
                statAmount = java.math.BigDecimal.valueOf(amount).multiply(java.math.BigDecimal.valueOf(scale))
                        .abs().stripTrailingZeros().toPlainString();
            }
            for (String key : effects.keys()) {
                var operation = compileEffect(effects, key);
                action = action == null ? operation : action.andThen(operation);
            }
            effects.finish();
        }
        FlightRune flight = row.has("flight") ? row.choice("flight", FlightRune.class) : null;
        if (flight != null) {
            Consumer<CastState> add = s -> s.flight.add(flight);
            action = action == null ? add : action.andThen(add);
        }
        String status = null;
        if (row.has("status")) {
            var d = row.child("status");
            String key = d.text("key");
            var id = ResourceLocation.parse(d.text("effect"));
            // The catalog is compiled before our deferred effects are bound.
            Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceKey.create(Registries.MOB_EFFECT, id))
                    .orElse(null);
            if (holder == null) {
                holder = ModEffects.EFFECTS.getEntries().stream().filter(entry -> entry.getId().equals(id))
                        .findFirst().orElseThrow(() -> d.error("Unknown effect " + id));
            }
            var old = registry.putIfAbsent(key, holder);
            if (old != null && !old.equals(holder)) throw d.error("Conflicting status " + key);
            status = d.text("label", holder.isBound() ? holder.value().getDescriptionId() : id.toLanguageKey("effect"));
            d.finish();
            Consumer<CastState> add = s -> s.statusEffects.add(key);
            action = action == null ? add : action.andThen(add);
        }
        if (action == null) throw row.error("Missing modifier effect");
        return new ModifierRule(Directive.APPLY, value, null, status, statAmount, flight, action);
    }

    // Read once at registration. A cast only invokes the bound operations.
    private static Consumer<CastState> compileEffect(Definition d, String key) {
        return switch (key) {
            case "cooldownReduceTicks" -> { int v = d.integer(key); yield s -> s.cooldownReduceTicks += v; }
            case "damageBoost" -> { float v = (float) d.number(key); yield s -> s.damageBoost += v; }
            case "delegateRange" -> { int v = d.positive(key); yield s -> { s.delegate = true; s.delegateRange = Math.max(s.delegateRange, v); }; }
            case "effectAmp" -> { int v = d.integer(key); yield s -> s.effectAmp += v; }
            case "effectDurationTicks" -> { int v = d.integer(key); yield s -> s.effectDurationTicks += v; }
            case "eternal" -> { boolean v = d.flag(key); yield s -> s.eternal = v; }
            case "gravity" -> { boolean v = d.flag(key); yield s -> s.gravity = v; }
            case "harmless" -> { boolean v = d.flag(key); yield s -> s.harmless = v; }
            case "hover" -> { boolean v = d.flag(key); yield s -> s.hover = v; }
            case "illuminate" -> { boolean v = d.flag(key); yield s -> s.illuminate = v; }
            case "lifetimeExtensions" -> { int v = d.integer(key); yield s -> s.lifetimeExtensions += v; }
            case "lifetimeOffsetTicks" -> { int v = d.integer(key); yield s -> s.lifetimeOffsetTicks += v; }
            case "lightningRing" -> { boolean v = d.flag(key); yield s -> s.lightningRing = v; }
            case "magicEater" -> { boolean v = d.flag(key); yield s -> s.magicEater = v; }
            case "mana" -> { int v = d.integer(key); yield s -> s.mana += v; }
            case "noBlast" -> { boolean v = d.flag(key); yield s -> s.noBlast = v; }
            case "noGravity" -> { boolean v = d.flag(key); yield s -> s.noGravity = v; }
            case "orbitRange" -> { int v = d.positive(key); yield s -> { s.orbit = true; s.orbitRange = Math.max(s.orbitRange, v); }; }
            case "phasing" -> { boolean v = d.flag(key); yield s -> s.phasing = s.localPhase = v; }
            case "piercing" -> { boolean v = d.flag(key); yield s -> s.piercing = v; }
            case "purify" -> { boolean v = d.flag(key); yield s -> s.purify = v; }
            case "refine" -> { boolean v = d.flag(key); yield s -> s.refine = v; }
            case "repel" -> { boolean v = d.flag(key); yield s -> s.repel = v; }
            case "selfIsolation" -> { boolean v = d.flag(key); yield s -> s.selfIsolation = v; }
            case "selfProtection" -> { boolean v = d.flag(key); yield s -> s.selfProtection = v; }
            case "speedBoost" -> { double v = d.number(key); yield s -> s.speedBoost += v; }
            case "split" -> { int v = d.positive(key); yield s -> s.split = Math.max(s.split, v); }
            case "teleport" -> { boolean v = d.flag(key); yield s -> s.teleport = v; }
            case "triggerBurn" -> { boolean v = d.flag(key); yield s -> s.triggerBurn = v; }
            case "trueStrike" -> { boolean v = d.flag(key); yield s -> s.trueStrike = v; }
            case "worldHeart" -> { boolean v = d.flag(key); yield s -> s.worldHeart = s.localHeart = v; }
            default -> throw d.error("Unknown modifier operation " + key);
        };
    }
}
