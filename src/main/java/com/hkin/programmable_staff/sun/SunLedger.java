package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** The Overworld owns both skies and the delivery queue. A transfer mutates a body in place. */
final class SunLedger extends SavedData {
    private static final SavedData.Factory<SunLedger> FACTORY = new SavedData.Factory<>(SunLedger::new, SunLedger::load);
    private static final String KEY = "programmable_staff_suns";
    final List<CultivatedStar> stars = new ArrayList<>();
    final Set<UUID> crowned = new HashSet<>();
    final Set<UUID> hidden = new HashSet<>();
    private final Map<UUID, EnumSet<SunStep>> pending = new HashMap<>();
    private final Map<UUID, EnumSet<SunStep>> rewards = new HashMap<>();
    int impacts;
    int activeTerrainStars; // Recounted each tick, shared across dimensions.
    boolean sync;

    static SunLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    void changed() {
        setDirty();
        sync = true;
    }

    void award(CultivatedStar star, SunStep step) {
        for (var id : star.members) award(id, step);
    }

    void award(UUID id, SunStep step) {
        if (id == null) return;
        if (pending.computeIfAbsent(id, k -> EnumSet.noneOf(SunStep.class)).add(step)) setDirty();
    }

    static ServerPlayer player(MinecraftServer server, UUID id) {
        var result = server.getPlayerList().getPlayer(id);
        if (result != null) return result;
        for (var level : server.getAllLevels())
            if (level.getPlayerByUUID(id) instanceof ServerPlayer p) return p;
        return null;
    }

    static ServerPlayer builder(ServerLevel level, CultivatedStar star) {
        for (var id : star.members) {
            if (level.getPlayerByUUID(id) instanceof ServerPlayer p && (p.isAlive() || star.wave != null || star.phase == CultivatedStar.Phase.FLASH)
                    && !p.isSpectator() && p.mayBuild()) return p;
        }
        return null;
    }

    void deliver(MinecraftServer server) {
        if (pending.isEmpty() && rewards.isEmpty()) return;
        for (var it = pending.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var p = player(server, entry.getKey());
            if (p == null) continue;
            entry.getValue().removeIf(step -> {
                var advancement = server.getAdvancements().get(step.id);
                if (advancement == null) return false;
                var progress = p.getAdvancements();
                if (!progress.getOrStartProgress(advancement).isDone()
                        && progress.award(advancement, "found") && step.reward != null) {
                    rewards.computeIfAbsent(p.getUUID(), k -> EnumSet.noneOf(SunStep.class)).add(step);
                }
                if (step == SunStep.CROWN && crowned.add(p.getUUID())) changed();
                setDirty();
                return true;
            });
            if (entry.getValue().isEmpty()) it.remove();
        }
        for (var it = rewards.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var p = player(server, entry.getKey());
            if (p == null || !p.isAlive() || p.isSpectator()) continue;
            entry.getValue().removeIf(step -> {
                var stack = new ItemStack(ModItems.ref(step.reward).get());
                // Creative inventory insertion can silently void an item if the inventory is full.
                var inventory = p.getInventory();
                if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(stack) < 0) {
                    if (p.tickCount % 80 == 0) p.displayClientMessage(Component.translatable("sun.programmable_staff.full"), true);
                    return false;
                }
                if (!inventory.add(stack)) return false;
                p.inventoryMenu.broadcastChanges();
                setDirty();
                return true;
            });
            if (entry.getValue().isEmpty()) it.remove();
        }
    }

    void checkBalance() {
        boolean sun = false, dark = false;
        for (var body : stars) if (body.stable) {
            sun |= body.phase == CultivatedStar.Phase.SUN && body.dimension == ServerLevel.OVERWORLD;
            dark |= body.phase == CultivatedStar.Phase.DARK && body.dimension == ServerLevel.NETHER;
        }
        if (sun && dark) for (var body : stars) if (body.stable) award(body, SunStep.CROWN);
    }

    private static ListTag people(Set<UUID> set) {
        var list = new ListTag();
        for (var id : set) list.add(NbtUtils.createUUID(id));
        return list;
    }

    private static ListTag saveQueue(Map<UUID, EnumSet<SunStep>> queue) {
        var list = new ListTag();
        queue.forEach((id, steps) -> {
            var entry = new CompoundTag();
            entry.putUUID("Player", id);
            var keys = new ListTag();
            steps.forEach(step -> keys.add(StringTag.valueOf(step.name())));
            entry.put("Steps", keys);
            list.add(entry);
        });
        return list;
    }

    private static void readQueue(ListTag list, Map<UUID, EnumSet<SunStep>> into, boolean rewards) {
        for (int i = 0; i < list.size(); ++i) {
            var entry = list.getCompound(i);
            var steps = EnumSet.noneOf(SunStep.class);
            for (Tag key : entry.getList("Steps", Tag.TAG_STRING)) {
                var step = SunStep.parse(key.getAsString());
                if (step != null && (!rewards || step.reward != null)) steps.add(step);
            }
            if (!steps.isEmpty()) into.put(entry.getUUID("Player"), steps);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var bodies = new ListTag();
        for (var star : stars) bodies.add(star.save());
        tag.put("Bodies", bodies);
        tag.put("Crowns", people(crowned));
        tag.put("HiddenCrowns", people(hidden));
        tag.put("Pending", saveQueue(pending));
        tag.put("Rewards", saveQueue(rewards));
        return tag;
    }

    static SunLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new SunLedger();
        var bodies = tag.getList("Bodies", Tag.TAG_COMPOUND);
        for (int i = 0; i < bodies.size(); i++) data.stars.add(CultivatedStar.load(bodies.getCompound(i)));
        for (Tag id : tag.getList("Crowns", Tag.TAG_INT_ARRAY)) data.crowned.add(NbtUtils.loadUUID(id));
        for (Tag id : tag.getList("HiddenCrowns", Tag.TAG_INT_ARRAY)) data.hidden.add(NbtUtils.loadUUID(id));
        readQueue(tag.getList("Pending", Tag.TAG_COMPOUND), data.pending, false);
        readQueue(tag.getList("Rewards", Tag.TAG_COMPOUND), data.rewards, true);
        data.sync = true;
        return data;
    }
}
