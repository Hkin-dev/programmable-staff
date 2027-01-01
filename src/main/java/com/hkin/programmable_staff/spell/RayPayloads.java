package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Delayed light-beam releases. Never spawn a second projectile for the beam itself. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
final class RayPayloads {
    private static final Map<ServerLevel, TreeMap<Long, List<MagicBoltProjectile>>> PENDING = new IdentityHashMap<>();

    static void schedule(ServerLevel level, MagicBoltProjectile snapshot, int delay) {
        PENDING.computeIfAbsent(level, k -> new TreeMap<>())
                .computeIfAbsent(level.getGameTime() + delay, k -> new ArrayList<>()).add(snapshot);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var queue = PENDING.get(level);
        if (queue == null) return;
        while (!queue.isEmpty() && queue.firstKey() <= level.getGameTime()) {
            for (var snapshot : queue.pollFirstEntry().getValue()) {
                var owner = snapshot.getOwner();
                if (owner != null && owner.isAlive() && owner.level() == level && level.hasChunkAt(snapshot.blockPosition())) {
                    StaffCasting.releaseStoredSpell(snapshot);
                }
            }
        }
        if (queue.isEmpty()) PENDING.remove(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
    }
}
