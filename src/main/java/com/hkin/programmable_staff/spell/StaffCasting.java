package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.ModItems;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.ToolRuneResolver;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.entity.SawBladeProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class StaffCasting {
    private static final int BASE_CHANT_TICKS = 10;
    private static final int MIN_CHANT_TICKS = 4;

    public static final String TAG_HOMING = "programmable_staff_homing";
    public static final String TAG_SHORT_HOMING = "programmable_staff_short_homing";
    public static final String TAG_ACCELERATE_HOMING = "programmable_staff_accelerate_homing";
    public static final String TAG_BLINK_HOMING = "programmable_staff_blink_homing";
    public static final String TAG_PHASING = "programmable_staff_phasing";
    public static final String TAG_PIERCING = "programmable_staff_piercing";
    public static final String TAG_NO_GRAVITY = "programmable_staff_no_gravity";
    public static final String TAG_GRAVITY = "programmable_staff_gravity";
    public static final String TAG_HOVER = "programmable_staff_hover";
    public static final String TAG_HARMLESS = "programmable_staff_harmless";
    public static final String TAG_NO_BLAST = "programmable_staff_no_blast";
    public static final String TAG_TRIGGER_COLLISION = "programmable_staff_trigger_collision";
    public static final String TAG_TRIGGER_TIMER = "programmable_staff_trigger_timer";
    public static final String TAG_TRIGGER_EXPIRE = "programmable_staff_trigger_expire";
    public static final String TAG_TRIGGER_RELEASED = "programmable_staff_trigger_released";
    public static final String TAG_TRIGGER_BURN = "programmable_staff_trigger_burn";
    public static final String TAG_TRIGGER_HASTE = "programmable_staff_trigger_haste";
    public static final String TAG_EFFECT_AMP_PREFIX = "programmable_staff_effect_amp_";
    public static final String TAG_EXTRA_DAMAGE_PREFIX = "programmable_staff_extra_damage_";
    public static final String TAG_PAYLOAD_PREFIX = "programmable_staff_payload_";
    public static final String TAG_PAYLOAD_RUNES_PREFIX = "programmable_staff_payload_runes_";
    public static final String TAG_LIFETIME_PREFIX = "programmable_staff_lifetime_";
    public static final String TAG_TIMER_PREFIX = "programmable_staff_timer_";
    public static final String TAG_MAGIC_BOLT = "programmable_staff_magic_bolt";
    public static final String TAG_SPARK_BOLT = "programmable_staff_spark_bolt";
    public static final String TAG_MAGIC_ARROW = "programmable_staff_magic_arrow";
    public static final String TAG_SAW_BLADE = "programmable_staff_saw_blade";
    public static final String TAG_PROXIMITY_EXPLODE = "programmable_staff_proximity_explode";
    public static final String TAG_TRUE_STRIKE = "programmable_staff_true_strike";
    public static final String TAG_STATUS_EFFECT_PREFIX = "programmable_staff_status_";
    public static final String TAG_EFFECT_DURATION_PREFIX = "programmable_staff_effect_duration_";
    public static final String TAG_PURIFY = "programmable_staff_purify";
    public static final String TAG_ILLUMINATE = "programmable_staff_illuminate";
    public static final String TAG_ETERNAL = "programmable_staff_eternal";
    public static final String TAG_DELEGATE = "programmable_staff_delegate";
    public static final String TAG_DELEGATE_RANGE_PREFIX = "programmable_staff_delegate_range_";
    public static final String TAG_REFINE = "programmable_staff_refine";
    public static final String TAG_REFINED_TARGET = "programmable_staff_refined_target";
    public static final String TAG_DELEGATE_KILL_PREFIX = "programmable_staff_delegate_kill_";
    public static final String TAG_TELEPORT = "programmable_staff_teleport";
    public static final String TAG_REPEL = "programmable_staff_repel";
    public static final String TAG_ORBIT = "programmable_staff_orbit";
    public static final String TAG_ORBIT_RANGE_PREFIX = "programmable_staff_orbit_range_";
    public static final String TAG_MAGIC_EATER = "programmable_staff_magic_eater";
    public static final String TAG_WORLD_HEART = "programmable_staff_world_heart";
    public static final String TAG_LIGHTNING_RING = "programmable_staff_lightning_ring";
    public static final String TAG_SPAWN_ENTITY_PREFIX = "programmable_staff_spawn_entity_";
    public static final String TAG_SELF_ISOLATION = "programmable_staff_self_isolation";
    public static final String TAG_SELF_PROTECTION = "programmable_staff_self_protection";
    public static final String TAG_FORCED_CHUNK_PREFIX = "programmable_staff_forced_chunk_";
    public static final String TAG_CASTER_UUID_PREFIX = "programmable_staff_caster_";

    private StaffCasting() {
    }

    public static boolean hasSpellRune(StaffData data) {
        return hasSpellRune(data.runes());
    }

    public static boolean hasSpellRune(List<ResourceLocation> runes) {
        return runes.stream().filter(rune -> !StaffData.isEmptySlot(rune)).anyMatch(StaffCasting::isProjectileRune);
    }

    // Keep the normal wand cues for other spells, including a projectile carrying a supernova.
    public static boolean isSilentSupernova(List<ResourceLocation> runes) {
        ResourceLocation supernova = ModItems.RUNE_SUPERNOVA.getId();
        return runes.contains(supernova) && runes.stream().noneMatch(rune ->
                !StaffData.isEmptySlot(rune) && !rune.equals(supernova) && isProjectileRune(rune));
    }

    public static boolean hasRune(StaffData data, Item item) {
        var id = ModItems.getRuneId(item);
        return id != null && data.runes().stream().anyMatch(r -> r.equals(id));
    }

    public static int getManaCost(StaffData data) {
        return getManaCost(data.runes());
    }

    public static int getManaCost(List<ResourceLocation> runes) {
        return runes.stream().filter(rune -> !StaffData.isEmptySlot(rune)).mapToInt(StaffCasting::manaCost).sum();
    }

    public static int getChantTicks(StaffData data, double castSpeed) {
        return getChantTicks(data.runes(), castSpeed);
    }

    public static int getChantTicks(List<ResourceLocation> runes, double castSpeed) {
        int rawTicks = BASE_CHANT_TICKS;
        for (ResourceLocation rune : runes) {
            rawTicks += castDelay(rune);
        }
        double safeSpeed = Math.max(0.1D, castSpeed);
        return Mth.clamp((int) Math.ceil(Math.max(MIN_CHANT_TICKS, rawTicks) / safeSpeed),
                MIN_CHANT_TICKS, 2400);
    }

    public static int getModifierChantTicks(String modifierType) {
        if (modifierType.equals("charge_reduce")) return -10;
        if (modifierType.startsWith("spawn_")) return 3;
        return switch (modifierType) {
            case "cast_double" -> 4;
            case "cast_triple" -> 6;
            case "cast_quad" -> 8;
            case "cast_octal", "cast_exhaust" -> 12;
            case "split_two", "short_homing" -> 2;
            case "split_three", "homing", "phasing", "piercing", "teleport" -> 3;
            case "accelerate_homing", "blink_homing", "lightning_ring" -> 4;
            case "split_ten", "eternal", "magic_eater", "world_heart" -> 6;
            case "farsight_1" -> 2;
            case "farsight_2", "wide_perception_1" -> 3;
            case "farsight_3", "wide_perception_2" -> 4;
            case "farsight_4", "wide_perception_3" -> 5;
            case "farsight_5" -> 6;
            case "wide_perception_4" -> 7;
            case "wide_perception_5" -> 9;
            default -> 1;
        };
    }

    public static int performCast(Level level, Player player, InteractionHand hand, ItemStack staffStack,
                                  StaffData data, List<ResourceLocation> runeProgram,
                                  int baseCooldownTicks, int castLimit) {
        return performCast(level, player, hand, staffStack, data, runeProgram,
                baseCooldownTicks, castLimit, player.getViewVector(1.0F));
    }

    public static int performCast(Level level, Player player, InteractionHand hand, ItemStack staffStack,
                                  StaffData data, List<ResourceLocation> runeProgram,
                                  int baseCooldownTicks, int castLimit, Vec3 castDirection) {
        return performCast(level, player, hand, staffStack, data, runeProgram,
                baseCooldownTicks, castLimit, castDirection, List.of(), StaffTargeting.BASE_CAST_RANGE);
    }

    public static int performCast(Level level, Player player, InteractionHand hand, ItemStack staffStack,
                                  StaffData data, List<ResourceLocation> runeProgram,
                                  int baseCooldownTicks, int castLimit, Vec3 castDirection,
                                  List<Vec3> targetDirections, double rayRange) {
        if (TimeStop.frozen(player)) return 0;
        if (runeProgram.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.no_runes"), true);
            return 0;
        }

        if (!hasSpellRune(runeProgram)) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.need_spell_rune"), true);
            return 0;
        }

        if (level instanceof net.minecraft.server.level.ServerLevel server
                && runeProgram.contains(ModItems.RUNE_HEAVEN_GATE.getId()) && HeavenGate.active(server, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.gate_active"), true);
            return 0;
        }

        if (level instanceof ServerLevel server && runeProgram.contains(ModItems.RUNE_SCARLET_WASTES.getId())
                && ScarletWastes.active(server, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.bloom_active"), true);
            return 0;
        }

        if (level instanceof ServerLevel server && runeProgram.contains(ModItems.RUNE_SUPERNOVA.getId())
                && Supernova.active(server, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.supernova_active"), true);
            return 0;
        }

        if (level instanceof ServerLevel server && runeProgram.contains(ModItems.RUNE_TIME_STOP.getId())
                && TimeStop.active(server, player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.time_stop_active"), true);
            return 0;
        }

        int totalManaCost = Math.max(0, getManaCost(runeProgram));
        if (!player.getAbilities().instabuild && data.mana() < totalManaCost) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.not_enough_mana", data.mana(), totalManaCost), true);
            return 0;
        }

        int manaAfterCost = player.getAbilities().instabuild ? data.mana() : data.mana() - totalManaCost;
        CastState state = new CastState(manaAfterCost, player.getAbilities().instabuild, castLimit,
                targetDirections, rayRange);
        state.casterUuid = player.getUUID();
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 view = castDirection.lengthSqr() < 1.0E-6D
                ? player.getViewVector(1.0F)
                : castDirection.normalize();
        try (var visualBudget = SpellVfx.beginCast()) {
            castRuneProgram(level, player, runeProgram, eye, view, state);
        }

        if (state.projectilesCast <= 0) {
            if (state.castLimitReached) {
                player.displayClientMessage(Component.translatable("message.programmable_staff.cast_limit_reached"), true);
                return 0;
            }
            player.displayClientMessage(Component.translatable("message.programmable_staff.not_enough_mana", state.mana, state.lastNeededMana), true);
            return 0;
        }

        // Once per successful root cast, never once per multicast projectile or trigger payload.
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && serverPlayer.connection.hasChannel(com.hkin.programmable_staff.network.StaffCastAnimationPayload.TYPE)) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(serverPlayer,
                    new com.hkin.programmable_staff.network.StaffCastAnimationPayload(
                            player.getId(), hand == InteractionHand.OFF_HAND));
        }
        SpellVfx.castCircle(level, eye, state.firstVisualDirection == null ? view : state.firstVisualDirection);
        if (!isSilentSupernova(runeProgram)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.65F, 1.1F);
        }

        if (!player.getAbilities().instabuild) {
            EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            staffStack.hurtAndBreak(1, player, slot);
        }

        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        int cooldown = Mth.clamp(baseCooldownTicks - state.cooldownReduceTicks, 0, 2400);
        StaffData updated = data.withManaAndCooldown(state.mana, gameTime, gameTime + cooldown);
        staffStack.set(ModDataComponents.STAFF_DATA.get(), updated);
        return cooldown;
    }

    private static void castRuneProgram(Level level, LivingEntity caster, List<ResourceLocation> runes, Vec3 eye, Vec3 view, CastState state) {
        Set<ResourceLocation> usedDigits = new HashSet<>();
        int index = 0;
        int steps = 0;
        int maxSteps = Math.max(1, runes.size() * 3);
        while (index >= 0 && index < runes.size() && steps++ < maxSteps) {
            ResourceLocation rune = runes.get(index);
            if (StaffData.isEmptySlot(rune)) {
                index++;
                continue;
            }
            if (ToolRuneResolver.isToolRune(rune)) {
                index++;
                continue;
            }
            int digitTarget = getDigitTarget(rune);
            if (digitTarget > 0 && usedDigits.add(rune)) {
                if (!consumeCastSlot(state)) {
                    break;
                }
                index = digitTarget - 1;
                continue;
            }


            if (applySpecialRune(level, caster, runes, eye, view, state, rune)) {
                index++;
                continue;
            }

            applyModifier(rune, state);
            if (isProjectileRune(rune)) {
                if (!consumeCastSlot(state)) {
                    break;
                }
                ProjectileDef def = projectileDef(rune);
                state.nextPayloadKind = findNextProjectileKind(runes, index + 1);
                state.payloadRunes = remainingRunes(runes, index + 1);
                int multicast = state.consumeMulticast();
                for (int i = 0; i < multicast; i++) {
                    castProjectile(level, caster, runes, index, eye, view, state, def);
                    if (state.deferredProjectile) {
                        return;
                    }
                }
                state.releasedTypes.add(def.kind);
                if (state.firstProjectileType == null) {
                    state.firstProjectileType = def.kind;
                }
            }
            index++;
        }
    }

    private static boolean consumeCastSlot(CastState state) {
        state.lastNeededMana = 1;
        if (state.creative || state.remainingCasts > 0) {
            state.remainingCasts--;
            return true;
        }
        state.castLimitReached = true;
        return false;
    }

    private static boolean applySpecialRune(Level level, LivingEntity caster, List<ResourceLocation> runes, Vec3 eye, Vec3 view, CastState state, ResourceLocation rune) {
        if (matches(rune, ModItems.RUNE_EXTRA_MANA.get())) {
            state.mana += 50;
            return true;
        }
        if (matches(rune, ModItems.RUNE_MANA_RESTORE.get())) {
            state.mana += 20;
            return true;
        }
        if (matches(rune, ModItems.RUNE_HEAL_SELF.get())) {
            caster.heal(2.0F);
            return true;
        }
        if (matches(rune, ModItems.RUNE_SPELL_COPY.get())) {
            for (String kind : List.copyOf(state.releasedTypes)) {
                castProjectile(level, caster, runes, -1, eye, view, state, projectileDef(kind, TriggerMode.NONE));
            }
            return true;
        }
        if (matches(rune, ModItems.RUNE_ALPHA.get()) && state.firstProjectileType != null) {
            castProjectile(level, caster, runes, -1, eye, view, state, projectileDef(state.firstProjectileType, TriggerMode.NONE));
            return true;
        }
        return false;
    }

    private static void applyModifier(ResourceLocation rune, CastState state) {
        if (matches(rune, ModItems.RUNE_DAMAGE_BOOST.get())) {
            state.damageBoost += 2.0F;
        } else if (matches(rune, ModItems.RUNE_EFFECT_AMP.get())) {
            state.effectAmp++;
        } else if (matches(rune, ModItems.RUNE_SPEED_BOOST.get())) {
            state.speedBoost += 0.25D;
        } else if (matches(rune, ModItems.RUNE_SPEED_REDUCE.get())) {
            state.speedBoost -= 0.2D;
        } else if (matches(rune, ModItems.RUNE_SPLIT_TEN.get())) {
            state.split = Math.max(state.split, 10);
        } else if (matches(rune, ModItems.RUNE_SPLIT_THREE.get())) {
            state.split = Math.max(state.split, 3);
        } else if (matches(rune, ModItems.RUNE_SPLIT_TWO.get())) {
            state.split = Math.max(state.split, 2);
        } else if (matches(rune, ModItems.RUNE_TRIGGER_BURN.get())) {
            state.triggerBurn = true;
        } else if (matches(rune, ModItems.RUNE_TRIGGER_HASTE.get())) {
            state.triggerHaste = true;
        } else if (matches(rune, ModItems.RUNE_HOMING.get())) {
            state.homing = true;
        } else if (matches(rune, ModItems.RUNE_SHORT_HOMING.get())) {
            state.shortHoming = true;
        } else if (matches(rune, ModItems.RUNE_ACCELERATE_HOMING.get())) {
            state.accelerateHoming = true;
        } else if (matches(rune, ModItems.RUNE_BLINK_HOMING.get())) {
            state.blinkHoming = true;
        } else if (matches(rune, ModItems.RUNE_PHASING.get())) {
            state.phasing = true;
        } else if (matches(rune, ModItems.RUNE_NO_GRAVITY.get())) {
            state.noGravity = true;
            state.gravity = false;
        } else if (matches(rune, ModItems.RUNE_GRAVITY.get())) {
            state.gravity = true;
            state.noGravity = false;
        } else if (matches(rune, ModItems.RUNE_PIERCING.get())) {
            state.piercing = true;
        } else if (matches(rune, ModItems.RUNE_HARMLESS.get())) {
            state.harmless = true;
            state.noBlast = true;
        } else if (matches(rune, ModItems.RUNE_NO_BLAST.get())) {
            state.noBlast = true;
        } else if (matches(rune, ModItems.RUNE_HOVER.get())) {
            state.hover = true;
        } else if (matches(rune, ModItems.RUNE_TRUE_STRIKE.get())) {
            state.trueStrike = true;
        } else if (matches(rune, ModItems.RUNE_LIFETIME_EXTEND.get())) {
            state.lifetimeOffsetTicks += 1200;
        } else if (matches(rune, ModItems.RUNE_LIFETIME_REDUCE.get())) {
            state.lifetimeOffsetTicks -= 1200;
        } else if (matches(rune, ModItems.RUNE_ETERNAL.get())) {
            state.eternal = true;
        } else if (matches(rune, ModItems.RUNE_POTENT.get())) {
            state.effectAmp++;
        } else if (matches(rune, ModItems.RUNE_PERSISTENT.get())) {
            state.effectDurationTicks += 1200;
        } else if (matches(rune, ModItems.RUNE_PURIFY.get())) {
            state.purify = true;
        } else if (matches(rune, ModItems.RUNE_ILLUMINATE.get())) {
            state.illuminate = true;
        } else if (matches(rune, ModItems.RUNE_DELEGATE.get())) {
            state.delegate = true;
            state.delegateRange = Math.max(state.delegateRange, 1);
        } else if (matches(rune, ModItems.RUNE_DELEGATE_2.get())) {
            state.delegate = true;
            state.delegateRange = Math.max(state.delegateRange, 2);
        } else if (matches(rune, ModItems.RUNE_DELEGATE_3.get())) {
            state.delegate = true;
            state.delegateRange = Math.max(state.delegateRange, 3);
        } else if (matches(rune, ModItems.RUNE_DELEGATE_4.get())) {
            state.delegate = true;
            state.delegateRange = Math.max(state.delegateRange, 4);
        } else if (matches(rune, ModItems.RUNE_DELEGATE_5.get())) {
            state.delegate = true;
            state.delegateRange = Math.max(state.delegateRange, 5);
        } else if (matches(rune, ModItems.RUNE_REFINE.get())) {
            state.refine = true;
        } else if (matches(rune, ModItems.RUNE_TELEPORT.get())) {
            state.teleport = true;
        } else if (matches(rune, ModItems.RUNE_REPEL.get())) {
            state.repel = true;
        } else if (matches(rune, ModItems.RUNE_ORBIT_1.get())) {
            state.orbit = true;
            state.orbitRange = Math.max(state.orbitRange, 2);
        } else if (matches(rune, ModItems.RUNE_ORBIT_2.get())) {
            state.orbit = true;
            state.orbitRange = Math.max(state.orbitRange, 5);
        } else if (matches(rune, ModItems.RUNE_ORBIT_3.get())) {
            state.orbit = true;
            state.orbitRange = Math.max(state.orbitRange, 10);
        } else if (matches(rune, ModItems.RUNE_ORBIT_4.get())) {
            state.orbit = true;
            state.orbitRange = Math.max(state.orbitRange, 25);
        } else if (matches(rune, ModItems.RUNE_ORBIT.get()) || matches(rune, ModItems.RUNE_ORBIT_5.get())) {
            state.orbit = true;
            state.orbitRange = Math.max(state.orbitRange, 50);
        } else if (matches(rune, ModItems.RUNE_MAGIC_EATER.get())) {
            state.magicEater = true;
        } else if (matches(rune, ModItems.RUNE_WORLD_HEART.get())) {
            state.worldHeart = true;
        } else if (matches(rune, ModItems.RUNE_LIGHTNING_RING.get())) {
            state.lightningRing = true;
        } else if (matches(rune, ModItems.RUNE_SELF_ISOLATION.get())) {
            state.selfIsolation = true;
        } else if (matches(rune, ModItems.RUNE_SELF_PROTECTION.get())) {
            state.selfProtection = true;
        } else if (matches(rune, ModItems.RUNE_COOLDOWN_REDUCE.get())) {
            state.cooldownReduceTicks += 20;
        } else if (matches(rune, ModItems.RUNE_CHARGE_REDUCE.get())) {
            // Charge reduction is consumed when the required chant duration is
            // calculated before release; it no longer changes post-cast cooldown.
        } else if (matches(rune, ModItems.RUNE_CAST_DOUBLE.get())) {
            state.multicast = Math.max(state.multicast, 2);
            state.remainingCasts += 1;
        } else if (matches(rune, ModItems.RUNE_CAST_TRIPLE.get())) {
            state.multicast = Math.max(state.multicast, 3);
            state.remainingCasts += 2;
        } else if (matches(rune, ModItems.RUNE_CAST_QUAD.get())) {
            state.multicast = Math.max(state.multicast, 4);
            state.remainingCasts += 3;
        } else if (matches(rune, ModItems.RUNE_CAST_OCTAL.get())) {
            state.multicast = Math.max(state.multicast, 8);
            state.remainingCasts += 7;
        } else if (matches(rune, ModItems.RUNE_CAST_EXHAUST.get())) {
            state.multicast = Math.max(state.multicast, 64);
            state.remainingCasts += 63;
        } else {
            String spawnEntity = ModItems.spawnEntityKey(rune.getPath().startsWith("rune_") ? rune.getPath().substring("rune_".length()) : rune.getPath());
            if (spawnEntity != null) {
                state.spawnEntities.add(spawnEntity);
                return;
            }
            String statusEffect = statusEffectKey(rune);
            if (statusEffect != null) {
                state.statusEffects.add(statusEffect);
            }
        }
    }

    static Vec3 skyTarget(ServerLevel level, LivingEntity caster, Vec3 origin, Vec3 direction, boolean triggered) {
        Vec3 base = origin;
        if (!triggered) {
            // Stop at the first solid surface. On a miss, project onto the caster's ground plane.
            Vec3 end = origin;
            for (int i = 1; i <= 96; i++) {
                Vec3 next = origin.add(direction.scale(i));
                if (!level.hasChunkAt(BlockPos.containing(next))) break;
                end = next;
            }
            var hit = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, caster));
            base = hit.getType() == HitResult.Type.MISS ? new Vec3(end.x, caster.getY(), end.z) : hit.getLocation();
        }
        return base;
    }

    private static void castProjectile(Level level, LivingEntity caster, List<ResourceLocation> runes, int runeIndex, Vec3 eye, Vec3 view, CastState state, ProjectileDef def) {
        if ("time_stop".equals(def.kind) || "supernova".equals(def.kind) || "scarlet_wastes".equals(def.kind) || "heaven_gate".equals(def.kind)) {
            if (!(level instanceof ServerLevel server)) return;
            // A single field per owner, even under split or multicast.
            boolean opened = switch (def.kind) {
                case "time_stop" -> TimeStop.open(server, caster, eye, view, state.triggered, state.harmless);
                case "supernova" -> Supernova.open(server, caster, eye, view, state.triggered,
                        state.damageBoost, state.harmless, state.noBlast);
                case "scarlet_wastes" -> ScarletWastes.open(server, caster, eye, view, state.triggered, state.harmless);
                default -> HeavenGate.open(server, caster, eye, view, state.triggered, state.damageBoost, state.harmless);
            };
            if (opened) {
                state.projectilesCast++;
                if (state.firstVisualDirection == null) state.firstVisualDirection = view;
            }
            return;
        }
        for (int i = 0; i < state.split; i++) {
            Vec3 targetView = state.nextTargetDirection(view);
            Vec3 direction = spread(targetView, i, state.split, def.spreadModifier);
            if (state.firstVisualDirection == null) state.firstVisualDirection = direction;
            switch (def.kind) {
                case "spark" -> castSpark(level, caster, state, eye, direction, def);
                case "arrow", "magic_arrow" -> castArrow(level, caster, state, eye, direction, def);
                case "saw_blade" -> castSawBlade(level, caster, state, eye, direction, def);
                case "lightsaber" -> castLightsaber(level, caster, state, eye, direction, def);
                case "tnt" -> castTnt(level, caster, state, eye, direction, def);
                case "magic_bolt" -> castMagicBolt(level, caster, state, eye, direction, def);
                case "fireball" -> castFireball(level, caster, state, eye, direction, def);
                default -> castSpark(level, caster, state, eye, direction, def);
            }
        }
        state.projectilesCast++;
        if (def.mode != TriggerMode.NONE) {
            state.deferredProjectile = true;
        }
    }

    private static void castSpark(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (def.mode == TriggerMode.NONE) {
            castRay(level, caster, state, eye, view, def);
            return;
        }
        castSparkCarrier(level, caster, state, eye, view, def);
    }

    private static void castSparkCarrier(Level level, LivingEntity caster, CastState state,
                                         Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        MagicBoltProjectile spark = new MagicBoltProjectile(caster, level);
        spark.setPos(eye.x + view.x * 0.5D, eye.y - 0.1D + view.y * 0.5D, eye.z + view.z * 0.5D);
        spark.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        spark.addTag(TAG_SPARK_BOLT);
        spark.setSparkVariant(true);
        tagProjectile(spark, state, def);
        if (!state.harmless) {
            spark.addTag(TAG_EXTRA_DAMAGE_PREFIX + Math.round(def.damage + state.damageBoost));
        }
        level.addFreshEntity(spark);
    }

    private static void castRay(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        Vec3 end = eye.add(view.scale(state.rayRange));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        double blockDist = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation().distanceTo(eye) : Double.MAX_VALUE;

        EntityHitResult entityHit = rayTraceLiving(caster, eye, end);
        double entityDist = entityHit != null ? entityHit.getLocation().distanceTo(eye) : Double.MAX_VALUE;

        LivingEntity hitLiving = entityHit != null ? resolveLivingHit(entityHit.getEntity()) : null;
        if (entityDist <= blockDist && entityHit != null && hitLiving != null) {
            LivingEntity living = hitLiving;
            markRefineTarget(state, living);
            if (state.lightningRing && level instanceof ServerLevel serverLevel) {
                summonLightning(serverLevel, entityHit.getLocation());
            }
            spawnTaggedEntities(state, level, entityHit.getLocation());
            if (state.trueStrike) {
                living.invulnerableTime = 0;
            }
            living.hurt(level.damageSources().indirectMagic(caster, caster), state.harmless ? 0.0F : def.damage + state.damageBoost);
            if (state.trueStrike) {
                living.invulnerableTime = 0;
            }
            applyHitEffects(state, living);
            markRefineTarget(state, living);
            spawnBeamParticles(level, eye, entityHit.getLocation(), def.kind);
        } else if (blockHit.getType() == HitResult.Type.BLOCK) {
            spawnBeamParticles(level, eye, blockHit.getLocation(), def.kind);
        } else {
            spawnBeamParticles(level, eye, end, def.kind);
        }
    }

    private static void castFireball(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        double speed = getProjectileSpeed(def.speed, state);
        LargeFireball fireball = new LargeFireball(level, caster, view.normalize(), state.noBlast ? 0 : Math.max(1, Math.round(def.radius)));
        fireball.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        fireball.setDeltaMovement(view.normalize().scale(speed));
        fireball.addTag(TAG_PROXIMITY_EXPLODE);
        tagProjectile(fireball, state, def);
        level.addFreshEntity(fireball);
    }

    private static void castMagicBolt(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        MagicBoltProjectile bolt = new MagicBoltProjectile(caster, level);
        bolt.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        bolt.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        bolt.setNoGravity(true);
        bolt.addTag(TAG_MAGIC_BOLT);
        tagProjectile(bolt, state, def);
        level.addFreshEntity(bolt);
    }

    private static void castSawBlade(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        SawBladeProjectile saw = new SawBladeProjectile(caster, level);
        saw.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        saw.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        saw.addTag(TAG_SAW_BLADE);
        tagProjectile(saw, state, def);
        level.addFreshEntity(saw);
    }

    private static void castLightsaber(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        castRay(level, caster, state, eye, view, def);
    }

    private static void castArrow(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        Arrow arrow = new Arrow(level, caster, new ItemStack(Items.ARROW), new ItemStack(Items.STICK));
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(state.harmless ? 0.0D : def.damage + state.damageBoost);
        arrow.setCritArrow(state.damageBoost > 0);
        if ("magic_arrow".equals(def.kind)) {
            arrow.addTag(TAG_MAGIC_ARROW);
            arrow.setGlowingTag(true);
        }
        arrow.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        arrow.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        tagProjectile(arrow, state, def);
        level.addFreshEntity(arrow);
    }

    private static void castTnt(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        PrimedTnt tnt = new PrimedTnt(level, eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5, caster);
        tnt.setFuse(state.eternal ? Short.MAX_VALUE : Mth.clamp(adjustedLifetime(def, state), 20, 100));
        tnt.setDeltaMovement(view.normalize().scale(getProjectileSpeed(def.speed, state)));
        tagProjectile(tnt, state, def);
        level.addFreshEntity(tnt);
    }

    private static void tagProjectile(Entity projectile, CastState state, ProjectileDef def) {
        if (state.homing) projectile.addTag(TAG_HOMING);
        if (state.shortHoming) projectile.addTag(TAG_SHORT_HOMING);
        if (state.accelerateHoming) projectile.addTag(TAG_ACCELERATE_HOMING);
        if (state.blinkHoming) projectile.addTag(TAG_BLINK_HOMING);
        if (state.phasing) {
            projectile.addTag(TAG_PHASING);
        }
        if (state.piercing) projectile.addTag(TAG_PIERCING);
        if (state.noGravity) {
            projectile.addTag(TAG_NO_GRAVITY);
            projectile.setNoGravity(true);
        }
        if (state.gravity) projectile.addTag(TAG_GRAVITY);
        if (state.hover) projectile.addTag(TAG_HOVER);
        if (state.harmless) projectile.addTag(TAG_HARMLESS);
        if (state.noBlast) projectile.addTag(TAG_NO_BLAST);
        if (state.trueStrike) projectile.addTag(TAG_TRUE_STRIKE);
        if (state.purify) projectile.addTag(TAG_PURIFY);
        if (state.delegate) projectile.addTag(TAG_DELEGATE);
        if (state.delegateRange > 0) projectile.addTag(TAG_DELEGATE_RANGE_PREFIX + state.delegateRange);
        if (state.refine) projectile.addTag(TAG_REFINE);
        if (state.teleport) projectile.addTag(TAG_TELEPORT);
        if (state.repel) projectile.addTag(TAG_REPEL);
        if (state.orbit) projectile.addTag(TAG_ORBIT);
        if (state.orbitRange > 0) projectile.addTag(TAG_ORBIT_RANGE_PREFIX + state.orbitRange);
        if (state.magicEater) projectile.addTag(TAG_MAGIC_EATER);
        if (state.worldHeart) projectile.addTag(TAG_WORLD_HEART);
        if (state.lightningRing) projectile.addTag(TAG_LIGHTNING_RING);
        if (state.selfIsolation) projectile.addTag(TAG_SELF_ISOLATION);
        if (state.selfProtection) projectile.addTag(TAG_SELF_PROTECTION);
        for (String entityKey : state.spawnEntities) {
            projectile.addTag(TAG_SPAWN_ENTITY_PREFIX + entityKey);
        }
        projectile.addTag(TAG_CASTER_UUID_PREFIX + state.casterUuid);
        if (state.illuminate) {
            projectile.addTag(TAG_ILLUMINATE);
            projectile.setGlowingTag(true);
        }
        if (state.triggerBurn) projectile.addTag(TAG_TRIGGER_BURN);
        if (state.triggerHaste) projectile.addTag(TAG_TRIGGER_HASTE);
        if (state.effectAmp > 0) projectile.addTag(TAG_EFFECT_AMP_PREFIX + state.effectAmp);
        if (state.effectDurationTicks != 1200) projectile.addTag(TAG_EFFECT_DURATION_PREFIX + state.effectDurationTicks);
        for (String effect : state.statusEffects) {
            projectile.addTag(TAG_STATUS_EFFECT_PREFIX + effect);
        }
        if (!state.harmless && def.extraImpactDamage > 0) projectile.addTag(TAG_EXTRA_DAMAGE_PREFIX + Math.round(def.extraImpactDamage + state.damageBoost));
        if (state.eternal) {
            projectile.addTag(TAG_ETERNAL);
        } else {
            projectile.addTag(TAG_LIFETIME_PREFIX + adjustedLifetime(def, state));
        }
        switch (def.mode) {
            case COLLISION -> projectile.addTag(TAG_TRIGGER_COLLISION);
            case TIMER -> {
                projectile.addTag(TAG_TRIGGER_TIMER);
                projectile.addTag(TAG_TIMER_PREFIX + Math.max(20, adjustedLifetime(def, state) / 2));
            }
            case EXPIRE -> projectile.addTag(TAG_TRIGGER_EXPIRE);
            case NONE -> {
            }
        }
        if (def.mode != TriggerMode.NONE) {
            projectile.addTag(TAG_PAYLOAD_RUNES_PREFIX + encodePayloadRunes(state.payloadRunes));
            projectile.addTag(TAG_PAYLOAD_PREFIX + state.nextPayloadKind);
        }
    }

    public static void releaseStoredSpell(Entity source) {
        releaseStoredSpell(source, false);
    }

    public static void releaseStoredSpell(Entity source, boolean allowRepeat) {
        if (source.level().isClientSide() || (!allowRepeat && source.getTags().contains(TAG_TRIGGER_RELEASED))) {
            return;
        }
        String payload = tagValue(source, TAG_PAYLOAD_PREFIX, "spark");
        Entity owner = source instanceof TraceableEntity traceable ? traceable.getOwner() : null;
        if (!(owner instanceof LivingEntity livingOwner)) {
            return;
        }
        if (!allowRepeat) {
            source.addTag(TAG_TRIGGER_RELEASED);
        }
        SpellVfx.triggerRelease(source);
        CastState state = new CastState(9999, true, 9999);
        state.triggered = true;
        state.split = 1;
        state.homing = source.getTags().contains(TAG_HOMING);
        state.shortHoming = source.getTags().contains(TAG_SHORT_HOMING);
        state.accelerateHoming = source.getTags().contains(TAG_ACCELERATE_HOMING);
        state.blinkHoming = source.getTags().contains(TAG_BLINK_HOMING);
        state.noGravity = source.getTags().contains(TAG_NO_GRAVITY);
        state.phasing = source.getTags().contains(TAG_PHASING);
        state.piercing = source.getTags().contains(TAG_PIERCING);
        state.harmless = source.getTags().contains(TAG_HARMLESS);
        state.noBlast = source.getTags().contains(TAG_NO_BLAST);
        state.trueStrike = source.getTags().contains(TAG_TRUE_STRIKE);
        state.purify = source.getTags().contains(TAG_PURIFY);
        state.illuminate = source.getTags().contains(TAG_ILLUMINATE);
        state.eternal = source.getTags().contains(TAG_ETERNAL);
        state.delegate = source.getTags().contains(TAG_DELEGATE);
        state.delegateRange = intTagValue(source, TAG_DELEGATE_RANGE_PREFIX, state.delegate ? 1 : 0);
        state.refine = source.getTags().contains(TAG_REFINE);
        state.teleport = source.getTags().contains(TAG_TELEPORT);
        state.repel = source.getTags().contains(TAG_REPEL);
        state.orbit = source.getTags().contains(TAG_ORBIT);
        state.orbitRange = intTagValue(source, TAG_ORBIT_RANGE_PREFIX, state.orbit ? 50 : 0);
        state.magicEater = source.getTags().contains(TAG_MAGIC_EATER);
        state.worldHeart = source.getTags().contains(TAG_WORLD_HEART);
        state.lightningRing = source.getTags().contains(TAG_LIGHTNING_RING);
        state.selfIsolation = source.getTags().contains(TAG_SELF_ISOLATION);
        state.selfProtection = source.getTags().contains(TAG_SELF_PROTECTION);
        state.casterUuid = casterUuid(source, livingOwner);
        state.triggerBurn = source.getTags().contains(TAG_TRIGGER_BURN);
        state.triggerHaste = source.getTags().contains(TAG_TRIGGER_HASTE);
        state.effectAmp = intTagValue(source, TAG_EFFECT_AMP_PREFIX, 0);
        state.effectDurationTicks = intTagValue(source, TAG_EFFECT_DURATION_PREFIX, 1200);
        for (String tag : source.getTags()) {
            if (tag.startsWith(TAG_STATUS_EFFECT_PREFIX)) {
                state.statusEffects.add(tag.substring(TAG_STATUS_EFFECT_PREFIX.length()));
            } else if (tag.startsWith(TAG_SPAWN_ENTITY_PREFIX)) {
                state.spawnEntities.add(tag.substring(TAG_SPAWN_ENTITY_PREFIX.length()));
            }
        }
        Vec3 direction = source.getDeltaMovement().lengthSqr() > 1.0E-4 ? source.getDeltaMovement().normalize() : livingOwner.getViewVector(1.0F);
        List<ResourceLocation> payloadRunes = decodePayloadRunes(tagValue(source, TAG_PAYLOAD_RUNES_PREFIX, ""));
        Vec3 origin = source.position().add(0, source.getBbHeight() * 0.5, 0);
        try (var visualBudget = SpellVfx.beginCast()) {
            if (payloadRunes.isEmpty()) {
                castProjectile(source.level(), livingOwner, List.of(), -1, origin, direction, state, projectileDef(payload, TriggerMode.NONE));
                return;
            }
            castRuneProgram(source.level(), livingOwner, payloadRunes, origin, direction, state);
        }
    }

    public static void applyHitEffects(StaffData data, LivingEntity living, int effectAmp) {
        CastState state = new CastState(0, true, 9999);
        state.triggerBurn = hasRune(data, ModItems.RUNE_TRIGGER_BURN.get());
        state.triggerHaste = hasRune(data, ModItems.RUNE_TRIGGER_HASTE.get());
        state.effectAmp = effectAmp;
        for (ResourceLocation rune : data.runes()) {
            String statusEffect = statusEffectKey(rune);
            if (statusEffect != null) {
                state.statusEffects.add(statusEffect);
            }
        }
        applyHitEffects(state, living);
    }

    public static void applyHitEffectsFromTags(Entity projectile, LivingEntity living) {
        CastState state = new CastState(0, true, 9999);
        state.triggerBurn = projectile.getTags().contains(TAG_TRIGGER_BURN);
        state.triggerHaste = projectile.getTags().contains(TAG_TRIGGER_HASTE);
        state.effectAmp = intTagValue(projectile, TAG_EFFECT_AMP_PREFIX, 0);
        state.effectDurationTicks = intTagValue(projectile, TAG_EFFECT_DURATION_PREFIX, 1200);
        state.purify = projectile.getTags().contains(TAG_PURIFY);
        state.refine = projectile.getTags().contains(TAG_REFINE);
        state.selfIsolation = projectile.getTags().contains(TAG_SELF_ISOLATION);
        state.selfProtection = projectile.getTags().contains(TAG_SELF_PROTECTION);
        casterUuid(projectile).ifPresent(uuid -> state.casterUuid = uuid);
        for (String tag : projectile.getTags()) {
            if (tag.startsWith(TAG_STATUS_EFFECT_PREFIX)) {
                state.statusEffects.add(tag.substring(TAG_STATUS_EFFECT_PREFIX.length()));
            }
        }
        applyHitEffects(state, living);
        markRefineTarget(state, living);
    }

    private static void applyHitEffects(CastState state, LivingEntity living) {
        if (isProtectedSelfHit(state, living, false)) {
            return;
        }
        int ticks = Math.max(20, state.effectDurationTicks);
        int amp = Math.max(0, state.effectAmp);
        if (state.purify && !isProtectedSelfHit(state, living, false)) living.removeAllEffects();
        if (state.triggerBurn && !isProtectedSelfHit(state, living, true)) living.igniteForSeconds(Math.max(1, ticks / 20));
        if (state.triggerHaste) living.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, ticks, 0));
        for (String effect : state.statusEffects) {
            if (isProtectedSelfHit(state, living, isNegativeEffect(effect))) {
                continue;
            }
            Holder<MobEffect> mobEffect = mobEffect(effect);
            if (mobEffect != null) {
                living.addEffect(new MobEffectInstance(mobEffect, ticks, amp));
            }
        }
    }

    private static void markRefineTarget(CastState state, LivingEntity living) {
        if (state.refine) {
            living.addTag(TAG_REFINED_TARGET);
        }
    }

    public static void summonLightning(ServerLevel level, Vec3 position) {
        SpellVfx.lightning(level, position);
        var lightning = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        if (lightning != null) {
            lightning.moveTo(position.x, position.y, position.z);
            level.addFreshEntity(lightning);
        }
    }

    public static void spawnTaggedEntitiesFromTags(Entity source, Vec3 position) {
        CastState state = new CastState(0, true, 9999);
        casterUuid(source).ifPresent(uuid -> state.casterUuid = uuid);
        for (String tag : source.getTags()) {
            if (tag.startsWith(TAG_SPAWN_ENTITY_PREFIX)) {
                state.spawnEntities.add(tag.substring(TAG_SPAWN_ENTITY_PREFIX.length()));
            }
        }
        spawnTaggedEntities(state, source.level(), position);
    }

    private static void spawnTaggedEntities(CastState state, Level level, Vec3 position) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (String entityKey : state.spawnEntities) {
            SurvivalSummons.summon(serverLevel, state.casterUuid, entityKey, position);
        }
    }

    private static boolean isProtectedSelfHit(CastState state, LivingEntity living, boolean negativeOnly) {
        if (!living.getUUID().equals(state.casterUuid)) {
            return false;
        }
        return state.selfIsolation || (state.selfProtection && negativeOnly);
    }

    private static boolean isNegativeEffect(String effect) {
        return switch (effect) {
            case "weakness", "poison", "wither", "blindness", "slowness", "harm", "unluck", "bad_omen",
                    "darkness", "nausea", "hunger", "levitation" -> true;
            default -> false;
        };
    }

    public static int intTagValue(Entity entity, String prefix, int fallback) {
        for (String tag : entity.getTags()) {
            if (tag.startsWith(prefix)) {
                try {
                    return Integer.parseInt(tag.substring(prefix.length()));
                } catch (NumberFormatException ignored) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    public static String tagValue(Entity entity, String prefix, String fallback) {
        for (String tag : entity.getTags()) {
            if (tag.startsWith(prefix)) {
                return tag.substring(prefix.length());
            }
        }
        return fallback;
    }

    public static Optional<UUID> casterUuid(Entity entity) {
        String value = tagValue(entity, TAG_CASTER_UUID_PREFIX, "");
        if (value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private static UUID casterUuid(Entity source, LivingEntity fallback) {
        return casterUuid(source).orElse(fallback.getUUID());
    }

    private static boolean isProjectileRune(ResourceLocation rune) {
        String path = rune.getPath();
        return path.equals("spell_rune_v2")
                || path.startsWith("rune_spark_")
                || path.startsWith("rune_fireball")
                || path.startsWith("rune_arrow")
                || path.startsWith("rune_tnt")
                || path.startsWith("rune_magic_arrow")
                || path.startsWith("rune_magic_bolt")
                || path.startsWith("rune_saw_blade")
                || path.equals("rune_time_stop")
                || path.equals("rune_supernova")
                || path.equals("rune_scarlet_wastes")
                || path.equals("rune_heaven_gate")
                || path.startsWith("rune_lightsaber");
    }

    private static ProjectileDef projectileDef(ResourceLocation rune) {
        if (StaffData.isEmptySlot(rune)) {
            return projectileDef("spark", TriggerMode.NONE);
        }
        String path = rune.getPath();
        if (path.equals("spell_rune_v2")) {
            return projectileDef("spark", TriggerMode.NONE);
        }
        String kind = path.substring("rune_".length());
        TriggerMode mode = TriggerMode.NONE;
        if (kind.endsWith("_collision")) {
            kind = kind.substring(0, kind.length() - "_collision".length());
            mode = TriggerMode.COLLISION;
        } else if (kind.endsWith("_timer")) {
            kind = kind.substring(0, kind.length() - "_timer".length());
            mode = TriggerMode.TIMER;
        } else if (kind.endsWith("_expire")) {
            kind = kind.substring(0, kind.length() - "_expire".length());
            mode = TriggerMode.EXPIRE;
        }
        return projectileDef(kind, mode);
    }

    private static ProjectileDef projectileDef(String kind, TriggerMode mode) {
        return switch (kind) {
            case "magic_arrow" -> new ProjectileDef(kind, mode, 6.0F, 2.2D, 220, 1.0D, 0.0F, 0.0F);
            case "magic_bolt" -> new ProjectileDef(kind, mode, 10.0F, 1.4D, 120, 1.0D, 10.0F, 0.0F);
            case "saw_blade" -> new ProjectileDef(kind, mode, 4.0F, 2.8D, 120, 1.0D, 4.0F, 0.0F);
            case "time_stop" -> new ProjectileDef(kind, mode, 0, 0, TimeStop.DURATION, 0, 0, 0);
            case "supernova" -> new ProjectileDef(kind, mode, Supernova.DAMAGE, 0, Supernova.DURATION, 0, 0, 0);
            case "scarlet_wastes" -> new ProjectileDef(kind, mode, 0, 0, ScarletWastes.DURATION, 0, 0, 0);
            case "heaven_gate" -> new ProjectileDef(kind, mode, 40.0F, 0, HeavenGate.DURATION, 0, 0, 0);
            case "lightsaber" -> new ProjectileDef(kind, mode, 7.0F, 0.0D, 1, 0.4D, 0.0F, 0.0F);
            case "fireball" -> new ProjectileDef(kind, mode, 6.0F, 0.9D, 100, 1.0D, 0.0F, 2.0F);
            case "arrow" -> new ProjectileDef(kind, mode, 4.0F, 2.4D, 200, 1.0D, 0.0F, 0.0F);
            case "tnt" -> new ProjectileDef(kind, mode, 8.0F, 0.7D, 60, 1.3D, 0.0F, 1.3F);
            default -> new ProjectileDef("spark", mode, 3.0F, 1.0D, 50, 0.7D, 0.0F, 0.0F);
        };
    }

    private static int manaCost(ResourceLocation rune) {
        if (ToolRuneResolver.isToolRune(rune)) return 0;
        if (isProjectileRune(rune)) {
            return switch (projectileDef(rune).kind) {
                case "magic_bolt" -> 45;
                case "magic_arrow" -> 35;
                case "saw_blade" -> 30;
                case "time_stop" -> 440;
                case "supernova" -> 480;
                case "scarlet_wastes" -> 400;
                case "heaven_gate" -> 320;
                case "lightsaber" -> 25;
                case "tnt" -> 50;
                case "fireball" -> 30;
                case "arrow" -> 25;
                default -> 15;
            };
        }
        if (matches(rune, ModItems.RUNE_EXTRA_MANA.get())) return 0;
        if (matches(rune, ModItems.RUNE_MANA_RESTORE.get())) return -20;
        if (matches(rune, ModItems.RUNE_CAST_EXHAUST.get())) return 10;
        return 5;
    }

    private static int castDelay(ResourceLocation rune) {
        if (ToolRuneResolver.isToolRune(rune)) return 0;
        if (StaffData.isEmptySlot(rune)) return 0;
        if (!isProjectileRune(rune)) {
            Item item = BuiltInRegistries.ITEM.get(rune);
            return item instanceof ModifierRuneItem modifierRune
                    ? getModifierChantTicks(modifierRune.getModifierType())
                    : 1;
        }
        return switch (projectileDef(rune).kind) {
            case "magic_bolt", "tnt" -> 10;
            case "saw_blade" -> 6;
            case "time_stop" -> 50;
            case "supernova" -> 70;
            case "scarlet_wastes" -> 60;
            case "heaven_gate" -> 40;
            case "lightsaber" -> 3;
            case "magic_arrow" -> 8;
            case "fireball" -> 6;
            default -> 4;
        };
    }

    private static int adjustedLifetime(ProjectileDef def, CastState state) {
        return Mth.clamp(def.lifetimeTicks + state.lifetimeOffsetTicks, 10, 72000);
    }

    private static String statusEffectKey(ResourceLocation rune) {
        String path = rune.getPath();
        if (!path.startsWith("rune_effect_")) {
            return null;
        }
        return path.substring("rune_effect_".length());
    }

    private static Holder<MobEffect> mobEffect(String effect) {
        return switch (effect) {
            case "weakness" -> MobEffects.WEAKNESS;
            case "poison" -> MobEffects.POISON;
            case "wither" -> MobEffects.WITHER;
            case "glowing" -> MobEffects.GLOWING;
            case "blindness" -> MobEffects.BLINDNESS;
            case "night_vision" -> MobEffects.NIGHT_VISION;
            case "jump" -> MobEffects.JUMP;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "slowness" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "water_breathing" -> MobEffects.WATER_BREATHING;
            case "heal" -> MobEffects.HEAL;
            case "harm" -> MobEffects.HARM;
            case "regeneration" -> MobEffects.REGENERATION;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "slow_falling" -> MobEffects.SLOW_FALLING;
            case "luck" -> MobEffects.LUCK;
            case "conduit_power" -> MobEffects.CONDUIT_POWER;
            case "dolphins_grace" -> MobEffects.DOLPHINS_GRACE;
            case "unluck" -> MobEffects.UNLUCK;
            case "bad_omen" -> MobEffects.BAD_OMEN;
            case "hero_of_the_village" -> MobEffects.HERO_OF_THE_VILLAGE;
            case "darkness" -> MobEffects.DARKNESS;
            case "resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "nausea" -> MobEffects.CONFUSION;
            case "invisibility" -> MobEffects.INVISIBILITY;
            case "hunger" -> MobEffects.HUNGER;
            case "health_boost" -> MobEffects.HEALTH_BOOST;
            case "absorption" -> MobEffects.ABSORPTION;
            case "saturation" -> MobEffects.SATURATION;
            case "levitation" -> MobEffects.LEVITATION;
            default -> null;
        };
    }

    private static Vec3 spread(Vec3 view, int index, int total, double spreadModifier) {
        if (total <= 1) {
            return view.normalize();
        }
        double angle = (index - (total - 1) / 2.0D) * 5.0D * spreadModifier * Mth.DEG_TO_RAD;
        Vec3 forward = view.normalize();
        Vec3 upSeed = Math.abs(forward.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = forward.cross(upSeed).normalize();
        Vec3 up = right.cross(forward).normalize();
        double ringAngle = index * Math.PI * (3.0D - Math.sqrt(5.0D));
        double radius = total <= 2 ? 1.0D : Math.sqrt((index + 0.5D) / total);
        Vec3 offset = right.scale(Math.cos(ringAngle) * radius).add(up.scale(Math.sin(ringAngle) * radius));
        return forward.scale(Math.cos(angle)).add(offset.scale(Math.sin(angle))).normalize();
    }

    private static boolean matches(ResourceLocation rune, Item item) {
        ResourceLocation id = ModItems.getRuneId(item);
        return id != null && id.equals(rune);
    }

    private static int getDigitTarget(ResourceLocation rune) {
        String path = rune.getPath();
        if (!path.startsWith("rune_digit_")) {
            return 0;
        }
        try {
            return Mth.clamp(Integer.parseInt(path.substring("rune_digit_".length())), 1, 10);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String findNextProjectileKind(List<ResourceLocation> runes, int startIndex) {
        for (int i = startIndex; i < runes.size(); i++) {
            ResourceLocation next = runes.get(i);
            if (isProjectileRune(next)) {
                return projectileDef(next).kind;
            }
        }
        return "spark";
    }

    private static List<ResourceLocation> remainingRunes(List<ResourceLocation> runes, int startIndex) {
        if (startIndex < 0 || startIndex >= runes.size()) {
            return List.of();
        }
        return List.copyOf(runes.subList(startIndex, runes.size()));
    }

    private static String encodePayloadRunes(List<ResourceLocation> runes) {
        if (runes.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < runes.size(); i++) {
            if (i > 0) {
                out.append("|");
            }
            out.append(runes.get(i));
        }
        return out.toString();
    }

    private static List<ResourceLocation> decodePayloadRunes(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return List.of();
        }
        List<ResourceLocation> result = new ArrayList<>();
        for (String part : encoded.split("\\|")) {
            ResourceLocation id = ResourceLocation.tryParse(part);
            if (id != null) {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    private static double getProjectileSpeed(double base, CastState state) {
        return Mth.clamp(base + state.speedBoost, 0.15D, 4.0D);
    }

    private static EntityHitResult rayTraceLiving(LivingEntity caster, Vec3 start, Vec3 end) {
        Level level = caster.level();
        AABB search = new AABB(start, end).inflate(1.0);
        EntityHitResult best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : level.getEntities(caster, search, Entity::isPickable)) {
            LivingEntity living = resolveLivingHit(entity);
            if (living == null || living == caster || !living.isAlive() || living.isSpectator()) {
                continue;
            }
            Optional<Vec3> hit = entity.getBoundingBox().clip(start, end);
            if (hit.isPresent()) {
                double d = start.distanceTo(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = new EntityHitResult(entity, hit.get());
                }
            }
        }
        return best;
    }

    public static LivingEntity resolveLivingHit(Entity entity) {
        if (entity instanceof LivingEntity living) {
            return living;
        }
        if (entity instanceof EnderDragonPart part && part.parentMob instanceof EnderDragon dragon) {
            return dragon;
        }
        return null;
    }

    private static void spawnBeamParticles(Level level, Vec3 from, Vec3 to, String kind) {
        SpellVfx.beam(level, from, to, kind);
    }

    private enum TriggerMode {
        NONE,
        COLLISION,
        TIMER,
        EXPIRE
    }

    private record ProjectileDef(String kind, TriggerMode mode, float damage, double speed, int lifetimeTicks,
                                 double spreadModifier, float extraImpactDamage, float radius) {
    }

    private static final class CastState {
        private int mana;
        private final boolean creative;
        private int projectilesCast;
        private int lastNeededMana;
        private int remainingCasts;
        private boolean castLimitReached;
        private int cooldownReduceTicks;
        private float damageBoost;
        private int effectAmp;
        private int effectDurationTicks = 1200;
        private int lifetimeOffsetTicks;
        private double speedBoost;
        private int split = 1;
        private int multicast = 1;
        private final List<Vec3> targetDirections;
        private int targetDirectionIndex;
        private final double rayRange;
        private boolean triggerBurn;
        private boolean triggerHaste;
        private boolean homing;
        private boolean shortHoming;
        private boolean accelerateHoming;
        private boolean blinkHoming;
        private boolean phasing;
        private boolean piercing;
        private boolean noGravity;
        private boolean gravity;
        private boolean hover;
        private boolean harmless;
        private boolean noBlast;
        private boolean trueStrike;
        private boolean purify;
        private boolean illuminate;
        private boolean eternal;
        private boolean delegate;
        private int delegateRange;
        private boolean refine;
        private boolean teleport;
        private boolean repel;
        private boolean orbit;
        private int orbitRange;
        private boolean magicEater;
        private boolean worldHeart;
        private boolean lightningRing;
        private boolean selfIsolation;
        private boolean selfProtection;
        private boolean deferredProjectile;
        private String nextPayloadKind = "spark";
        private List<ResourceLocation> payloadRunes = List.of();
        private boolean triggered;
        private String firstProjectileType;
        private Vec3 firstVisualDirection;
        private UUID casterUuid = new UUID(0L, 0L);
        private final List<String> releasedTypes = new ArrayList<>();
        private final List<String> statusEffects = new ArrayList<>();
        private final List<String> spawnEntities = new ArrayList<>();

        private CastState(int mana, boolean creative, int castLimit) {
            this(mana, creative, castLimit, List.of(), StaffTargeting.BASE_CAST_RANGE);
        }

        private CastState(int mana, boolean creative, int castLimit, List<Vec3> targetDirections, double rayRange) {
            this.mana = Math.max(0, mana);
            this.creative = creative;
            this.remainingCasts = Math.max(0, castLimit);
            this.targetDirections = targetDirections.stream()
                    .filter(direction -> direction.lengthSqr() >= 1.0E-6D)
                    .map(Vec3::normalize)
                    .toList();
            this.rayRange = Mth.clamp(rayRange, StaffTargeting.BASE_CAST_RANGE, 72.0D);
        }

        private Vec3 nextTargetDirection(Vec3 fallback) {
            if (targetDirections.isEmpty()) {
                return fallback;
            }
            Vec3 direction = targetDirections.get(targetDirectionIndex % targetDirections.size());
            targetDirectionIndex++;
            return direction;
        }

        private int consumeMulticast() {
            int count = multicast;
            multicast = 1;
            return count;
        }
    }
}
