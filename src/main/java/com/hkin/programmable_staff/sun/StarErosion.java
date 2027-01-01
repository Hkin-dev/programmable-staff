package com.hkin.programmable_staff.sun;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.DARK;
import static java.lang.Math.*;

/**
 * Work from the centre towards the rim in contiguous vertical cuts. An entire
 * sphere would be hundreds of thousands of writes. A saved cursor lets even
 * two bodies excavate over many ticks without requesting any chunk tickets.
 */
final class StarErosion {
    static final int SUN_CORE = 40, DARK_CORE = 48, FRINGE = 16;
    static final int CHANGES = 384, VISITS = 8192, SOURCES = 96;

    private record Column(int x, int z, int d2, int halfHeight, int inner, int shell, int crust, double vein) {}
    private static final Column[] DAY = disk(SUN_CORE);
    private static final Column[] NIGHT = disk(DARK_CORE);

    private static final Column[] TRAIL = java.util.Arrays.stream(DAY)
            .filter(c -> c.d2<=12*12).toArray(Column[]::new);

    private static Column[] disk(int core) {
        int outer = core + FRINGE;
        var list = new ArrayList<Column>();
        for (int x=-outer; x<=outer; x++) for (int z=-outer; z<=outer; z++) {
            int d2 = x*x+z*z;
            if (d2 > outer*outer) continue;
            // Broad bands broken into radial fissures. Precompute once, not per block.
            double vein = sin(atan2(z,x)*11 + sqrt(d2)*.17 + sin(x*.28+z*.12))
                    + .48*cos(x*.42-z*.22) + .23*sin(z*.8+x*.63);
            // Black tongues solidify only the surface of a lake beyond the rim.
            double arm = .5 + .5*sin(atan2(z,x)*15 + sqrt(d2)*.11 + .47*sin(x*.22 + z*.13));
            int crust = core + 2 + (int)((FRINGE-2)*arm*arm*(.86+.14*cos(x*.35-z*.21)));
            list.add(new Column(x,z,d2,height(outer,d2),height(core,d2),height(core+2,d2),
                    height(crust,d2),vein));
        }
        // Interleave some outer columns so the ground starts to change beyond
        // the visible disc while the centre is still being excavated.
        list.sort(Comparator.comparingInt(c -> c.d2 <= core*core ? c.d2 : 3*(c.d2-core*core)));
        return list.toArray(Column[]::new);
    }

    private static int height(int radius, int d2) {
        return d2 > radius*radius ? -1 : (int)sqrt(radius*radius-d2);
    }

    private final ServerLevel level;
    private final ServerPlayer player;
    private final CultivatedStar star;
    private final BlockPos base;
    private final boolean dark, nether;
    private final int ceiling;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int reads, writes, sources;

    private StarErosion(ServerLevel level, CultivatedStar star, ServerPlayer player, BlockPos base, int count) {
        this.level = level;
        this.star = star;
        this.player = player;
        this.base = base;
        dark = star.phase == DARK;
        nether = dark && level.dimension() == Level.NETHER;
        ceiling = nether ? SunTerrain.lavaCeiling(level) : Integer.MIN_VALUE;
        int shares = max(2,count);
        writes = max(1,2*CHANGES/shares);
        // A second pass clears liquid and falling sand released by cutting
        // adjacent columns. Throttle the periodic maintenance scan after that.
        reads = max(1,2*(star.erosionPass == 2 ? VISITS/8 : VISITS)/shares);
        sources = SOURCES;
    }

    static void advance(ServerLevel level, CultivatedStar star, ServerPlayer player, BlockPos base, int count) {
        if (star.erosionOrigin == null || base.distSqr(star.erosionOrigin) > 16
                || star.erosionPass > 0 && !base.equals(star.erosionOrigin)) {
            star.erosionOrigin = base;
            star.erosionCursor = 0;
            star.erosionPass = 0;
        }
        var pass = new StarErosion(level, star, player, base, count);
        if (pass.nether) pass.seaContact();
        double travel = star.center.distanceToSqr(star.previous);
        if (travel > .01) pass.path();
        if (travel <= .0625) pass.excavate();
    }

    private void seaContact() {
        if (base.getY() > ceiling || star.inSea && star.seaOrigin != null
                && star.center.distanceToSqr(star.seaOrigin) > 48*48) star.inSea = false;
        // A hovering dark sun may have already removed the exact column it
        // later descends through. Only remember a real, successfully removed
        // source. No progress for hovering, or for merely being below sea level.
        var surface = star.seaSurface;
        if (surface != null && (surface.getX()!=base.getX() || surface.getZ()!=base.getZ()))
            star.seaSurface = surface = null;
        if (base.getY() <= ceiling && (level.getFluidState(base).is(FluidTags.LAVA)
                || surface != null && base.getY() <= surface.getY())) {
            star.inSea = true;
            star.seaOrigin = star.center;
        }
    }

