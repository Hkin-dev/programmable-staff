package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.spell.CelestialTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.*;
import static java.lang.Math.*;

/** Only loaded, editable columns participate. No blast or sun opens a chunk ticket. */
final class SunTerrain {
    // Level#getSeaLevel returns 63 in this game version, including in the Nether.
    // The actual Nether generator sets its lava surface at Y=32.
    static int lavaCeiling(ServerLevel level) {
        return level.getChunkSource().getGenerator().getSeaLevel() + 2;
    }

    private SunTerrain() {}

    static boolean allowed(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return player != null && level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.hasChunksAt(pos.offset(-1,0,-1), pos.offset(1,0,1));
    }

    static boolean change(ServerLevel level, ServerPlayer player, BlockPos pos, Block block) {
        var state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.is(Blocks.NETHER_PORTAL)
                || state.is(Blocks.END_PORTAL_FRAME) || state.is(Blocks.REINFORCED_DEEPSLATE)
                || (state.getFluidState().isEmpty() && state.getBlock().getExplosionResistance() >= 1200)) return false;
        return CelestialTerrain.change(level, player, pos, block);
    }

    static void warm(ServerLevel level, ItemEntity item, boolean stone) {
        var center = item.blockPosition();
        level.sendParticles(stone ? ParticleTypes.FLAME : ParticleTypes.END_ROD,
                item.getX(), item.getY()+.15, item.getZ(), stone ? 4 : 1, .22,.22,.22,.02);
        var who = SunAlchemy.maker(level, item);
        var owner = who != null && level.getPlayerByUUID(who) instanceof ServerPlayer player ? player : null;
        if (stone && owner != null) {
            for (var target : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(center).inflate(3))) {
                if (target.distanceToSqr(item) <= 9 && SunLife.exposed(level, owner, target))
                    target.hurt(level.damageSources().inFire(), 2);
            }
        }
        if (owner == null || !CelestialTerrain.allowed(level, owner)) return;
        // Always include the block supporting the item. Other samples spread the heat gradually.
        for (int i = 0; i < (stone ? 40 : 4); ++i) {
            int r = stone ? (i < 10 ? 4 : i < 26 ? 8 : 16) : 2;
            var p = i == 0 ? center.below() : center.offset(level.random.nextIntBetweenInclusive(-r,r),
                    level.random.nextIntBetweenInclusive(-2,2), level.random.nextIntBetweenInclusive(-r,r));
            double d = p.distSqr(center);
            if (d > r*r || !allowed(level, owner, p)) continue;
            var b = level.getBlockState(p);
            if (d <= 64 && b.is(BlockTags.SAND)) change(level, owner, p, Blocks.GLASS);
            else if (stone && (b.is(Blocks.ICE) || b.is(Blocks.SNOW) || b.is(Blocks.SNOW_BLOCK)))
                change(level, owner, p, b.is(Blocks.ICE) && !level.dimensionType().ultraWarm() ? Blocks.WATER : Blocks.AIR);
            else if (stone && d <= 16 && b.is(Blocks.WATER)) change(level, owner, p, Blocks.AIR);
            else if (stone && d <= 64 && (b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES) || b.is(BlockTags.PLANKS))
                    && level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK)
                    && level.isEmptyBlock(p.above())) CelestialTerrain.change(level, owner, p.above(), Blocks.FIRE);
        }
    }

    /** Growing eggs and children retain their small, intermittent heat field. */
    static void sweep(ServerLevel level, CultivatedStar star, ServerPlayer player, int activeStars) {
        if (player == null || !CelestialTerrain.allowed(level, player) || star.chilled > 0 || star.stable) return;
        var base = BlockPos.containing(star.center);
        if (!level.hasChunkAt(base) || base.getY() > level.getMaxBuildHeight() + 64) return;
        if (star.mature()) {
            StarErosion.advance(level, star, player, base, activeStars);
            return;
        }
        int r = (int)ceil(star.radius()) + (star.has(SunItems.EARTH) ? 4 : 0);
        int width = 2*r + 1, volume = width*width*width;
        for (int i=0; i<36; i++) {
            star.heatCursor = (star.heatCursor + 65537) % volume;
            int cell = star.heatCursor;
            int x = cell % width - r, y = (cell / width) % width - r, z = cell / (width*width) - r;
            double distance = x*x + y*y + z*z;
            if (distance > r*r) continue;
            var pos = base.offset(x,y,z);
            if (!allowed(level,player,pos)) continue;
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.LAVA)) continue;
            if (state.is(Blocks.WATER)) {
                if (star.has(SunItems.WATER) || star.phase == EGG) change(level, player, pos, Blocks.AIR);
                continue;
            }
            if (star.has(SunItems.FIRE) && distance > r*r*.7
                    && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.COBBLESTONE))) {
                change(level,player,pos,star.has(SunItems.WATER) && cell % 43 == 0 ? Blocks.LAVA : Blocks.MAGMA_BLOCK);
            } else if (distance <= star.radius()*star.radius() || star.has(SunItems.EARTH)) {
                change(level,player,pos,Blocks.AIR);
            }
        }
    }

    /** Spiral from the impact outwards. The saved cursor also resumes a partially cut column.
     * No attempt to precompute or load an entire kilometre-wide crater. */
    static boolean crater(ServerLevel level, CultivatedStar star, ServerPlayer owner) {
        if (owner == null || !CelestialTerrain.allowed(level, owner)
                || star.center.y - 512 >= level.getMaxBuildHeight() || star.center.y + 512 < level.getMinBuildHeight()) return true;
        int writes = 0, reads = 0;
        var origin = BlockPos.containing(star.center);
        for (int i=0; i<8192 && writes<384 && reads<3072; i++) {
            int n = star.terrainCursor;
            if (n >= 1025 * 1025) return true;
            int ring = (int)ceil((sqrt(n + 1)-1)/2);
            int offset = ring == 0 ? 0 : n - (2*ring-1)*(2*ring-1);
            int dx, dz;
            if (offset < 2*ring) { dx = -ring + offset; dz = -ring; }
            else if (offset < 4*ring) { dx = ring; dz = offset - 3*ring; }
            else if (offset < 6*ring) { dx = 5*ring-offset; dz = ring; }
            else { dx = -ring; dz = 7*ring-offset; }
            var col = origin.offset(dx,0,dz);
            int d2 = dx*dx + dz*dz;
            if (d2 <= 512*512 && level.hasChunkAt(col)) {
                ++reads;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, col.getX(), col.getZ()) - 1;
                int high = min(top, origin.getY() + (int)sqrt(512*512-d2));
                int y = star.heatCursor == 0 ? high : star.heatCursor - 4096;
                boolean core = d2 <= 256*256;
                int inner = core ? (int)sqrt(256*256-d2) : 0;
                int bottom = max(level.getMinBuildHeight(), origin.getY() - (int)sqrt(512*512-d2));
                if (core) {
                    y = min(y, origin.getY()+inner);
                    bottom = max(bottom, origin.getY()-inner);
                } else bottom = max(bottom, high - 3);
                for (; y >= bottom; --y) {
                    if (reads >= 3072 || writes >= 384) {
                        star.heatCursor = y + 4096;
                        return false;
                    }
                    ++reads;
                    var p = col.atY(y);
                    if (level.isEmptyBlock(p)) continue;
                    if (!allowed(level,owner,p)) break;
                    if (core) {
                        if (change(level,owner,p,Blocks.AIR)) ++writes;
                    } else {
                        if (change(level,owner,p,((dx*31+dz*17)&31)==0 ? Blocks.LAVA : Blocks.MAGMA_BLOCK)) ++writes;
                        break;
                    }
                }
            }
            star.terrainCursor++;
            star.heatCursor = 0;
        }
        return false;
    }
}
