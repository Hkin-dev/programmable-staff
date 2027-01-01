package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static com.hkin.programmable_staff.spell.ModifierRule.Directive.*;

/** Read-only projection of the ordered cast, keyed by physical slot rather than item type. */
public final class ProjectileModifiers {
    private ProjectileModifiers() {}

    /** Split projectiles from the same launch have identical modifiers. */
    public record Shot(SpellRuneItem spell, int count, List<ModifierRuneItem> modifiers, long virtualRange) {}

    private static final class Layer {
        final int end;
        final List<ModifierRuneItem> active = new ArrayList<>();
        final List<SpellRuneItem> released = new ArrayList<>();
        final RuneProgram.Pairing pairing = new RuneProgram.Pairing();
        ModifierRuneItem periodic;
        boolean localHeart, localPhase;

        Layer(int end) { this.end = end; }

        Layer payload(int end, boolean repeat) {
            var child = new Layer(end);
            // Match the tags restored by StaffCasting.releaseStoredSpell, not the entire parent state.
            for (var mod : active) {
                var rule = mod.rule();
                if (rule.flight() != null || rule.target() != null) continue;
                boolean inherited = switch (mod.getModifierType()) {
                    case "damage_boost", "speed_boost", "speed_reduce", "gravity", "hover",
                            "lifetime_extend", "lifetime_reduce", "split_two", "split_three", "split_ten" -> false;
                    case "eternal" -> !repeat;
                    default -> true;
                };
                if (inherited) child.active.add(mod);
            }
            return child;
        }

        void accept(ModifierRuneItem mod) {
            var rule = mod.rule();
            if (rule.directive() == FRONT_BACK) {
                pairing.extend(mod);
                return;
            }
            if (rule.directive() == PERIODIC) {
                periodic = mod;
                return;
            }
            // Cast count, copying, resource changes and automatic casting do not modify a projectile.
            if ((rule.directive() != APPLY && rule.directive() != HOMING) || rule.target() != null) return;
            String type = mod.getModifierType();
            if (type.equals("world_heart")) localHeart = true;
            if (type.equals("phasing")) localPhase = true;
            switch (type) {
                case "mana_restore", "extra_mana", "cooldown_reduce" -> { return; }
                case "gravity", "no_gravity" -> active.removeIf(m ->
                        m.getModifierType().equals("gravity") || m.getModifierType().equals("no_gravity"));
                default -> {}
            }
            if (rule.directive() == HOMING) {
                if (active.stream().anyMatch(m -> m.rule().directive() == HOMING && m.rule().value() >= rule.value())) return;
                active.removeIf(m -> m.rule().directive() == HOMING);
            }
            active.add(mod);
        }
    }

    public static List<List<ModifierRuneItem>> forSlot(List<ResourceLocation> slots, int limit, int slot) {
        return read(slots, limit, slot).stream().map(Shot::modifiers).distinct().toList();
    }

    public static List<Shot> forCast(List<ResourceLocation> slots, int limit) {
        return read(slots, limit, -1);
    }

    private static List<Shot> read(List<ResourceLocation> slots, int limit, int slot) {
        var sources = new ArrayList<Integer>();
        var reads = RuneProgram.orderedReads(slots, limit, sources);
        var layers = new ArrayDeque<Layer>();
        var root = new Layer(reads.size());
        layers.push(root);
        var targeting = StaffTargeting.resolveProfile(slots);
        for (var id : slots) {
            if (!(RuneItem.find(id) instanceof ModifierRuneItem mod)) continue;
            var target = mod.rule().target();
            if (target != null && target.level() == (target.range() > 0
                    ? targeting.farsightLevel() : targeting.widePerceptionLevel())) root.active.add(mod);
        }
        var shots = new ArrayList<Shot>();
        for (int pos = 0; pos < reads.size(); pos++) {
            while (layers.peek().end <= pos) layers.pop();
            var layer = layers.peek();
            var id = reads.get(pos);
            if (GreekCopies.isCopy(id)) {
                var copy = GreekCopies.spell(id);
                if (copy != null && !copy.isExperimental() && (slot < 0 || sources.get(pos) == slot)) {
                    var base = copy.isTrigger() ? RuneCatalog.projectileIcon(copy.definition().kind()) : copy;
                    shots.add(effective(layer, base instanceof SpellRuneItem original ? original : copy, false));
                }
                continue;
            }
            var item = RuneItem.find(id);
            if (item instanceof ModifierRuneItem mod) {
                // Copies use this layer's current modifiers, not the earlier launch's snapshot.
                var directive = mod.rule().directive();
                if (slot < 0 && directive == COPY) {
                    for (var previous : layer.released) {
                        if (!previous.isExperimental()) shots.add(effective(layer, previous, false));
                    }
                }
                layer.accept(mod);
            } else if (item instanceof SpellRuneItem spell) {
                boolean repeat = layer.periodic != null && spell.definition().periodic();
                if (slot < 0 ? !spell.isExperimental() : sources.get(pos) == slot) {
                    shots.add(effective(layer, spell, repeat, layer.pairing.current()));
                }
                if (slot < 0) {
                    var base = spell.isTrigger() ? RuneCatalog.projectileIcon(spell.definition().kind()) : spell;
                    layer.released.add(base instanceof SpellRuneItem original ? original : spell);
                }
                layer.pairing.advance();
                layer.periodic = null;
                if (repeat || spell.isTrigger()) {
                    int end = RuneProgram.end(reads.subList(0, layer.end), pos + 1, 1);
                    if (end > pos + 1) layers.push(layer.payload(end, repeat));
                }
            }
        }
        return List.copyOf(shots);
    }