    private boolean available() {
        return reads>0 && writes>0 && sources>0;
    }

    private void replace(BlockState old, Block next) {
        if (next == null || old.is(next)) return;
        --writes; // Charge attempts too. A protected region cannot cause an event storm.
        if (!SunTerrain.change(level,player,pos.immutable(),next)) return;
        if (nether && next == Blocks.AIR && old.is(Blocks.LAVA)
                && old.getFluidState().isSource() && pos.getY()<=ceiling) {
            if (star.inSea && star.lava < CultivatedStar.LAVA) {
                ++star.lava;
                --sources;
            } else if (!star.inSea && pos.getX()==base.getX() && pos.getZ()==base.getZ()
                    && (star.seaSurface==null || star.seaSurface.getY()<pos.getY())) {
                star.seaSurface = pos.immutable();
            }
        }
    }

    private void excavate() {
        Column[] disk = dark ? NIGHT : DAY;
        int index = star.erosionCursor >>> 8;
        int step = star.erosionCursor & 255;
        // High byte(s) select a column. Low byte is the next offset from its top.
        if (index >= disk.length) index = step = 0;
        int columns = 0;
        while (index < disk.length && available() && columns++ < 256) {
            Column c = disk[index];
            int x = base.getX()+c.x, z = base.getZ()+c.z;
            int top = base.getY()+c.halfHeight;
            int bottom = max(level.getMinBuildHeight(),base.getY()-c.halfHeight);
            int y = min(level.getMaxBuildHeight()-1, top-step);
            pos.set(x,y,z);
            if (y>=bottom && SunTerrain.allowed(level,player,pos)) {
                var chunk = level.getChunkSource().getChunkNow(x>>4,z>>4);
                if (chunk != null) {
                    for (; y>=bottom; --y) {
                        if (!available()) {
                            star.erosionCursor = (index<<8) | (top-y);
                            return;
                        }
                        --reads;
                        pos.setY(y);
                        var state = chunk.getBlockState(pos);
                        if (state.isAir()) continue;
                        int dy = y-base.getY();
                        if (abs(dy)<=c.inner) {
                            replace(state,Blocks.AIR);
                        } else {
                            replace(state,weather(c,dy,state));
                        }
                    }
                }
            }
            ++index;
            step = 0;
        }
        if (index == disk.length) {
            star.erosionPass = min(2,star.erosionPass+1);
            index = 0;
        }
        star.erosionCursor = (index<<8) | step;
    }

