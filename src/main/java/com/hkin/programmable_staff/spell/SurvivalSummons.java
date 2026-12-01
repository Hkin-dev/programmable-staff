package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;

public final class SurvivalSummons {
    private static final String PROJECTION = "programmable_staff_summon_projection";
    private static final String SUMMONS = "programmable_staff_live_summons";
    private static final int MAX_ACTIVE = 6;

    private SurvivalSummons() {}

    public static boolean isProjection(Entity entity) {
        return entity.getTags().contains(PROJECTION);
    }

    public static void summon(ServerLevel level, UUID ownerId, String key, Vec3 position) {
        if (ownerId == null || !(level.getPlayerByUUID(ownerId) instanceof ServerPlayer owner)
                || owner.isSpectator()) return;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE
                .getOptional(ResourceLocation.withDefaultNamespace(key)).orElse(null);
        if (type == null) return;
        if (owner.getAbilities().instabuild) {
            Entity mob = type.create(level);
            if (mob != null) add(level, mob, position);
            return;
        }
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(position))
                || owner.distanceToSqr(position) > 96.0 * 96.0) return;

        String milestone = switch (key) {
            case "ender_dragon" -> "end/kill_dragon";
            case "wither" -> "nether/create_beacon";
            default -> null;
        };
        if (milestone != null) {
            var advancement = level.getServer().getAdvancements().get(ResourceLocation.withDefaultNamespace(milestone));
            if (advancement == null || !owner.getAdvancements().getOrStartProgress(advancement).isDone()) {
                owner.displayClientMessage(Component.translatable("message.programmable_staff.summon_milestone"), true);
                return;
            }
        }

        long tick = level.getGameTime();
        long[] active = Arrays.stream(owner.getPersistentData().getLongArray(SUMMONS))
                .filter(until -> until > tick).limit(MAX_ACTIVE).toArray();
        if (active.length >= MAX_ACTIVE) {
            owner.displayClientMessage(Component.translatable("message.programmable_staff.summon_limit"), true);
            return;
        }

        Item charge = BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "rune_spawn_" + key)).orElse(null);
        ItemStack reserve = ItemStack.EMPTY;
        if (charge != null) {
            for (int index = 0; index < owner.getInventory().getContainerSize(); index++) {
                ItemStack stack = owner.getInventory().getItem(index);
                if (stack.is(charge)) {
                    reserve = stack;
                    break;
                }
            }
        }
        if (reserve.isEmpty()) {
            owner.displayClientMessage(Component.translatable("message.programmable_staff.summon_charge"), true);
            return;
        }

        Entity projection;
        if (milestone == null) {
            projection = type.create(level);
        } else {
            ArmorStand marker = EntityType.ARMOR_STAND.create(level);
            if (marker == null) return;
            marker.setInvisible(true);
            marker.setItemSlot(EquipmentSlot.HEAD, new ItemStack(
                    key.equals("ender_dragon") ? Items.DRAGON_HEAD : Items.WITHER_SKELETON_SKULL));
            projection = marker;
        }
        if (projection == null) return;
        if (projection instanceof Mob mob) mob.setNoAi(true);
        projection.setInvulnerable(true);
        projection.setNoGravity(true);
        projection.noPhysics = true;
        projection.setSilent(true);
        projection.setGlowingTag(true);
        projection.addTag(PROJECTION);
        projection.getPersistentData().putUUID("owner", ownerId);
        long expires = tick + (milestone == null ? 300 : 160);
        projection.getPersistentData().putLong("expires", expires);
        projection.getPersistentData().putLong("strike", tick + 20);
        projection.getPersistentData().putBoolean("boss", milestone != null);
        if (!add(level, projection, position)) return;
        reserve.shrink(1);
        owner.getInventory().setChanged();
        active = Arrays.copyOf(active, active.length + 1);
        active[active.length - 1] = expires;
        owner.getPersistentData().putLongArray(SUMMONS, active);
    }

    private static boolean add(ServerLevel level, Entity entity, Vec3 position) {
        entity.moveTo(position.x, position.y, position.z, level.random.nextFloat() * 360.0F, 0.0F);
        if (!level.addFreshEntity(entity)) return false;
        SpellVfx.summoned(level, position.add(0.0, 0.15, 0.0));
        return true;
    }

    public static void tickProjection(EntityTickEvent.Pre event) {
        Entity projection = event.getEntity();
        if (!(projection.level() instanceof ServerLevel level) || !isProjection(projection)) return;
        event.setCanceled(true);
        var data = projection.getPersistentData();
        long tick = level.getGameTime();
        if (tick >= data.getLong("expires") || !data.hasUUID("owner")
                || !(level.getPlayerByUUID(data.getUUID("owner")) instanceof ServerPlayer owner)) {
            projection.discard();
            return;
        }
        if (tick < data.getLong("strike")) return;
        data.putLong("strike", tick + 20);
        if (!owner.isAlive() || owner.isSpectator() || owner.distanceToSqr(projection) > 96.0 * 96.0) {
            projection.discard();
            return;
        }
        boolean boss = data.getBoolean("boss");
        level.getEntitiesOfClass(Mob.class, projection.getBoundingBox().inflate(boss ? 5.0 : 3.0),
                        mob -> mob instanceof Enemy && mob.isAlive() && !isProjection(mob) && !owner.isAlliedTo(mob))
                .stream().min(Comparator.comparingDouble(projection::distanceToSqr)).ifPresent(mob -> {
                    mob.hurt(level.damageSources().indirectMagic(projection, owner), boss ? 6.0F : 2.0F);
                    SpellVfx.summoned(level, mob.position());
                });
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (isProjection(event.getTarget())) event.setCanceled(true);
    }

    public static void onInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (isProjection(event.getTarget())) event.setCanceled(true);
    }
}

