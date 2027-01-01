package com.hkin.programmable_staff.spell;

import net.minecraft.nbt.CompoundTag;
import com.hkin.programmable_staff.event.StaffProgress;
import com.hkin.programmable_staff.content.ContentRules;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.StaffEnchantments;
import com.hkin.programmable_staff.item.StaffArcana;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.SpellRuneItem;
import com.hkin.programmable_staff.item.RuneItem;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.entity.SawBladeProjectile;
import net.minecraft.core.BlockPos;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class StaffCasting {
    public static final int SPLIT_STEP_DEGREES = 5;
    private static final int BASE_CHANT_TICKS = 10;
    private static final int MIN_CHANT_TICKS = 4;

    public static final String TAG_HOMING = "programmable_staff_homing";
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
    public static final String TAG_POWER_PREFIX = "programmable_staff_power_";
    public static final String TAG_EXTRA_DAMAGE_PREFIX = "programmable_staff_extra_damage_";
    private static final String TAG_PACKED = "programmable_staff_packed";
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

    public static boolean hasZeta(List<ResourceLocation> slots) {
        return slots.stream().map(ModifierRuneItem::ruleOf).anyMatch(rule ->
                rule != null && rule.directive() == ModifierRule.Directive.ZETA);
    }

    public static boolean canStartCast(StaffData data) {
        return hasSpellRune(data) || hasZeta(data.runes());
    }

    public static boolean hasSpellRune(StaffData data) {
        return hasSpellRune(data.runes());
    }

    public static boolean hasSpellRune(List<ResourceLocation> runes) {
        return runes.stream().filter(rune -> !StaffData.isEmptySlot(rune)).anyMatch(StaffCasting::isSpellRune);
    }

    public static boolean isSilentCast(List<ResourceLocation> runes) {
        boolean silent = false;
        for (var id : runes) {
            var spell = GreekCopies.spell(id);
            if (spell == null) continue;
            var field = spell.definition().field();
            if (field == null || !field.silent()) return false;
            silent = true;
        }
        return silent;
    }

    public static int getManaCost(StaffData data) {
        return Math.max(0, getManaCost(data.runes()));
    }

    public static int getManaCost(List<ResourceLocation> runes) {
        return installedCost(runes).mana();
    }

    public static int getChantTicks(StaffData data, double castSpeed) {
        return getChantTicks(data.runes(), castSpeed);
    }

    public static int getChantTicks(List<ResourceLocation> runes, double castSpeed) {
        return getChantTicks(runes,castSpeed,ItemStack.EMPTY);
    }

    public static int getChantTicks(List<ResourceLocation> runes, double castSpeed, ItemStack stack) {
        var edits = TrueNames.edits(stack);
        int rawTicks = BASE_CHANT_TICKS + installedCost(runes,edits).chantTicks();
        if (edits != null) for (int i=0;i<runes.size();i++) {
            var name = TrueNames.at(edits,i);
            if (TrueNames.enabled(name)) rawTicks += TrueNames.get(name,"autoDelay",0);
        }
        double safeSpeed = Math.max(0.1D, castSpeed);
        return Mth.clamp((int) Math.ceil(Math.max(MIN_CHANT_TICKS, rawTicks) / safeSpeed),
                MIN_CHANT_TICKS, 2400);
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
                                  List<StaffTargeting.Aim> aims, double rayRange) {
        if (TimeStop.frozen(player)) return 0;
        if (runeProgram.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.no_runes"), true);
            return 0;
        }

        // Charge only the installed slots. Copied suffixes have no second mana or chant cost.
        boolean stone = TrueNames.active(staffStack);
        int totalManaCost = stone ? 0 : Math.max(0, getManaCost(runeProgram));
        boolean shuffle = false;
        if (staffStack.getItem() instanceof StaffItem staff) {
            shuffle = staff.stats().shuffleRunes();
            runeProgram = staff.physicalSlots(staffStack, runeProgram);
        }
        int limit = StaffEnchantments.castLimit(staffStack, castLimit);
        var program = RuneProgram.root(runeProgram, limit, shuffle ? level.random : null, player, staffStack);
        runeProgram = program.runes();
        if (!hasSpellRune(runeProgram)) {
            player.displayClientMessage(Component.translatable("message.programmable_staff.need_spell_rune"), true);
            return 0;
        }

        if (level instanceof ServerLevel server) {
            for (var rune : runeProgram) {
                var spell = GreekCopies.spell(rune);
                if (spell == null) continue;
                var field = spell.definition().field();
                if (field != null && field.active().test(server, player.getUUID())) {
                    player.displayClientMessage(Component.translatable("message.programmable_staff." + field.message()), true);
                    return 0;
                }
            }
        }

        int maxMana = staffStack.getItem() instanceof StaffItem staff ? staff.maxMana(staffStack) : data.mana();
        int available = Math.min(data.mana(), maxMana);
        int blood = player.getAbilities().instabuild ? 0 : StaffArcana.bloodCost(staffStack, player, totalManaCost - available);
        if (blood < 0) {
            if (totalManaCost>maxMana) StaffProgress.give(player,"overspend");
            player.displayClientMessage(Component.translatable("message.programmable_staff.not_enough_mana", available, totalManaCost), true);
            return 0;
        }

        int manaAfterCost = player.getAbilities().instabuild ? available : Math.max(0, available - totalManaCost);
        CastState state = new CastState(manaAfterCost,
                aims, rayRange);
        state.casterUuid = player.getUUID();
        state.progress = new SpellProgress.Layer(new SpellProgress.Trace(player,blood>0),0,program.sources());
        if (stone) state.names = TrueNames.expand(staffStack, program.sources());
        state.enchantments = SpellEnchantments.capture(staffStack);
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 view = castDirection.lengthSqr() < 1.0E-6D
                ? player.getViewVector(1.0F)
                : castDirection.normalize();
        try (var visualBudget = SpellVfx.beginCast()) {
            castRuneProgram(level, player, runeProgram, eye, view, state);
        }

        if (state.projectilesCast <= 0) {
            if (state.overLimit) return 0;
            player.displayClientMessage(Component.translatable("message.programmable_staff.cast_limit_reached"), true);
            return 0;
        }

        // Health payment bypasses armor and the barrier. A failed cast never consumes health.
        boolean paidBlood = blood > 0 && player.isAlive();
        if (paidBlood) player.setHealth(Math.max(1, player.getHealth() - blood));
        StaffProgress.give(player,"cast");
        if (paidBlood && player.getHealth()==1f) StaffProgress.give(player,"last_heart");

        // Once per successful root cast, never once per multicast projectile or trigger payload.
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && serverPlayer.connection.hasChannel(com.hkin.programmable_staff.network.StaffCastAnimationPayload.TYPE)) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(serverPlayer,
                    new com.hkin.programmable_staff.network.StaffCastAnimationPayload(
                            player.getId(), hand == InteractionHand.OFF_HAND));
        }
        SpellVfx.castCircle(level, eye, state.firstVisualDirection == null ? view : state.firstVisualDirection);
        if (!isSilentCast(runeProgram)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.65F, 1.1F);
        }

        if (!player.getAbilities().instabuild) {
            EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            staffStack.hurtAndBreak(1, player, slot);
        }

        int gameTime = (int) Math.min(Integer.MAX_VALUE, level.getGameTime());
        // Apply Quick Charge to the staff first so each cooldown rune still removes a full second.
        int adjustedCooldown = StaffEnchantments.cooldownTicks(staffStack, baseCooldownTicks);
        int cooldown = Mth.clamp(adjustedCooldown - state.cooldownReduceTicks, 0, 2400);
        int remaining = Math.clamp((long) state.mana + state.rayMana, 0, maxMana);
        var slots = player.getAbilities().instabuild || StaffEnchantments.preservesRunes(staffStack)
                ? data.runes() : program.remainingSlots();
        TrueNames.consumed(staffStack, slots);
        StaffData updated = data.afterCast(stone ? Math.clamp((long)available + state.storedMana,0,maxMana) : remaining, gameTime, gameTime + cooldown, slots);
        staffStack.set(ModDataComponents.STAFF_DATA.get(), updated);
        return cooldown;
    }

    private static void castRuneProgram(Level level, LivingEntity caster, List<ResourceLocation> runes, Vec3 eye, Vec3 view, CastState state) {
        int cursor = 0;
        var pairing = new RuneProgram.Pairing();
        while (cursor < runes.size()) {
            var name = state.names == null ? null : state.names.getCompound(Integer.toString(cursor));
            ResourceLocation rune = runes.get(cursor++);
            if (GreekCopies.isCopy(rune)) {
                var copy = GreekCopies.spell(rune);
                if (copy != null) castProjectile(level, caster, eye, view, state, TrueNames.apply(copy.definition().withMode(TriggerMode.NONE), name));
                continue;
            }
            var item = RuneItem.find(rune);
            if (item instanceof ModifierRuneItem modifier) {
                var rule = modifier.rule();
                int chance = TrueNames.get(name,"proc",100);
                if (chance<100 && level.random.nextInt(100)>=chance) continue;
                state.progress.modifier(modifier);
                if (TrueNames.modify(state, modifier, name)) continue;
                int oldSplit = state.split;
                if (modifier.getModifierType().equals("gravity") || modifier.getModifierType().equals("no_gravity")) state.gravityOverride = null;
                switch (rule.directive()) {
                    case FRONT_BACK -> { pairing.extend(modifier); state.rearAngle = TrueNames.get(name,"rearAngle",180); }
                    case PERIODIC -> { state.periodic = true; state.periodSettings = name; }
                    case COPY -> {
                        String replayed=null;
                        int skip = TrueNames.get(name,"skip",0), count = TrueNames.get(name,"copies",0);
                        for (var previous : state.releasedTypes) {
                            if (skip-- > 0) continue;
                            if (TrueNames.get(name,"inherit",1) == 0 && previous.creature() == null)
                                previous = RuneCatalog.base(previous.kind()).withMode(TriggerMode.NONE);
                            int before=state.projectilesCast;
                            castProjectile(level, caster, eye, view, state, previous);
                            if (before==state.projectilesCast) continue;
                            if (replayed!=null && !replayed.equals(previous.kind())) StaffProgress.give(caster,"replay");
                            replayed=previous.kind();
                            if (--count == 0) break;
                        }
                    }
                    // A payload saved before 0.30.49 can still contain an unresolved Alpha.
                    case ALPHA -> {
                        if (!state.releasedTypes.isEmpty()) {
                            castProjectile(level, caster, eye, view, state, state.releasedTypes.getFirst());
                        }
                    }
                    default -> { rule.action().accept(state); if (state.split > oldSplit) state.pattern = 0; }
                }
                continue;
            }
            if (!(item instanceof SpellRuneItem spell) || !spell.available()) continue;
            int physicalRead=cursor-1;
            ProjectileDef def = TrueNames.apply(spell.definition(), name);
            if (state.periodic && def.periodic()) def = def.withMode(TriggerMode.PERIODIC);
            state.periodic = false;
            if (def.mode != TriggerMode.NONE) {
                int end = RuneProgram.end(runes, cursor, 1, state.names);
                state.payloadStart = cursor;
                state.payloadRunes = runes.subList(cursor, end);
                cursor = end;
            } else {
                state.payloadRunes = List.of();
            }
            int before=state.projectilesCast;
            castProjectile(level, caster, eye, view, state, def, pairing.advance());
            if (state.projectilesCast>before) state.progress.spell(caster,def,physicalRead);
            state.releasedTypes.add(def.withMode(TriggerMode.NONE));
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

    // A pulse or a collision can create a new CastState. Share the budget across all its descendants.
    private static final java.util.Map<ServerLevel, InscriptionBudget> BUDGETS = new java.util.WeakHashMap<>();
    private static final class InscriptionBudget {
        long tick = Long.MIN_VALUE;
        final java.util.Map<UUID, Integer> used = new java.util.HashMap<>();
        final java.util.Set<UUID> warned = new java.util.HashSet<>();
        boolean reserve(ServerLevel level, LivingEntity caster, int cost) {
            if (tick != level.getGameTime()) {
                tick = level.getGameTime();
                used.clear();
                warned.clear();
            }
            var id = caster.getUUID();
            int count = used.getOrDefault(id,0);
            if (cost > 1024 - count) {
                if (caster instanceof Player p && warned.add(id))
                    p.displayClientMessage(Component.translatable("message.programmable_staff.opus_limit"),true);
                return false;
            }
            used.put(id,count+cost);
            return true;
        }
    }

    private static void castProjectile(Level level, LivingEntity caster, Vec3 eye, Vec3 view, CastState state, ProjectileDef def) {
        castProjectile(level, caster, eye, view, state, def, false);
    }

    private static void castProjectile(Level level, LivingEntity caster, Vec3 eye, Vec3 view, CastState state,
                                       ProjectileDef def, boolean rear) {
        if (state.names != null || state.inscribed) {
            state.inscribed = true;
            int cost = def.field != null ? 64 : state.split * (def.creature != null ? 16*def.option("summons",1)
                    : def.kind.equals("icicle") ? 1+def.option("shards",3) : 1);
            if (level instanceof ServerLevel server && !BUDGETS.computeIfAbsent(server,k -> new InscriptionBudget()).reserve(server,caster,cost)) {
                state.overLimit = true;
                return;
            }
        }
        if (rear) view = state.rearAngle == 180 ? view.reverse() : view.yRot((float)Math.toRadians(state.rearAngle));
        state.fieldSettings = def.edits;
        if (def.field != null && state.guardsCaster()) {
            // Snapshot the exemption without mutating the inscription or subsequent casts.
            state.fieldSettings = def.edits == null ? new CompoundTag() : def.edits.copy();
            state.fieldSettings.putInt("ownerSafe", 1);
        }
        if (def.field != null && def.option("fieldDistance", 0) != 0)
            eye = eye.add(view.scale(def.option("fieldDistance", 0)));
        if (def.field != null) {
            if (!(level instanceof ServerLevel server)) return;
            boolean opened = def.field.open().open(server, caster, eye, view, state);
            if (opened) {
                state.projectilesCast++;
                if (state.firstVisualDirection == null) state.firstVisualDirection = view;
            }
            return;
        }
        state.caster = caster;
        state.focus = null;
        if (state.flight.contains(FlightRune.FOCUS)) {
            Vec3 end = eye.add(view.scale(def.rayRange(state)));
            var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            var living = rayTraceLiving(caster, eye, block.getLocation());
            state.focus = living == null ? block.getLocation() : living.getLocation();
        }
        // Assisted targets were acquired in the forward cone. Do not steer the rear shot back into it.
        UUID previousTarget = state.targetId;
        if (rear) state.targetId = null;
        SpellProgress.beginVolley(state);
        for (int i = 0; i < state.split; i++) {
            Vec3 targetView = rear ? view : state.nextTargetDirection(view);
            Vec3 axis = state.focus == null ? targetView : view;
            if (state.flight.contains(FlightRune.VERTICAL)) axis = elevate(new Vec3(axis.x,0,axis.z).lengthSqr() > 1e-6 ? new Vec3(axis.x,0,axis.z).normalize() : new Vec3(0,0,1), (rear ? -1 : 1)*state.option("verticalAngle",90));
            if (state.flight.contains(FlightRune.REVERSE)) axis = state.option("reverseAngle",180)==180 ? axis.reverse() : axis.yRot((float)Math.toRadians(state.option("reverseAngle",180)));
            Vec3 direction = inscriptionSpread(axis, i, state.split, def.spreadModifier, state.pattern);
            if (def.option("angleYaw",0) != 0) direction = direction.yRot((float)Math.toRadians(-def.option("angleYaw",0)));
            if (def.option("anglePitch",0) != 0) direction = elevate(direction,def.option("anglePitch",0));
            if (state.flight.contains(FlightRune.DIVERGE) && "lightsaber".equals(def.kind)) {
                // Split rays are simultaneous. Use their common axis as the group centre.
                state.saberOutward = direction.subtract(axis.scale(axis.dot(direction))).normalize();
            }
            if (state.flight.contains(FlightRune.SCATTER)) direction = FlightRune.scatter(level.random, direction,state.option("scatterScale",62)/100.);
            if (state.firstVisualDirection == null) state.firstVisualDirection = direction;
            Vec3 origin = eye.add(direction.scale((def.option("origin",50) - 50) / 100.));
            def.shot.fire(level, caster, state, origin, direction, def);
        }
        if (rear) state.targetId = previousTarget;
        state.projectilesCast++;
    }

    static void castSpark(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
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
        launch(spark, state, def);
    }

    private static void castRay(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        Vec3 end = eye.add(view.scale(def.rayRange(state)));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        double blockDist = blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation().distanceTo(eye) : Double.MAX_VALUE;

        EntityHitResult entityHit = rayTraceLiving(caster, eye, end);
        double entityDist = entityHit != null ? entityHit.getLocation().distanceTo(eye) : Double.MAX_VALUE;

        if (level instanceof ServerLevel server && !state.harmless) {
            double range = Math.min(eye.distanceTo(end), Math.min(blockDist, entityDist));
            Vec3 tip = eye.add(view.normalize().scale(range));
            Vec3 impact = state.lightningRing
                    ? com.hkin.programmable_staff.sun.SunAlchemy.lightningTarget(server, eye, tip, state.protectedCaster()) : null;
            if (impact == null) impact = com.hkin.programmable_staff.sun.SunMotion.hit(server, caster, eye, tip, 5);
            if (impact == null) impact = SolarBodies.strike(server, eye, tip, 5);
            if (impact != null) {
                spawnBeamParticles(level, eye, impact, def.kind);
                scheduleRay(level, caster, state, def, impact, view, true, null);
                return;
            }
        }

        LivingEntity hitLiving = entityHit != null ? resolveLivingHit(entityHit.getEntity()) : null;
        boolean hitEntity = entityDist <= blockDist && entityHit != null && hitLiving != null;
        if (hitEntity) {
            hitRayTarget(level, caster, state, view, def, entityHit, hitLiving);
            if (state.enchantments.piercing() > 0) {
                var crossed = new java.util.HashSet<LivingEntity>();
                crossed.add(hitLiving);
                for (int i = 0; i < state.enchantments.piercing(); i++) {
                    var next = rayTraceLiving(caster, eye, blockHit.getLocation(), crossed);
                    if (next == null) break;
                    var target = resolveLivingHit(next.getEntity());
                    crossed.add(target);
                    hitRayTarget(level, caster, state, view, def, next, target);
                }
            }
            spawnBeamParticles(level, eye, entityHit.getLocation(), def.kind);
        } else if (blockHit.getType() == HitResult.Type.BLOCK) {
            if (BlastMining.enabled(state)) BlastMining.mine(level, caster, blockHit.getBlockPos(),state.options);
            spawnBeamParticles(level, eye, blockHit.getLocation(), def.kind);
        } else {
            spawnBeamParticles(level, eye, end, def.kind);
        }
        Vec3 point = hitEntity ? entityHit.getLocation() : blockHit.getLocation();
        scheduleRay(level, caster, state, def, point, view, hitEntity || blockHit.getType() == HitResult.Type.BLOCK, null);
    }

    private static void scheduleRay(Level level, LivingEntity caster, CastState state, ProjectileDef def,
                                    Vec3 point, Vec3 view, boolean collided, LivingEntity lock) {
        if (def.mode == TriggerMode.NONE || state.payloadRunes.isEmpty() || !(level instanceof ServerLevel server)) return;
        if (def.mode == TriggerMode.COLLISION && !collided) return;
        if (def.mode == TriggerMode.EXPIRE && state.eternal) return;
        MagicBoltProjectile snapshot = new MagicBoltProjectile(caster, level);
        snapshot.setPos(point.add(0, -snapshot.getBbHeight() * .5, 0));
        snapshot.setDeltaMovement(view);
        tagProjectile(snapshot, state, def);
        if (lock != null) Homing.attach(snapshot, state.homingRange, lock.getUUID(), state.homingRange);
        int delay = switch (def.mode) {
            case TIMER -> timer(def, state);
            case EXPIRE -> adjustedLifetime(def, state);
            default -> 1;
        };
        RayPayloads.schedule(server, snapshot, delay);
    }

    private static void hitRayTarget(Level level, LivingEntity caster, CastState state, Vec3 view,
                                     ProjectileDef def, EntityHitResult entityHit, LivingEntity living) {
        markRefineTarget(state, living);
        if (state.lightningRing && level instanceof ServerLevel serverLevel && (state.option("boltChance",100)>=100 || level.random.nextInt(100)<state.option("boltChance",100))) {
            summonLightning(serverLevel, entityHit.getLocation(), state.protectedCaster());
        }
        if (state.guardsCaster() && living.getUUID().equals(state.casterUuid)) {
            applyHitEffects(state, living);
            return;
        }
        if (state.trueStrike) {
            living.invulnerableTime = 0;
        }
        float before = living.getHealth();
        float scale = state.flight.contains(FlightRune.DECAY) ? state.option("decayFrom",175)/100f : 1f;
        state.enchantments.damage().forCast(state.progress).hurt(living, level.damageSources().indirectMagic(caster, caster),
                state.harmless ? 0.0F : (def.damage + state.damageBoost) * scale);
        float loss = before - living.getHealth();
        if (loss > 0 && !state.harmless) {
            state.enchantments.hitRay(living, view);
            if (!state.selfIsolation && living != caster && state.flight.contains(FlightRune.LIFE_STEAL)) SpellProgress.drain(state.progress.trace,caster,loss * state.option("leech",20)/20f);
            if (state.flight.contains(FlightRune.HEAVY)) FlightRune.push(living, view.scale(state.option("kick",10)/10.));
            if (!state.selfIsolation && living != caster && state.flight.contains(FlightRune.MANA_SIPHON)) {
                if (state.triggered) FlightRune.refund(caster, loss,state.option("siphon",5));
                else state.rayMana += Math.min(state.option("siphon",5),(int)Math.ceil(loss));
            }
        }
        if (state.trueStrike) {
            living.invulnerableTime = 0;
        }
        applyHitEffects(state, living);
        markRefineTarget(state, living);
    }

    static void castFireball(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        double speed = getProjectileSpeed(def.speed, state);
        LargeFireball fireball = new LargeFireball(level, caster, view.normalize(), state.harmless || state.noBlast || def.option("terrain",1) == 0 ? 0 : def.option("contactBlast", Math.max(1, Math.round(def.radius))));
        fireball.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        fireball.setDeltaMovement(view.normalize().scale(speed));
        fireball.addTag(TAG_PROXIMITY_EXPLODE);
        tagProjectile(fireball, state, def);
        launch(fireball, state, def);
    }

    private static void castElemental(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view,
                                      ProjectileDef def, EntityType<ElementalProjectile> type) {
        if (level.isClientSide()) return;
        var shot = new ElementalProjectile(type, level);
        shot.setOwner(caster);
        shot.setPos(eye.add(view.scale(0.5)).add(0, -0.1, 0));
        shot.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        shot.setNoGravity(!shot.isIce());
        tagProjectile(shot, state, def);
        launch(shot, state, def);
    }

    static void castMagicBolt(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        MagicBoltProjectile bolt = new MagicBoltProjectile(caster, level);
        bolt.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        bolt.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        bolt.setNoGravity(true);
        bolt.addTag(TAG_MAGIC_BOLT);
        tagProjectile(bolt, state, def);
        launch(bolt, state, def);
    }

    static void castSawBlade(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        SawBladeProjectile saw = new SawBladeProjectile(caster, level);
        saw.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        saw.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        saw.addTag(TAG_SAW_BLADE);
        tagProjectile(saw, state, def);
        launch(saw, state, def);
    }

    static void castLightsaber(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (!(level instanceof ServerLevel server)) return;
        if (!SaberTrace.needed(state)) {
            castRay(level, caster, state, eye, view, def);
            return;
        }
        var path = new SaberTrace(server, caster, state, eye, def.rayRange(state)).trace(eye, view);
        for (var hit : path.hits()) {
            hitRayTarget(level, caster, state, hit.direction(), def, hit.result(), hit.target());
        }
        for (var pos : path.blocks()) BlastMining.mine(server, caster, pos,state.options);
        SpellVfx.saberPath(server, path.points());
        // A collision carrier releases at its first contact, even on a reflecting surface.
        var release = def.mode == TriggerMode.COLLISION ? path.first() : path.end();
        if (release != null) scheduleRay(server, caster, state, def, release.point(), release.direction(),
                path.first() != null, path.lock());
    }

    static Shot arrow(boolean magic) {
        return (level, caster, state, eye, view, def) -> castArrow(level, caster, state, eye, view, def, magic);
    }

    static Shot elemental(java.util.function.Supplier<EntityType<ElementalProjectile>> type) {
        return (level, caster, state, eye, view, def) -> castElemental(level, caster, state, eye, view, def, type.get());
    }

    private static void castArrow(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def, boolean magic) {
        if (level.isClientSide()) {
            return;
        }
        Arrow arrow = new Arrow(level, caster, new ItemStack(Items.ARROW),
                state.piercing ? new ItemStack(Items.STICK) : state.enchantments.arrowWeapon(level));
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(state.harmless ? 0.0D : def.damage + state.damageBoost);
        arrow.setCritArrow(switch (def.option("critical",0)) { case 1 -> true; case 2 -> false; default -> state.damageBoost > 0; });
        if (magic) {
            arrow.addTag(TAG_MAGIC_ARROW);
            arrow.setGlowingTag(true);
        }
        arrow.setPos(eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5);
        arrow.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0.0F);
        tagProjectile(arrow, state, def);
        launch(arrow, state, def);
    }

    static void castTnt(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) {
            return;
        }
        PrimedTnt tnt = new PrimedTnt(level, eye.x + view.x * 0.5, eye.y - 0.1 + view.y * 0.5, eye.z + view.z * 0.5, caster);
        tnt.setFuse(state.eternal ? Short.MAX_VALUE : Mth.clamp(adjustedLifetime(def, state), 20, Short.MAX_VALUE));
        if (!state.eternal && def.option("fuse",0) > 0) tnt.setFuse(def.option("fuse",0));
        tnt.setDeltaMovement(view.normalize().scale(getProjectileSpeed(def.speed, state)));
        tagProjectile(tnt, state, def);
        launch(tnt, state, def);
    }

    private static void launch(Entity shot, CastState state, ProjectileDef def) {
        // A payload inherits both ordinary modifiers. Only a pair read on its own
        // layer requests another long flight, so a homing payload stays local.
        if (state.localHeart && state.localPhase && !state.orbit
                && shot.getDeltaMovement().lengthSqr() > 1.0e-8) {
            if (!VirtualFlight.send((ServerLevel) shot.level(), shot, state.caster, def.mode, adjustedLifetime(def, state))) return;
        } else if (!shot.level().addFreshEntity(shot)) return;
        SpellProgress.launched(state.caster,state.progress);
    }

    private static void tagProjectile(Entity projectile, CastState state, ProjectileDef def) {
        SpellProgress.attach(projectile,state);
        TrueNames.snapshot(projectile, state, def);
        if (state.inscribed) projectile.addTag("ps_inscribed");
        Homing.attach(projectile, state.homingRange, state.targetId, state.lockRange);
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
        if (state.noBlast || def.option("terrain",1) == 0) projectile.addTag(TAG_NO_BLAST);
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
        if (def.creature != null) projectile.addTag(TAG_SPAWN_ENTITY_PREFIX + def.creature);
        state.enchantments.tag(projectile);
        projectile.addTag(TAG_CASTER_UUID_PREFIX + state.casterUuid);
        if (state.illuminate) {
            projectile.addTag(TAG_ILLUMINATE);
            projectile.setGlowingTag(state.option("glow",1)!=0);
        }
        if (state.triggerBurn) projectile.addTag(TAG_TRIGGER_BURN);
        if (state.effectAmp > 0) projectile.addTag(TAG_EFFECT_AMP_PREFIX + state.effectAmp);
        if (state.effectDurationTicks != 1200) projectile.addTag(TAG_EFFECT_DURATION_PREFIX + state.effectDurationTicks);
        for (String effect : state.statusEffects) {
            projectile.addTag(TAG_STATUS_EFFECT_PREFIX + effect);
        }
        if (!state.harmless && def.extraImpactDamage > 0) projectile.addTag(TAG_EXTRA_DAMAGE_PREFIX + Math.round(def.extraImpactDamage + state.damageBoost));
        if (state.eternal) {
            projectile.addTag(TAG_ETERNAL);
        } else {
            projectile.addTag(TAG_LIFETIME_PREFIX + (projectile instanceof PrimedTnt && def.option("fuse",0)>0 ? def.option("fuse",0) : adjustedLifetime(def, state)));
        }
        switch (def.mode) {
            case PERIODIC -> projectile.addTag(FlightRune.PERIOD);
            case COLLISION -> projectile.addTag(TAG_TRIGGER_COLLISION);
            case TIMER -> {
                projectile.addTag(TAG_TRIGGER_TIMER);
                projectile.addTag(TAG_TIMER_PREFIX + timer(def, state));
            }
            case EXPIRE -> projectile.addTag(TAG_TRIGGER_EXPIRE);
            case NONE -> {
            }
        }
        if (def.mode != TriggerMode.NONE) {
            projectile.addTag(TAG_PAYLOAD_RUNES_PREFIX + encodePayloadRunes(state.payloadRunes));
            projectile.addTag(TAG_PACKED);
            TrueNames.pack(projectile, state);
        }
        TrueNames.gravity(projectile, state, def);
        FlightRune.launch(projectile, state.caster, state.flight, state.focus, adjustedLifetime(def, state), state.triggered);
    }

    public static void releaseStoredSpell(Entity source) {
        releaseStoredSpell(source, false);
    }

    public static void releaseStoredSpell(Entity source, boolean allowRepeat) {
        releaseStoredSpell(source, allowRepeat, source.position().add(0, source.getBbHeight() * 0.5, 0));
    }

    public static void releaseStoredSpell(Entity source, boolean allowRepeat, Vec3 origin) {
        if (source.level().isClientSide() || (!allowRepeat && source.getTags().contains(TAG_TRIGGER_RELEASED))) {
            return;
        }
        boolean packed = source.getTags().contains(TAG_PACKED);
        List<ResourceLocation> payloadRunes = decodePayloadRunes(tagValue(source, TAG_PAYLOAD_RUNES_PREFIX, ""));
        if (packed && !hasSpellRune(payloadRunes)) return;
        // Older carriers may only have a projectile kind, or an unexpanded suffix.
        if (!packed) payloadRunes = RuneProgram.expand(payloadRunes, null);
        Entity owner = source instanceof TraceableEntity traceable ? traceable.getOwner() : null;
        if (owner == null && source.level() instanceof ServerLevel server) {
            owner = casterUuid(source).map(server::getEntity).orElse(null);
        }
        if (!(owner instanceof LivingEntity livingOwner)) {
            return;
        }
        if (!allowRepeat) {
            source.addTag(TAG_TRIGGER_RELEASED);
        }
        if (!source.isInvisible()) SpellVfx.triggerRelease(source, origin);
        CastState state = new CastState();
        state.triggered = true;
        state.progress=SpellProgress.child(source,livingOwner);
        state.names = TrueNames.unpack(source);
        state.inscribed = source.getTags().contains("ps_inscribed");
        TrueNames.inherit(source, state);
        state.enchantments = SpellEnchantments.read(source);
        state.split = 1;
        state.homingRange = Homing.range(source);
        state.targetId = Homing.target(source);
        state.lockRange = Homing.lockRange(source);
        state.noGravity = source.getTags().contains(TAG_NO_GRAVITY);
        state.phasing = source.getTags().contains(TAG_PHASING);
        state.piercing = source.getTags().contains(TAG_PIERCING);
        state.harmless = source.getTags().contains(TAG_HARMLESS);
        state.noBlast = source.getTags().contains(TAG_NO_BLAST);
        state.trueStrike = source.getTags().contains(TAG_TRUE_STRIKE);
        state.purify = source.getTags().contains(TAG_PURIFY);
        state.illuminate = source.getTags().contains(TAG_ILLUMINATE);
        state.eternal = source.getTags().contains(TAG_ETERNAL) && !source.getTags().contains(FlightRune.PERIOD);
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
        if (source.getTags().contains(TAG_TRIGGER_HASTE)) state.statusEffects.add("haste");
        state.effectAmp = intTagValue(source, TAG_EFFECT_AMP_PREFIX, 0);
        state.effectDurationTicks = intTagValue(source, TAG_EFFECT_DURATION_PREFIX, 1200);
        for (String tag : source.getTags()) {
            if (tag.startsWith(TAG_STATUS_EFFECT_PREFIX)) {
                state.statusEffects.add(tag.substring(TAG_STATUS_EFFECT_PREFIX.length()));
            }
        }
        Vec3 direction = source.getDeltaMovement().lengthSqr() > 1.0E-4 ? source.getDeltaMovement().normalize() : FlightRune.aim(source, livingOwner);
        try (var visualBudget = SpellVfx.beginCast()) {
            if (payloadRunes.isEmpty()) {
                String payload = tagValue(source, TAG_PAYLOAD_PREFIX, "spark");
                var base = RuneCatalog.base(payload);
                if (base != null) castProjectile(source.level(), livingOwner, origin, direction, state, base);
            } else {
                castRuneProgram(source.level(), livingOwner, payloadRunes, origin, direction, state);
            }
        }
        if (state.projectilesCast > 0) SpellProgress.triggered(source,livingOwner,state.progress);
    }

    public static void applyHitEffects(StaffData data, LivingEntity living, int effectAmp) {
        CastState state = new CastState();
        for (ResourceLocation rune : data.runes()) {
            var rule = ModifierRuneItem.ruleOf(rune);
            if (rule != null) rule.action().accept(state);
        }
        state.effectAmp = effectAmp;
        applyHitEffects(state, living);
    }

    public static void applyHitEffectsFromTags(Entity projectile, LivingEntity living) {
        CastState state = new CastState();
        TrueNames.inherit(projectile,state);
        state.triggerBurn = projectile.getTags().contains(TAG_TRIGGER_BURN);
        if (projectile.getTags().contains(TAG_TRIGGER_HASTE)) state.statusEffects.add("haste");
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
        if (state.purify && !skipHitEffect(state, living, false)) {
            int category = state.option("cleanse",0);
            if (category==0) living.removeAllEffects();
            else for (var effect : java.util.List.copyOf(living.getActiveEffects())) {
                if (effect.getEffect().value().getCategory()==(category==1
                        ? net.minecraft.world.effect.MobEffectCategory.HARMFUL
                        : net.minecraft.world.effect.MobEffectCategory.BENEFICIAL))
                    living.removeEffect(effect.getEffect());
            }
        }
        if (state.triggerBurn && !skipHitEffect(state, living, true)) {
            int ticks = state.option("burnTime",1200) + state.effectDurationTicks - 1200;
            if (state.options.contains("burnTime")) living.setRemainingFireTicks(Math.max(living.getRemainingFireTicks(), ticks));
            else living.igniteForSeconds(Math.max(1, ticks / 20));
        }
        var seen = new java.util.HashSet<String>();
        for (String effect : state.statusEffects) {
            var rows = state.options.getList("status/" + effect, net.minecraft.nbt.Tag.TAG_COMPOUND);
            if (rows.isEmpty()) applyStatus(state,living,effect,null);
            else if (seen.add(effect)) for (int i=0; i<rows.size(); i++) applyStatus(state,living,effect,rows.getCompound(i));
        }
    }

    private static void applyStatus(CastState state, LivingEntity hit, String effect, CompoundTag row) {
        int chance = TrueNames.get(row,"chance",100);
        if (chance < 100 && hit.getRandom().nextInt(100) >= chance) return;
        int recipient = TrueNames.get(row,"receiver",0);
        if (recipient != 1) applyTo(state,hit,effect,row);
        if (recipient != 0 && state.casterUuid != null && hit.level() instanceof ServerLevel server
                && server.getEntity(state.casterUuid) instanceof LivingEntity caster && (caster != hit || recipient == 1))
            applyTo(state,caster,effect,row);
    }

    private static void applyTo(CastState state, LivingEntity living, String effect, CompoundTag row) {
        if (skipHitEffect(state,living,isNegativeEffect(effect))) return;
        Holder<MobEffect> mobEffect = RuneCatalog.effect(effect);
        if (mobEffect == null) return;
        int amp = Math.clamp(TrueNames.get(row,"statusLevel",1)-1 + state.effectAmp,0,255);
        if (mobEffect == MobEffects.HEAL || mobEffect == MobEffects.HARM) {
            float before=living.getHealth();
            mobEffect.value().applyInstantenousEffect(null,null,living,Math.min(amp,20),1.0D);
            if (mobEffect==MobEffects.HEAL && living.getHealth()>before && state.casterUuid!=null
                    && !living.getUUID().equals(state.casterUuid) && living.level() instanceof ServerLevel server)
                StaffProgress.give(server.getServer().getPlayerList().getPlayer(state.casterUuid),"heal");
        } else {
            int ticks = Math.max(1, TrueNames.get(row,"statusTime",1200) + state.effectDurationTicks - 1200);
            var old = living.getEffect(mobEffect);
            if (old != null) switch (TrueNames.get(row,"refresh",0)) {
                case 1 -> ticks = old.isInfiniteDuration() ? -1 : Math.min(1728000,ticks + old.getDuration());
                case 2 -> living.removeEffect(mobEffect);
            }
            living.addEffect(new MobEffectInstance(mobEffect,ticks,amp));
        }
    }

    private static void markRefineTarget(CastState state, LivingEntity living) {
        if (state.refine && !(state.guardsCaster() && living.getUUID().equals(state.casterUuid))) {
            refine(living,state.option("xpRate",2),state.option("keepLoot",0));
        }
    }

    public static void refine(LivingEntity target,int rate,int loot) {
        target.addTag(TAG_REFINED_TARGET);
        var data = target.getPersistentData();
        if (rate==2) data.remove("ps_xp"); else data.putInt("ps_xp",rate);
        if (loot==0) data.remove("ps_keep"); else data.putBoolean("ps_keep",true);
    }

    public static void summonLightning(ServerLevel level, Vec3 position) {
        summonLightning(level, position, null);
    }

    public static void summonLightning(ServerLevel level, Vec3 position, UUID protectedCaster) {
        SpellVfx.lightning(level, position);
        var lightning = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(level);
        if (lightning != null) {
            SpellGuard.mark(lightning, protectedCaster, false);
            lightning.moveTo(position.x, position.y, position.z);
            level.addFreshEntity(lightning);
        }
    }

    /** Each summon shot can spawn a creature only once, even on repeated contact. */
    public static void summonOnImpact(Entity source, HitResult hit) {
        if (!(source.level() instanceof ServerLevel server)) return;
        String key = tagValue(source, TAG_SPAWN_ENTITY_PREFIX, "");
        if (key.isEmpty() || !source.removeTag(TAG_SPAWN_ENTITY_PREFIX + key)) return;
        casterUuid(source).ifPresent(owner -> SurvivalSummons.summon(server, owner, key, hit.getLocation(),
                hit instanceof BlockHitResult block ? block.getDirection() : null, TrueNames.snapshot(source),
                SpellGuard.protectedCaster(source) != null, SpellGuard.isolated(source)));
    }

    private static boolean skipHitEffect(CastState state, LivingEntity living, boolean negativeOnly) {
        if (living.getUUID().equals(state.casterUuid))
            return state.selfIsolation || (state.selfProtection && negativeOnly);
        return negativeOnly && living instanceof Player victim && living.level() instanceof ServerLevel level
                && level.getEntity(state.casterUuid) instanceof Player caster && !caster.canHarmPlayer(victim);
    }

    private static boolean isNegativeEffect(String effect) {
        var holder = RuneCatalog.effect(effect);
        return holder != null && holder.value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL;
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

    static boolean isSpellRune(ResourceLocation id) {
        return GreekCopies.spell(id) != null;
    }

    // Adjacent modifiers feed one cast. A later spell or a trigger payload can have its own rank.
    private static RuneCost installedCost(List<ResourceLocation> runes) {
        return installedCost(runes,null);
    }

    private static RuneCost installedCost(List<ResourceLocation> runes, CompoundTag settings) {
        int slot=0;
        int mana = 0, chant = 0, range = 0;
        RuneCost tracking = RuneCost.FREE;
        for (var id : runes) {
            slot++;
            var rune = RuneItem.find(id);
            if (rune == null || !rune.available()) continue;
            var name = TrueNames.at(settings,slot-1);
            if (!TrueNames.enabled(name)) continue;
            var cost = rune.cost();
            if (name != null) cost = new RuneCost(cost.mana(),TrueNames.get(name,"chant",cost.chantTicks()));
            if (rune instanceof ModifierRuneItem modifier
                    && modifier.rule().directive() == ModifierRule.Directive.HOMING) {
                int radius = TrueNames.get(name,"homing",modifier.rule().value());
                if (radius <= range) continue;
                range = radius;
                mana -= tracking.mana();
                chant -= tracking.chantTicks();
                tracking = cost;
            } else if (rune instanceof SpellRuneItem) {
                range = 0;
                tracking = RuneCost.FREE;
            }
            mana += cost.mana();
            chant += cost.chantTicks();
        }
        return new RuneCost(mana, chant);
    }

    static int adjustedLifetime(ProjectileDef def, CastState state) {
        return adjustedLifetime(def.lifetimeTicks, state);
    }

    static int adjustedLifetime(int baseTicks, CastState state) {
        // Each extension contributes one original lifetime, irrespective of rune order.
        long ticks = baseTicks * (1L + state.lifetimeExtensions) + state.lifetimeOffsetTicks;
        return Math.clamp(ticks, 10, 72000);
    }

    private static Vec3 elevate(Vec3 v, double degrees) {
        var right = v.cross(Math.abs(v.y) > .999 ? new Vec3(0,0,1) : new Vec3(0,1,0)).normalize();
        double a = Math.toRadians(degrees);
        return v.scale(Math.cos(a)).add(right.cross(v).scale(Math.sin(a))).normalize();
    }

    static Vec3 inscriptionSpread(Vec3 v, int i, int count, double spread, int pattern) {
        if (count <= 1 || pattern == 3) return v.normalize();
        if (pattern == 1) {
            double angle = Math.toRadians((i - (count - 1) * .5) * SPLIT_STEP_DEGREES * spread);
            Vec3 right = v.cross(Math.abs(v.y) > .999 ? new Vec3(0,0,1) : new Vec3(0,1,0)).normalize();
            return v.scale(Math.cos(angle)).add(right.scale(Math.sin(angle))).normalize();
        }
        if (pattern == 2) return v.yRot((float)(Math.TAU * i / count));
        return spread(v, i, count, spread);
    }

    static int timer(ProjectileDef def, CastState state) {
        int ticks = def.option("timer", 0);
        return ticks > 0 ? ticks : Math.max(20, adjustedLifetime(def, state) * def.option("timerRatio",50) / 100);
    }

    private static Vec3 spread(Vec3 view, int index, int total, double spreadModifier) {
        if (total <= 1) {
            return view.normalize();
        }
        double angle = (index - (total - 1) / 2.0D) * SPLIT_STEP_DEGREES * spreadModifier * Mth.DEG_TO_RAD;
        Vec3 forward = view.normalize();
        Vec3 upSeed = Math.abs(forward.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = forward.cross(upSeed).normalize();
        Vec3 up = right.cross(forward).normalize();
        double ringAngle = index * Math.PI * (3.0D - Math.sqrt(5.0D));
        double radius = total <= 2 ? 1.0D : Math.sqrt((index + 0.5D) / total);
        Vec3 offset = right.scale(Math.cos(ringAngle) * radius).add(up.scale(Math.sin(ringAngle) * radius));
        return forward.scale(Math.cos(angle)).add(offset.scale(Math.sin(angle))).normalize();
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

    static double getProjectileSpeed(double base, CastState state) {
        return Mth.clamp(base + state.speedBoost, base == 0 ? 0 : 0.15D, 4.0D);
    }

    private static EntityHitResult rayTraceLiving(LivingEntity caster, Vec3 start, Vec3 end) {
        return rayTraceLiving(caster, start, end, java.util.Set.of());
    }

    private static EntityHitResult rayTraceLiving(LivingEntity caster, Vec3 start, Vec3 end,
                                                  java.util.Set<LivingEntity> crossed) {
        Level level = caster.level();
        AABB search = new AABB(start, end).inflate(1.0);
        return closestLiving(caster, start, end, crossed, level.getEntities((Entity) null, search, Entity::isPickable));
    }

    static EntityHitResult closestLiving(LivingEntity caster, Vec3 start, Vec3 end,
                                         java.util.Set<LivingEntity> crossed, List<Entity> candidates) {
        EntityHitResult best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : candidates) {
            LivingEntity living = resolveLivingHit(entity);
            if (living == null || !living.isAlive() || living.isSpectator() || crossed.contains(living)) {
                continue;
            }
            // Skip the outgoing segment from inside the caster, but allow re-entry and remote casts.
            if (living == caster && entity.getBoundingBox().contains(start)) continue;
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

    public enum TriggerMode {
        NONE, COLLISION, TIMER, EXPIRE, PERIODIC;

        public boolean derived() { return this != NONE && this != PERIODIC; }

        Item material(Item expiry) {
            return switch (this) {
                case COLLISION -> ContentRules.INSTANCE.collisionIngredient();
                case TIMER -> ContentRules.INSTANCE.timerIngredient();
                case EXPIRE -> expiry;
                default -> throw new IllegalStateException("Not a derived rune: " + this);
            };
        }
    }

    @FunctionalInterface
    public interface Shot {
        void fire(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def);
    }

    @FunctionalInterface
    public interface OpenField {
        boolean open(ServerLevel level, LivingEntity caster, Vec3 eye, Vec3 view, CastState state);
    }

    public record Ritual(String milestone) {}

    public record Field(boolean silent, String message, java.util.function.BiPredicate<ServerLevel, UUID> active, OpenField open) {}

    public record ProjectileDef(String kind, TriggerMode mode, float damage, double speed, int lifetimeTicks,
                                double spreadModifier, float extraImpactDamage, float radius, Shot shot,
                                boolean periodic, Field field, String creature, Ritual ritual, Integer gravityOverride, CompoundTag edits) {
        int option(String k, int fallback) { return TrueNames.get(edits, k, fallback); }
        public ProjectileDef(String kind, TriggerMode mode, float damage, double speed, int lifetimeTicks,
                             double spreadModifier, float extraImpactDamage, float radius, Shot shot,
                             boolean periodic, Field field, String creature, Ritual ritual) {
            this(kind,mode,damage,speed,lifetimeTicks,spreadModifier,extraImpactDamage,radius,shot,
                    periodic,field,creature,ritual,null,null);
        }
        // Farsight can guide a saber, but cannot extend its reach or a reflected segment.
        public static final int SABER_RANGE = 5;

        private double rayRange(CastState state) {
            return option("reach", "lightsaber".equals(kind) ? SABER_RANGE : (int)state.rayRange);
        }

        static ProjectileDef shot(String kind, float damage, double speed, int ticks, double spread, float extra,
                                  float radius, Shot shot, boolean periodic) {
            return new ProjectileDef(kind, TriggerMode.NONE, damage, speed, ticks, spread, extra, radius,
                    shot, periodic, null, null, null);
        }

        static ProjectileDef field(String kind, float damage, double speed, int ticks, double spread, float extra,
                                   float radius, Field field) {
            return new ProjectileDef(kind, TriggerMode.NONE, damage, speed, ticks, spread, extra, radius,
                    null, false, field, null, null);
        }

        static ProjectileDef summon(String key, Ritual ritual, double speed, int lifetime) {
            return new ProjectileDef("spawn_" + key, TriggerMode.NONE, 0, speed, lifetime, 1, 0, 0,
                    StaffCasting::castSummon, true, null, key, ritual);
        }

        public String type() {
            return mode.derived() ? kind + "_" + mode.name().toLowerCase(java.util.Locale.ROOT) : kind;
        }

        public ProjectileDef withMode(TriggerMode newMode) {
            if (newMode == mode) return this;
            return new ProjectileDef(kind, newMode, damage, speed, lifetimeTicks, spreadModifier, extraImpactDamage,
                    radius, shot, periodic, field, creature, ritual, gravityOverride, edits);
        }
    }

    private static void castSummon(Level level, LivingEntity caster, CastState state, Vec3 eye, Vec3 view, ProjectileDef def) {
        if (level.isClientSide()) return;
        var bolt = new MagicBoltProjectile(caster, level);
        bolt.setPos(eye.add(view.scale(.5)).add(0, -.1, 0));
        bolt.shoot(view.x, view.y, view.z, (float) getProjectileSpeed(def.speed, state), 0);
        bolt.setSummonVariant(true);
        tagProjectile(bolt, state, def);
        launch(bolt, state, def);
    }

    public static final class CastState {
        int mana, storedMana;
        int projectilesCast;
        boolean inscribed, overLimit;
        SpellProgress.Layer progress;
        int cooldownReduceTicks;
        SpellEnchantments enchantments = SpellEnchantments.NONE;
        float damageBoost;
        int effectAmp;
        int effectDurationTicks = 1200;
        int lifetimeExtensions;
        int lifetimeOffsetTicks;
        double speedBoost;
        int split = 1;
        final List<StaffTargeting.Aim> aims;
        int targetDirectionIndex;
        final double rayRange;
        boolean triggerBurn;
        int homingRange;
        UUID targetId;
        double lockRange;
        boolean phasing;
        boolean piercing;
        boolean noGravity;
        boolean gravity;
        boolean hover;
        boolean harmless;
        boolean noBlast;
        boolean trueStrike;
        boolean purify;
        boolean illuminate;
        boolean eternal;
        boolean delegate;
        int delegateRange;
        boolean refine;
        boolean teleport;
        boolean repel;
        boolean orbit;
        int orbitRange;
        boolean magicEater;
        boolean worldHeart;
        boolean localHeart, localPhase;
        boolean lightningRing;
        boolean selfIsolation;
        boolean selfProtection;

        boolean guardsCaster() { return selfProtection || selfIsolation; }
        UUID protectedCaster() { return guardsCaster() ? casterUuid : null; }

        final CompoundTag options = new CompoundTag();
        CompoundTag names, periodSettings, fieldSettings;
        int pattern, rearAngle = 180;
        int option(String key, int fallback) { return TrueNames.get(options, key, fallback); }
        int field(String key, int fallback) { return TrueNames.get(fieldSettings, key, fallback); }
        Integer gravityOverride;
        int payloadStart;
        List<ResourceLocation> payloadRunes = List.of();
        boolean triggered;
        boolean periodic;
        final java.util.EnumSet<FlightRune> flight = java.util.EnumSet.noneOf(FlightRune.class);
        Vec3 focus;
        LivingEntity caster;
        int rayMana;
        Vec3 firstVisualDirection;
        Vec3 saberOutward = Vec3.ZERO;
        UUID casterUuid = new UUID(0L, 0L);
        final List<ProjectileDef> releasedTypes = new ArrayList<>();
        final List<String> statusEffects = new ArrayList<>();

        CastState() {
            this(0, List.of(), StaffTargeting.BASE_CAST_RANGE);
        }

        CastState(int mana, List<StaffTargeting.Aim> aims, double rayRange) {
            this.mana = Math.max(0, mana);
            this.aims = aims;
            this.rayRange = Mth.clamp(rayRange, 1.0D, 96.0D);
        }

        Vec3 nextTargetDirection(Vec3 fallback) {
            if (aims.isEmpty()) return fallback;
            var aim = aims.get(targetDirectionIndex++ % aims.size());
            targetId = aim.target();
            lockRange = rayRange;
            return aim.direction();
        }
    }
}
