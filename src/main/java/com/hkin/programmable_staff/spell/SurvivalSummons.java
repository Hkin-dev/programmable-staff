package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.event.StaffProgress;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.UUID;

public final class SurvivalSummons {
    private static final String PROJECTION = "programmable_staff_summon_projection";

    private SurvivalSummons() {}

    public static boolean isProjection(Entity entity) {
        return entity.getTags().contains(PROJECTION);
    }

    // One independent roll after vanilla loot generation. Looting and killer type do not affect it.
    public static void addRuneDrop(LivingDropsEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
        if (!id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return;
        var rune = RuneCatalog.summonRune(id.getPath());
        if (rune == null || !rune.available() || victim.getRandom().nextInt(RuneCatalog.summonDropDenominator()) != 0) return;
        var drop = new ItemEntity(level, victim.getX(), victim.getY(), victim.getZ(), new ItemStack(rune));
        StaffProgress.natural(drop);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    public static void summon(ServerLevel level, UUID ownerId, String key, Vec3 position) {
        summon(level, ownerId, key, position, null);
    }

    static void summon(ServerLevel level, UUID ownerId, String key, Vec3 hit, Direction face) {
        summon(level,ownerId,key,hit,face,null);
    }

    static void summon(ServerLevel level, UUID ownerId, String key, Vec3 hit, Direction face, net.minecraft.nbt.CompoundTag options) {
        summon(level, ownerId, key, hit, face, options, false, false);
    }

    static void summon(ServerLevel level, UUID ownerId, String key, Vec3 hit, Direction face,
                       net.minecraft.nbt.CompoundTag options, boolean guarded, boolean isolated) {
        if (ownerId == null || !(level.getPlayerByUUID(ownerId) instanceof ServerPlayer owner)
                || owner.isSpectator()) return;
        var rune = RuneCatalog.summonRune(key);
        if (rune == null || !rune.available()) return;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE
                .getOptional(ResourceLocation.withDefaultNamespace(key)).orElse(null);
        if (type == null) return;

        // Place the whole body outside the struck face, including wide mobs and ceiling hits.
        Vec3 position = hit;
        if (face != null) {
            double offset = switch (face) {
                case UP -> 0;
                case DOWN -> type.getHeight();
                default -> type.getWidth() * .5;
            };
            position = hit.relative(face, offset + .001);
        }
        if (!owner.getAbilities().instabuild) {
            if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(position))
                    || owner.distanceToSqr(hit) > 96.0 * 96.0) return;
            var ritual = rune.definition().ritual();
            if (ritual != null) {
                var advancement = level.getServer().getAdvancements().get(ResourceLocation.withDefaultNamespace(ritual.milestone()));
                if (advancement == null || !owner.getAdvancements().getOrStartProgress(advancement).isDone()) {
                    owner.displayClientMessage(Component.translatable("message.programmable_staff.summon_milestone"), true);
                    return;
                }
            }
        }

        int count = rune.definition().ritual() == null ? Math.clamp(TrueNames.get(options,"summons",1),1,8) : 1;
        double space = TrueNames.get(options,"spacing",20)/10.;
        for (int i=0; i<count; i++) {
            double angle = Math.TAU*i/count;
            double y = TrueNames.get(options,"height",0)/10.;
            Vec3 point = position.add(0,y,0);
            if (count > 1) point = switch (TrueNames.get(options,"formation",0)) {
                case 1 -> point.add((i-(count-1)*.5)*space,0,0);
                case 2 -> point.add((i%3-1)*space,0,(i/3-1)*space);
                default -> point.add(Math.cos(angle)*space,0,Math.sin(angle)*space);
            };
            if (!level.hasChunkAt(BlockPos.containing(point)) || !level.isInWorldBounds(BlockPos.containing(point))) continue;
            if (!owner.getAbilities().instabuild && !level.getWorldBorder().isWithinBounds(BlockPos.containing(point))) continue;
            place(level,owner,type,point,options,guarded,isolated);
        }
    }

    private static void place(ServerLevel level, ServerPlayer owner, EntityType<?> type, Vec3 position,
                              net.minecraft.nbt.CompoundTag options, boolean guarded, boolean isolated) {
        // Use vanilla spawn initialization (equipment, attributes, variants and passengers).
        var mob = type.create(level, null, BlockPos.containing(position), MobSpawnType.MOB_SUMMONED, false, false);
        if (mob == null) return;
        int yaw = TrueNames.get(options,"facing",-1);
        mob.moveTo(position, yaw < 0 ? mob.getYRot() : yaw, mob.getXRot());
        if (mob instanceof net.minecraft.world.entity.LivingEntity living) {
            var max = living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (max != null && TrueNames.get(options,"health",10) != 10) {
                max.setBaseValue(max.getBaseValue()*TrueNames.get(options,"health",10)/10.);
                living.setHealth(living.getMaxHealth());
            }
        }
        if (guarded) {
            // Include jockeys. Ownership must survive saving and reloading the summon.
            mob.getSelfAndPassengers().forEach(e -> {
                SpellGuard.mark(e, owner.getUUID(), isolated);
                e.addTag("ps_summon_watch");
                e.getPersistentData().putUUID("ps_guard", owner.getUUID());
            });
        }
        if (TrueNames.get(options,"friendly",0)!=0 || TrueNames.get(options,"stay",0)>0)
            mob.addTag("ps_summon_watch");
        if (TrueNames.get(options,"friendly",0)!=0) mob.getPersistentData().putUUID("ps_guard",owner.getUUID());
        int stay = TrueNames.get(options,"stay",0);
        if (stay > 0) mob.getPersistentData().putLong("ps_expiry",level.getGameTime()+stay);
        if (level.tryAddFreshEntityWithPassengers(mob)) {
            StaffProgress.give(owner,"summon");
            SpellVfx.summoned(level, position.add(0.0, 0.15, 0.0));
        }
    }

    // Existing saves can contain frozen, invulnerable projections from earlier versions.
    public static void discardLegacyProjection(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level() instanceof ServerLevel && entity.getTags().contains("ps_summon_watch") && entity instanceof net.minecraft.world.entity.Mob mob) {
            var tag = mob.getPersistentData();
            if (tag.contains("ps_expiry") && mob.level().getGameTime() >= tag.getLong("ps_expiry")) {
                event.setCanceled(true);
                mob.discard();
                return;
            }
            if (mob.getTarget()!=null && tag.hasUUID("ps_guard") && mob.getTarget().getUUID().equals(tag.getUUID("ps_guard")))
                mob.setTarget(null);
        }
        if (entity.level() instanceof ServerLevel && isProjection(entity)) {
            event.setCanceled(true);
            entity.discard();
        }
    }
}
