package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.network.StarFragmentPayload;
import com.hkin.programmable_staff.network.StarFragmentPayload.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static java.lang.Math.*;

/** Advance an expanding bowl in bounded, top-down slices. Never regenerate terrain after a restart. */
final class StellarCrater {
    static final int RADIUS = 38;
    static final int LIFT = 4, START = 67;
    private static final int END = Supernova.FLASH - 9;
    private static final int STREAM = 7;
    private static final List<Column> COLUMNS = buildColumns();
    private static final List<Column> PATCHES = buildPatches();
    private final BlockPos origin;
    private int cursor;

    private record Column(int dx, int dz, int bottom, int top, double order) {}

    StellarCrater(Vec3 base) {
        origin = BlockPos.containing(base);
    }

    private static List<Column> buildColumns() {
        var columns = new ArrayList<Column>();
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            double r = hypot(x, z);
            if (r > RADIUS) continue;
            double d = 1 - (r * r) / (RADIUS * RADIUS);
            double ridges = sin(.38 * x + .19 * z) + .66 * cos(.42 * z - .11 * x);
            int bottom = -(int) round(d * (18 + ridges));
            int top = 3 + (int) round(44 * sqrt(d));
            double order = r + 1.25 * sin(4 * atan2(x, z) + .32 * r) + .52 * ridges;
            columns.add(new Column(x, z, bottom, top, order));
        }
        columns.sort(Comparator.comparingDouble(Column::order));
        return List.copyOf(columns);
    }

    // Lift connected patches from the future bowl, not a uniform grid or an expanding cylinder.
    // Two independent noise fields give the patches irregular edges and stagger their departure.
    private static List<Column> buildPatches() {
        var shape = new SimplexNoise(RandomSource.create(81615L));
        var timing = new SimplexNoise(RandomSource.create(41544L));
        var choices = COLUMNS.stream().filter(c -> {
            int d = c.dx * c.dx + c.dz * c.dz;
            return d >= 7 * 7 && d <= 34 * 34;
        }).sorted(Comparator.comparingDouble(c -> shape.getValue(.095 * c.dx, .095 * c.dz)
                + .28 * shape.getValue(.25 * c.dx, .25 * c.dz)))
                .limit((START - LIFT) * StarFragmentPayload.MAX_PIECES).toList();
        return choices.stream().sorted(Comparator.comparingDouble(c -> .63 * c.order
                + 17. * timing.getValue(.064 * c.dx, .064 * c.dz))).toList();
    }

    /** The leading skin of the same bowl. At most one solid block per column.
     * With terrain protection, use only the exposed surface as a visual reference. */
    List<Piece> lift(ServerLevel level, Player player, int age, boolean preserve) {
        if (age < LIFT || age >= START) return List.of();
        boolean preview = preserve || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        if (!preview && !mayExcavate(level, player)) return List.of();
        int first = (age - LIFT) * StarFragmentPayload.MAX_PIECES;
        var lifted = new ArrayList<Piece>(StarFragmentPayload.MAX_PIECES);
        for (int i = first; i < first + StarFragmentPayload.MAX_PIECES; ++i) {
            Column c = PATCHES.get(i);
            var column = origin.offset(c.dx, 0, c.dz);
            if (!level.hasChunksAt(column.offset(-2, 0, -2), column.offset(2, 0, 2))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) - 1;
            if (y < origin.getY() + c.bottom || y >= origin.getY() + c.top || y < level.getMinBuildHeight()) continue;
            BlockPos pos = column.atY(y);
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity()
                    || state.getRenderShape() != RenderShape.MODEL || state.getDestroySpeed(level, pos) < 0) continue;
            if (!preview) {
                var cover = pos.above();
                var plant = level.getBlockState(cover);
                if (!plant.isAir() && (!plant.canBeReplaced() || !plant.getFluidState().isEmpty()
                        || !remove(level, player, cover, plant))) continue;
                if (!remove(level, player, pos, state)) continue;
            }
            lifted.add(new Piece(pos, Block.getId(state)));
        }
        return lifted;
    }

    List<Piece> advance(ServerLevel level, Player player, int age) {
        if (age < START || age > END) return List.of();
        double t = (age - START + 1.) / (END - START + 1.);
        // At most 32 columns per tick. Skipped columns are never replayed in a burst.
        int next = (int) floor(COLUMNS.size() * t * (.46 + .54 * t));
        int first = cursor;
        cursor = next;
        if (!mayExcavate(level, player)) return List.of();
        var samples = new ArrayList<Piece>(STREAM);
        int seen = 0;
        for (int i = first; i < next; i++) {
            Column column = COLUMNS.get(i);
            BlockPos axis = origin.offset(column.dx, 0, column.dz);
            if (!level.hasChunksAt(axis.offset(-2, 0, -2), axis.offset(2, 0, 2))) continue;
            boolean sampled = false;
            for (int y = column.top; y >= column.bottom; y--) {
                BlockPos pos = axis.above(y);
                if (!level.isInWorldBounds(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (remove(level, player, pos, state) && !sampled && state.getRenderShape() == RenderShape.MODEL) {
                    sampled = true;
                    // Reservoir sampling keeps the continuous stream bounded on dense terrain.
                    int slot = seen < STREAM ? seen : level.random.nextInt(seen + 1);
                    ++seen;
                    if (slot < STREAM) {
                        Piece piece = new Piece(pos, Block.getId(state));
                        if (slot == samples.size()) samples.add(piece);
                        else samples.set(slot, piece);
                    }
                }
            }
        }
        return samples;
    }

    private static boolean mayExcavate(ServerLevel level, Player player) {
        return player != null && player.mayBuild() && !player.isSpectator()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private static boolean remove(ServerLevel level, Player player, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0 || !level.mayInteract(player, pos)
                || !state.canEntityDestroy(level, pos, player)) return false;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                || level.getBlockState(pos) != state) return false;
        // Check protection before touching the inventory. Never spill the contents on removal.
        if (state.hasBlockEntity()) Clearable.tryClear(level.getBlockEntity(pos));
        return level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
    }

    // Local, deterministic strata. Do not consume the world's gameplay RNG for terrain shape.
    private static final SimplexNoise STRATA = new SimplexNoise(RandomSource.create(983273L));
    private static final Piece[] NONE = new Piece[0];

    /**
     * Only visit the integer columns newly crossed by the front. For each x the annulus
     * is two short z spans. No radius-sized chunk ticket or later catch-up is needed.
     */
    Piece[] sweep(ServerLevel level, Player player, int age) {
        int outer = squaredReach(age);
        if (outer <= RADIUS * RADIUS || !mayExcavate(level, player)) return NONE;
        int inner = max(RADIUS * RADIUS, squaredReach(age - 1));
        if (outer <= inner) return NONE;
        Piece[] debris = new Piece[4];
        int[] counts = new int[4];
        int limit = (int) sqrt(outer);
        for (int dx = -limit; dx <= limit; dx++) {
            int xx = dx * dx;
            int first = xx > inner ? 0 : (int) sqrt(inner - xx) + 1;
            int last = (int) sqrt(outer - xx);
            for (int dz = first; dz <= last; dz++) {
                strip(level, player, dx, dz, debris, counts);
                if (dz != 0) strip(level, player, dx, -dz, debris, counts);
            }
        }
        return debris;
    }

    private static int squaredReach(int age) {
        double r = Supernova.surfaceRadius(age);
        return (int) floor(r * r);
    }

    /** Erode the surface along the slope, thinning to exactly one layer at the rim. */
    static int stripDepth(int dx, int dz) {
        double distance = hypot(dx, dz);
        if (distance <= RADIUS || distance > Supernova.SURFACE_RADIUS) return 0;
        double inward = (Supernova.SURFACE_RADIUS - distance) / (Supernova.SURFACE_RADIUS - RADIUS);
        double faults = .78 * STRATA.getValue(dx * .026, dz * .026)
                + .41 * STRATA.getValue(dx * .077, dz * .077)
                + .17 * STRATA.getValue(dx * .209, dz * .209);
        double roughness = 4. * inward * (1. - inward);
        return Math.clamp(1 + round(inward * 2. + roughness * faults), 1, 3);
    }

    private void strip(ServerLevel level, Player player, int dx, int dz, Piece[] debris, int[] counts) {
        int x = origin.getX() + dx, z = origin.getZ() + dz;
        if (!level.hasChunksAt(x - 2, origin.getY(), z - 2, x + 2, origin.getY(), z + 2)) return;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        if (y < level.getMinBuildHeight() || abs(y - origin.getY()) > Supernova.SURFACE_RADIUS) return;
        BlockPos top = new BlockPos(x, y, z);
        if (!level.getFluidState(top).isEmpty()) return;
        // Clear plants before their supports, without creating a carpet of loose item entities.
        BlockPos cover = top.above();
        BlockState foliage = level.getBlockState(cover);
        if (!foliage.isAir() && !foliage.is(BlockTags.LEAVES)) {
            if (!foliage.getFluidState().isEmpty() || !remove(level, player, cover, foliage)) return;
        }
        int layers = stripDepth(dx, dz);
        for (int i = 0; i < layers; i++) {
            BlockPos pos = top.below(i);
            BlockState state = level.getBlockState(pos);
            // No tunnelling under water, protected, indestructible or floating blocks.
            if (!state.getFluidState().isEmpty() || !remove(level, player, pos, state)) break;
            if (i == 0 && state.getRenderShape() == RenderShape.MODEL) {
                int sector = (dx < 0 ? 1 : 0) | (dz < 0 ? 2 : 0);
                if (level.random.nextInt(++counts[sector]) == 0)
                    debris[sector] = new Piece(pos, Block.getId(state));
            }
        }
    }
}
