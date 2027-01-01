package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** One transient entity-ticking ticket per occupied chunk, shared across casters. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
final class WorldHeart {
    private static final Map<ServerLevel, WorldHeart> LEVELS = new IdentityHashMap<>();
    private static final TicketType<ChunkPos> TICKET = TicketType.create(
            "programmable_staff_world_heart", Comparator.comparingLong(ChunkPos::toLong));
    // Region distance 2 gives the centre level 31 (entity ticking). Level 32 only ticks blocks.
    private static final int DISTANCE = 2;
    private final ArrayList<Entity> shots = new ArrayList<>();
    private Set<ChunkPos> held = new HashSet<>();
    private Set<ChunkPos> next = new HashSet<>();

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        Entity shot = event.getEntity();
        if (event.getLevel() instanceof ServerLevel level
                && (shot instanceof Projectile || shot instanceof PrimedTnt)
                && shot.getTags().contains(StaffCasting.TAG_WORLD_HEART)) {
            // Join precedes actual insertion. Never request chunks from a chunk load callback.
            LEVELS.computeIfAbsent(level, ignored -> new WorldHeart()).shots.add(shot);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        WorldHeart heart = LEVELS.get(level);
        if (heart == null) return;
        heart.update(level);
        if (heart.shots.isEmpty()) LEVELS.remove(level);
        else level.resetEmptyTime(); // A dimension without players otherwise stops ticking after 300 ticks.
    }

    private void update(ServerLevel level) {
        shots.removeIf(shot -> shot.isRemoved() || !shot.isAddedToLevel() || shot.level() != level
                || !shot.getTags().contains(StaffCasting.TAG_WORLD_HEART));
        // Compare after all movement, so a volley crossing a border never removes a sibling's ticket.
        for (Entity shot : shots) next.add(shot.chunkPosition());
        var source = level.getChunkSource();
        for (ChunkPos pos : next) {
            if (!held.contains(pos)) source.addRegionTicket(TICKET, pos, DISTANCE, pos);
        }
        for (ChunkPos pos : held) {
            if (!next.contains(pos)) source.removeRegionTicket(TICKET, pos, DISTANCE, pos);
        }
        held.clear();
        var old = held;
        held = next;
        next = old;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        WorldHeart heart = LEVELS.remove(level);
        if (heart != null) {
            for (ChunkPos pos : heart.held) level.getChunkSource().removeRegionTicket(TICKET, pos, DISTANCE, pos);
        }
    }
}