    private Block weather(Column c, int dy, BlockState state) {
        boolean lining = abs(dy)<=c.shell;
        boolean floor = c.inner>=0 && dy == -c.inner-1;
        boolean vent = !dark && floor && dy < -9 && c.vein > .94;
        // Narrow seams of cooling magma reveal depth in the otherwise
        // unlit Nether cut. A dark sun never generates fresh lava sources.
        boolean seam = nether && lining && dy < 0 && c.vein > -.45 && c.vein < -.13;
        if (state.is(Blocks.LAVA) || state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS)
                || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)) {
            // Cool a two-block skin around the cut. Leaving the outer liquid
            // untouched would let it immediately pour back across the crater.
            if (!lining && !(dark && abs(dy)<=c.crust && state.getFluidState().isSource()
                    && level.isEmptyBlock(pos.above()))) return null;
            if (dark) return seam ? Blocks.MAGMA_BLOCK : c.vein>.46 ? Blocks.BASALT : Blocks.BLACKSTONE;
            return !state.is(Blocks.LAVA) ? Blocks.GLASS : vent ? null : Blocks.MAGMA_BLOCK;
        }
        if (perishable(state)) return Blocks.AIR;
        boolean sand = state.is(BlockTags.SAND);
        if (!(sand || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.DIRT) || state.is(BlockTags.NYLIUM) || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.END_STONE)
                || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL)
                || state.is(Blocks.MAGMA_BLOCK))) return null;
        Block material;
        if (seam) material = Blocks.MAGMA_BLOCK;
        else if (dark) material = c.vein>.46 ? Blocks.BASALT : Blocks.BLACKSTONE;
        else if (sand) material = Blocks.GLASS;
        else if (vent && level.getBlockState(pos.below()).isSolid()) material = Blocks.LAVA;
        else if (lining || c.vein>.20) material = Blocks.MAGMA_BLOCK;
        else material = c.vein<-.69 ? Blocks.BLACKSTONE : Blocks.BASALT;
        return !state.is(material) && (lining || exposed()) ? material : null;
    }

    private static boolean perishable(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)
                || state.is(BlockTags.ICE) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW)
                || state.is(BlockTags.FLOWERS) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.VINE) || state.is(Blocks.MOSS_CARPET)
                || state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.WARPED_WART_BLOCK)
                || state.is(Blocks.WEEPING_VINES) || state.is(Blocks.WEEPING_VINES_PLANT)
                || state.is(Blocks.TWISTING_VINES) || state.is(Blocks.TWISTING_VINES_PLANT);
    }

    private boolean exposed() {
        // Account for neighbour probes in the outer band too.
        reads -= 6;
        return level.isEmptyBlock(pos.above()) || level.isEmptyBlock(pos.below())
                || level.isEmptyBlock(pos.east()) || level.isEmptyBlock(pos.west())
                || level.isEmptyBlock(pos.north()) || level.isEmptyBlock(pos.south());
    }

    // Keep a continuous cut even when a staff sends the sun 48 blocks per tick.
    // Sample in the dominant axis. The tube and ground trace share the same
    // write budget as the growing crater, with the centre line taking priority.
    private void path() {
        Vec3 from = star.previous, delta = star.center.subtract(from);
        double ax=abs(delta.x), ay=abs(delta.y), az=abs(delta.z);
        int steps = (int)ceil(max(ax,max(ay,az)));
        if (steps < 1 || steps > 48) return;
        boolean vertical = ay>=ax && ay>=az;
        boolean alongX = ax>=az && !vertical;
        // Cover the entire centre line before spending the remaining budget
        // on a wider bore. A lateral pass finishes each cut at the new floor.
        for (int lane=0; lane<(vertical ? TRAIL.length : 5) && available(); ++lane) {
            int u=TRAIL[lane].x, v=TRAIL[lane].z;
            for (int i=0; i<=steps && available(); ++i) {
                double a = (double)i/steps;
                pos.set(from.x + a*delta.x + (alongX ? 0 : u),
                        from.y + a*delta.y + (vertical ? 0 : v),
                        from.z + a*delta.z + (vertical ? v : alongX ? u : 0));
                --reads;
                if (!SunTerrain.allowed(level,player,pos)) continue;
                var state = level.getBlockState(pos);
                if (!state.isAir()) replace(state,Blocks.AIR);
            }
            if (lane==4 && delta.lengthSqr()<=.0625) return;
        }
        if (!vertical) ground(from,delta,steps,alongX);
    }

    private void ground(Vec3 from, Vec3 delta, int steps, boolean alongX) {
        // Visit each new plane once. Uniform fractional samples can hit the
        // same column in consecutive ticks, re-melting a strip of fresh glass.
        double start = alongX ? from.x : from.z;
        double length = alongX ? delta.x : delta.z;
        int first = (int)floor(start);
        int planes = abs((int)floor(start+length)-first);
        if (planes==0) return;
        int reach = dark ? DARK_CORE : SUN_CORE;
        // Broader, deeper cuts at low speed. Budget for both the canopy above
        // the trajectory and the floor below it, even over an empty valley.
        int bore = Math.clamp((int)sqrt(CHANGES/(PI*steps)),1,10);
        int rise = min(24, 3*bore+3);
        int width = max(1, min(bore*3/2+2,(VISITS/(steps*(reach+rise+1))-1)/2));
        for (int lane=0; lane<=2*width && available(); lane++) {
            int offset = (lane&1)==0 ? lane/2 : -(lane+1)/2;
            int half = height(bore,offset*offset);
            int depth = height(reach,offset*offset);
            for (int i=1; i<=planes && available(); ++i) {
                double cell = first+(length>0 ? i : -i)+.5;
                double a = Math.clamp((cell-start)/length,0,1);
                pos.set(alongX ? cell : from.x+a*delta.x+offset, from.y+a*delta.y,
                        alongX ? from.z+a*delta.z+offset : cell);
                int middle=pos.getY();
                int bottom = max(middle-depth,level.getMinBuildHeight());
                pos.setY(min(middle+rise,level.getMaxBuildHeight()-1));
                if (pos.getY()<bottom || !SunTerrain.allowed(level,player,pos)) continue;
                var chunk = level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
                if (chunk==null) continue;
                int gouge = dark ? max(0,2-abs(offset)) : 0;
                for (int y=pos.getY(); y>=bottom && available(); --y) {
                    --reads;
                    pos.setY(y);
                    var state = chunk.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (abs(y-middle)<=half || perishable(state)) {
                        replace(state,Blocks.AIR);
                        continue;
                    }
                    if (y>middle) continue; // Leave an underground tunnel's roof intact.
                    if (gouge > 0) {
                        --gouge;
                        replace(state,Blocks.AIR);
                        continue;
                    }
                    if (dark) replace(state, (offset&3)==0 ? Blocks.BASALT : Blocks.BLACKSTONE);
                    else if (state.is(BlockTags.SAND) || state.is(Blocks.GLASS)
                            || state.getFluidState().is(FluidTags.WATER))
                        replace(state,Blocks.GLASS);
                    else if (state.isSolid() || state.is(Blocks.LAVA)) replace(state,Blocks.MAGMA_BLOCK);
                    else {
                        replace(state,Blocks.AIR);
                        continue;
                    }
                    break;
                }
            }
        }
    }
}
