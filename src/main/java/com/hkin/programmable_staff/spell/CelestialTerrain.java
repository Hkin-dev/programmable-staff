package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.network.CelestialPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static java.lang.Math.*;

/** Ordered once, then visited once per cast. No chunk tickets or delayed excavation. */
public final class CelestialTerrain {
    private record Column(int x, int z, int d2) {}
    private static final List<Column> DISK = disk();
    private final BlockPos center;
    private final CelestialSpell.Kind kind;
    private int cursor;

    CelestialTerrain(CelestialPayload field) {
        center = BlockPos.containing(field.base());
        kind = field.kind();
    }

    private static List<Column> disk() {
        int r = CelestialSpell.Kind.PERMAFROST.radius;
        var disk = new ArrayList<Column>();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            int d = x*x + z*z;
            if (d <= r*r) disk.add(new Column(x, z, d));
        }
        disk.sort(Comparator.comparingInt(Column::d2));
        return disk;
    }

    public static boolean allowed(ServerLevel level, Player player) {
        return player.mayBuild() && !player.isSpectator()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    public static boolean change(ServerLevel level, Player player, BlockPos pos, Block block) {
        return change(level,player,pos,block,false);
    }

    /** The grown suns' impact alone can break bedrock. Keep claims, break events
     * and normal block removal callbacks even for high-resistance materials. */
    public static boolean shatter(ServerLevel level, Player player, BlockPos pos) {
        return allowed(level,player) && change(level,player,pos,Blocks.AIR,true);
    }

    private static boolean change(ServerLevel level, Player player, BlockPos pos, Block block, boolean impact) {
        if (!level.isInWorldBounds(pos) || !level.mayInteract(player, pos)) return false;
        var previous = level.getBlockState(pos);
        if (previous.is(block) || (!impact && previous.hasBlockEntity())
                || (previous.getDestroySpeed(level, pos)<0 && !(impact && previous.is(Blocks.BEDROCK)))) return false;
        if (!previous.isAir() && (!previous.canEntityDestroy(level, pos, player)
                || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, previous, player)).isCanceled()
                || level.getBlockState(pos) != previous)) return false;
        var snapshot = block == Blocks.AIR ? null : BlockSnapshot.create(level.dimension(), level, pos);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;
        if (!level.setBlock(pos, block.defaultBlockState(), flags)) return false;
        if (snapshot != null && EventHooks.onBlockPlace(player, snapshot, Direction.UP)) {
            snapshot.restore(flags);
            return false;
        }
        level.updateNeighborsAt(pos, previous.getBlock());
        return true;
    }

    void sweep(ServerLevel level, Player player, double radius) {
        int budget = kind == CelestialSpell.Kind.SKYFALL ? 84 : 320;
        while (cursor < DISK.size() && DISK.get(cursor).d2 <= radius*radius && budget-- > 0) {
            var c = DISK.get(cursor++);
            var p = center.offset(c.x, 0, c.z);
            if (!level.hasChunksAt(p.offset(-1,0,-1), p.offset(1,0,1))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) - 1;
            if (y < level.getMinBuildHeight() || abs(y-center.getY()) > 96) continue;
            var top = p.atY(y);
            switch (kind) {
                case PERMAFROST -> frost(level, player, top);
                case SOLAR_DESCENT -> melt(level, player, top, c.d2);
                case SKYFALL -> crater(level, player, top, c);
                default -> throw new IllegalStateException("No terrain for " + kind);
            }
        }
    }

    private static void melt(ServerLevel level, Player player, BlockPos top, int distance2) {
        var cover = top.above();
        if (level.getBlockState(cover).is(Blocks.SNOW) && !change(level, player, cover, Blocks.AIR)) return;
        for (int i = 0; i < 4; i++) {
            var p = top.below(i);
            var b = level.getBlockState(p);
            if (b.is(Blocks.WATER) || b.is(Blocks.ICE) || b.is(Blocks.SNOW_BLOCK) || b.is(Blocks.SNOW)) {
                if (!change(level, player, p, Blocks.AIR)) break;
            } else {
                if (b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(Blocks.COBBLESTONE) || b.is(Blocks.BASALT))
                    change(level, player, p, distance2 <= 100 ? Blocks.LAVA : Blocks.MAGMA_BLOCK);
                break;
            }
        }
    }

    private static void frost(ServerLevel level, Player player, BlockPos top) {
        var block = level.getBlockState(top);
        if (block.is(Blocks.WATER) && !change(level, player, top, Blocks.PACKED_ICE)) return;
        var p = top.above();
        if (level.isEmptyBlock(p) && Blocks.SNOW.defaultBlockState().canSurvive(level, p))
            change(level, player, p, Blocks.SNOW);
    }

    static void encase(ServerLevel level, Player owner, LivingEntity target) {
        var box = target.getBoundingBox();
        if (box.getSize() > 4) return;
        var min = BlockPos.containing(box.minX, box.minY, box.minZ).offset(-1,0,-1);
        var max = BlockPos.containing(box.maxX, box.maxY, box.maxZ).offset(1,1,1);
        if (!level.hasChunksAt(min, max)) return;
        // The hollow interior leaves room to breathe, and each wall can be mined.
        for (var cursor : BlockPos.betweenClosed(min, max)) {
            if (cursor.getX() != min.getX() && cursor.getX() != max.getX()
                    && cursor.getZ() != min.getZ() && cursor.getZ() != max.getZ()
                    && cursor.getY() != max.getY()) continue;
            var p = cursor.immutable();
            if ((level.isEmptyBlock(p) || level.getBlockState(p).is(Blocks.SNOW))
                    && level.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty())
                change(level, owner, p, Blocks.ICE);
        }
    }

    private void crater(ServerLevel level, Player player, BlockPos top, Column c) {
        double rim = sqrt(c.d2)/40;
        double ripple = sin(.4*c.x+.21*c.z) + .6*cos(.57*c.z-.31*c.x);
        int y = center.getY() - 1 - (int)round((1-rim*rim)*(16 + ripple));
        if (top.getY() > center.getY()+16 || top.getY() < y || y < level.getMinBuildHeight()) return;
        for (int h = top.getY()+1; h > y; h--) {
            var p = top.atY(h);
            if (!level.isEmptyBlock(p) && !change(level, player, p, Blocks.AIR)) return;
        }
        var floor = top.atY(y);
        if (level.isEmptyBlock(floor) || !level.getBlockState(floor.below()).isSolidRender(level, floor.below())) return;
        var rock = rim < .27 + ripple*.044 ? Blocks.LAVA
                : rim < .7 + ripple*.09 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
        change(level, player, floor, rock);
    }
}
