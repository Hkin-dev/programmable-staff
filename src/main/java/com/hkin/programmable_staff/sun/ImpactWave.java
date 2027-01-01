package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.network.ImpactDebrisPayload;
import com.hkin.programmable_staff.network.StarFragmentPayload.Piece;
import com.hkin.programmable_staff.spell.CelestialTerrain;
import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static java.lang.Math.*;

/** One impact, one expanding shock front, and a saved work cursor independent of the final nova. */
final class ImpactWave {
    static final int RADIUS = 80, FRONT = 25;
    static final int VISITS = 24576, CHANGES = 4096;
    // Leave time in a 50 ms tick for the base game, lighting, fluids and other mods.
    private static final long WORK_NANOS = 18_000_000L;
    private static final int SIDE = 5, VOLUME = SIDE*SIDE*SIDE;
    private record Cell(int x, int y, int z, double order) {}
    private static final Cell[] CELLS = cells();

    // Split along several planes through the impact first, then remove the intervening
    // rock. Sort coarse cells, not millions of voxels. The last test is an exact sphere.
    private static Cell[] cells() {
        var list = new ArrayList<Cell>();
        for (int x=-RADIUS;x<=RADIUS;x+=SIDE)
            for (int z=-RADIUS;z<=RADIUS;z+=SIDE)
                for (int y=-RADIUS;y<=RADIUS;y+=SIDE) {
                    double r = sqrt(x*x+y*y+z*z);
                    if (r>RADIUS+5) continue;
                    double fissure = min(min(abs(x+.34*y-.46*z),abs(z+.38*x+.13*y)),
                            min(abs(y-.58*x+.17*z),abs(y+.46*x+.83*z)));
                    list.add(new Cell(x,y,z,r+max(0.,fissure-1.7)*6.));
                }
        list.sort(Comparator.comparingDouble(Cell::order));
        return list.toArray(Cell[]::new);
    }