    private static Shot effective(Layer layer, SpellRuneItem spell, boolean repeat) {
        return effective(layer, spell, repeat, null);
    }

    private static Shot effective(Layer layer, SpellRuneItem spell, boolean repeat, ModifierRuneItem pairing) {
        var state = new StaffCasting.CastState();
        for (var mod : layer.active) mod.rule().action().accept(state);
        var result = new ArrayList<ModifierRuneItem>();
        for (var mod : layer.active) {
            if (!applies(mod, spell, state, repeat)) continue;
            boolean additive = switch (mod.getModifierType()) {
                case "damage_boost", "speed_boost", "speed_reduce", "lifetime_extend",
                        "lifetime_reduce", "potent", "persistent" -> true;
                default -> mod.rule().effectLabel() != null;
            };
            if (additive || !result.contains(mod)) result.add(mod);
        }
        if (pairing != null) result.add(pairing);
        if (repeat) result.add(layer.periodic);
        long range = layer.localHeart && layer.localPhase ? VirtualFlight.estimate(spell.definition(), state, repeat) : 0;
        return new Shot(spell, state.split, List.copyOf(result), range);
    }

    private static boolean applies(ModifierRuneItem mod, SpellRuneItem spell, StaffCasting.CastState state, boolean repeat) {
        String kind = spell.definition().kind();
        boolean saber = kind.equals("lightsaber");
        boolean ray = saber || (kind.equals("spark") && !spell.isTrigger() && !repeat);
        var rule = mod.rule();
        if (rule.flight() != null && ray) {
            return switch (rule.flight()) {
                case WAVE, SPIRAL, RICOCHET, WALL_GLIDE, TURNBACK, ERRATIC, DIVERGE, FOCUS -> saber;
                case SCATTER, VERTICAL, REVERSE, DECAY, HEAVY, LIFE_STEAL, MANA_SIPHON, BLAST -> true;
                default -> false;
            };
        }
        if (rule.directive() == HOMING) return !ray || saber;
        String type = mod.getModifierType();
        if (type.startsWith("split_") || type.startsWith("orbit_") || type.startsWith("delegate")) {
            var alone = new StaffCasting.CastState();
            rule.action().accept(alone);
            if (alone.orbit) return !ray && alone.orbitRange == state.orbitRange;
            if (alone.delegate) return !ray && alone.delegateRange == state.delegateRange;
            return alone.split == state.split;
        }
        return switch (type) {
            case "damage_boost" -> !state.harmless && (ray || kind.equals("spark") || kind.equals("arrow")
                    || kind.equals("magic_arrow") || spell.definition().extraImpactDamage() > 0);
            case "speed_boost", "speed_reduce", "gravity", "no_gravity", "phasing", "hover",
                    "piercing", "illuminate", "repel", "teleport", "magic_eater", "world_heart" -> !ray;
            case "lifetime_extend", "lifetime_reduce" -> !state.eternal && (!ray || spell.isTrigger());
            case "eternal" -> !ray || spell.definition().mode() == StaffCasting.TriggerMode.EXPIRE;
            case "potent" -> !state.statusEffects.isEmpty();
            case "persistent" -> state.triggerBurn || !state.statusEffects.isEmpty();
            case "no_blast" -> !state.harmless && (kind.equals("tnt") || kind.equals("fireball") || kind.equals("black_hole"));
            default -> true;
        };
    }
}