    private static final int WIDTH = RADIUS*2+1;
    private int cursor, settleTicks, resumeWait;
    // Only recheck columns where a block was actually seen falling. Gravity
    // can carry gravel in from above the sphere even after a cell was cut.
    private final BitSet loose = new BitSet();
    private final Set<UUID> struck = new HashSet<>();

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("Cursor",cursor);
        if (!loose.isEmpty()) {
            tag.putLongArray("Loose",loose.toLongArray());
            tag.putInt("Settle",settleTicks);
        }
        if (!struck.isEmpty()) {
            var ids = new ListTag();
            for (UUID id : struck) ids.add(NbtUtils.createUUID(id));
            tag.put("Struck",ids);
        }
        return tag;
    }

    static ImpactWave load(CompoundTag tag) {
        var wave = new ImpactWave();
        wave.cursor = clamp(tag.getInt("Cursor"),0,CELLS.length*VOLUME);
        if (wave.cursor>0 && wave.cursor<CELLS.length*VOLUME) wave.resumeWait = 60;
        var columns = tag.getLongArray("Loose");
        if (columns.length<=(WIDTH*WIDTH+63)/64) wave.loose.or(BitSet.valueOf(columns));
        wave.settleTicks = clamp(tag.getInt("Settle"),0,40);
        for (var id : tag.getList("Struck",Tag.TAG_INT_ARRAY)) wave.struck.add(NbtUtils.loadUUID(id));
        return wave;
    }

    boolean advance(ServerLevel level, CultivatedStar star, ServerPlayer owner, int simultaneous) {
        boolean front = star.phase == CultivatedStar.Phase.MERGER && star.age<=FRONT;
        double distance = front ? 5. + 3.*star.age : RADIUS;
        if (front) shock(level,star,owner,distance);
        else struck.clear();
        // Do not replay a disallowed blast later if the owner returns or a rule is changed.
        if (owner==null || !CelestialTerrain.allowed(level,owner)
                || star.center.y-RADIUS>=level.getMaxBuildHeight() || star.center.y+RADIUS<level.getMinBuildHeight()) {
            cursor = CELLS.length*VOLUME;
            loose.clear();
        }
        // A restored player may already be present while their chunks are still
        // streaming in. Allow a bounded warm-up, without requesting any chunks.
        var origin = BlockPos.containing(star.center);
        if (resumeWait>0 && cursor<CELLS.length*VOLUME) {
            --resumeWait;
            int r = RADIUS+1;
            if (!level.hasChunksAt(origin.offset(-r,0,-r),origin.offset(r,0,r))) return false;
            resumeWait = 0;
        }
        if ((cursor<CELLS.length*VOLUME || !loose.isEmpty()) && star.age%3==0) {
            for (var e : level.getEntitiesOfClass(FallingBlockEntity.class,new AABB(star.center,star.center).inflate(distance))) {
                if (!e.isAlive() || e.distanceToSqr(star.center)>distance*distance || TimeStop.frozen(e)) continue;
                var at = e.blockPosition();
                loose.set((at.getX()-origin.getX()+RADIUS)*WIDTH+at.getZ()-origin.getZ()+RADIUS);
            }
        }
        int share = max(1,simultaneous);
        if (cursor<CELLS.length*VOLUME)
            excavate(level,star,owner,front ? distance : Double.POSITIVE_INFINITY,share);
        else if (!loose.isEmpty() && ++settleTicks>=40)
            settle(level,star,owner,share);
        return !front && cursor>=CELLS.length*VOLUME && loose.isEmpty();
    }

    private void shock(ServerLevel level, CultivatedStar star, ServerPlayer owner, double distance) {
        for (var e : level.getEntities((Entity)null,new AABB(star.center,star.center).inflate(distance),
                e -> e.isAlive() && !e.isSpectator())) {
            if (e instanceof LivingEntity living ? !SunLife.exposed(level,owner,living) : TimeStop.frozen(e)) continue;
            var delta = e.getBoundingBox().getCenter().subtract(star.center);
            double d = delta.length();
            if (d>distance || !struck.add(e.getUUID())) continue;
            double force = 1.-.74*d/RADIUS;
            if (e instanceof LivingEntity) e.hurt(level.damageSources().explosion(null, e == owner ? null : owner),(float)(12.*force));
            if (e.isAlive()) {
                e.push(delta.normalize().scale(1.75*force).add(0,.38*force,0));
                e.hurtMarked = true;
            }
        }
    }

    private void settle(ServerLevel level, CultivatedStar star, ServerPlayer owner, int share) {
        var origin = BlockPos.containing(star.center);
        var pos = new BlockPos.MutableBlockPos();
        int columns = max(1,CHANGES/(share*WIDTH));
        for (int i = loose.nextSetBit(0); i>=0 && columns-- > 0; i = loose.nextSetBit(i+1)) {
            loose.clear(i);
            int x = origin.getX()+i/WIDTH-RADIUS, z = origin.getZ()+i%WIDTH-RADIUS;
            if (!level.hasChunksAt(new BlockPos(x-1,0,z-1),new BlockPos(x+1,0,z+1))) continue;
            int low = max(level.getMinBuildHeight(),origin.getY()-RADIUS);
            for (int y=min(level.getMaxBuildHeight()-1,origin.getY()+RADIUS);y>=low;--y) {
                pos.set(x,y,z);
                if (pos.distToCenterSqr(star.center)<=RADIUS*RADIUS
                        && level.getBlockState(pos).getBlock() instanceof FallingBlock)
                    CelestialTerrain.shatter(level,owner,pos.immutable());
            }
        }
    }

    private void excavate(ServerLevel level, CultivatedStar star, ServerPlayer owner, double front, int share) {
        int reads = max(1,VISITS/share), edits = max(1,CHANGES/share);
        var origin = BlockPos.containing(star.center);
        var pos = new BlockPos.MutableBlockPos();
        var pieces = new ArrayList<Piece>(ImpactDebrisPayload.LIMIT);
        boolean sample = star.phase==CultivatedStar.Phase.MERGER && star.age<285 && star.age%2==0;
        int next = 0;
        int start = cursor;
        long began = System.nanoTime(), budget = WORK_NANOS/share;
        while (cursor<CELLS.length*VOLUME && reads>0 && edits>0) {
            // Expensive neighbour or protection callbacks can dwarf the block count.
            // Always process at least one cell and resume at the exact next voxel.
            if (cursor!=start && System.nanoTime()-began>=budget) break;
            int index = cursor/VOLUME;
            Cell cell = CELLS[index];
            if (cell.order>front) break;
            int bx = origin.getX()+cell.x-2, by = origin.getY()+cell.y-2, bz = origin.getZ()+cell.z-2;
            int end = (index+1)*VOLUME;
            if (by>=level.getMaxBuildHeight() || by+SIDE<=level.getMinBuildHeight()
                    || !level.hasChunksAt(new BlockPos(bx-1,by,bz-1),new BlockPos(bx+SIDE,by+SIDE,bz+SIDE))) {
                cursor = end;
                reads -= VOLUME;
                continue;
            }
            while (cursor<end && reads>0 && edits>0) {
                int n = cursor++%VOLUME;
                --reads;
                pos.set(bx+n%SIDE,by+SIDE-1-n/(SIDE*SIDE),bz+(n/SIDE)%SIDE);
                if (level.isOutsideBuildHeight(pos) || pos.distToCenterSqr(star.center)>RADIUS*RADIUS) continue;
                var state = level.getBlockState(pos);
                if (state.isAir()) continue;
                --edits;
                var at = pos.immutable();
                if (!CelestialTerrain.shatter(level,owner,at)) continue;
                // Remove newly unsupported sand/gravel before its scheduled tick can
                // spawn a physical falling block. Never cross a protected block or
                // the sphere boundary, and charge each change to this tick's budget.
                for (var above = at.above(); edits>0 && reads>0 && !level.isOutsideBuildHeight(above)
                        && above.distToCenterSqr(star.center)<=RADIUS*RADIUS; above=above.above()) {
                    if (!(level.getBlockState(above).getBlock() instanceof FallingBlock)) break;
                    --edits;
                    --reads;
                    if (!CelestialTerrain.shatter(level,owner,above)) break;
                    loose.set((at.getX()-origin.getX()+RADIUS)*WIDTH+at.getZ()-origin.getZ()+RADIUS);
                }
                if (sample && pieces.size()<ImpactDebrisPayload.LIMIT && !state.hasBlockEntity()
                        && state.getRenderShape()==RenderShape.MODEL && (state.is(Blocks.BEDROCK) || cursor>=next)) {
                    pieces.add(new Piece(at,Block.getId(state)));
                    next = cursor+427;
                }
            }
        }
        if (pieces.isEmpty()) return;
        var batch = new ImpactDebrisPayload(level.dimension().location(),star.center,star.age,pieces);
        for (var viewer : level.players()) {
            if (viewer.distanceToSqr(star.center)<=224*224 && viewer.connection.hasChannel(batch))
                PacketDistributor.sendToPlayer(viewer,batch);
        }
    }
}
