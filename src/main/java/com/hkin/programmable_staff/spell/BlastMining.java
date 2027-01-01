package com.hkin.programmable_staff.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.GameMasterBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** One block at the actual point of contact. The spell supplies its own harvest tool. */
public final class BlastMining {
    private BlastMining() {}

    static boolean enabled(StaffCasting.CastState state) {
        return state.flight.contains(FlightRune.BLAST) && !state.noBlast && !state.harmless && !state.phasing;
    }

    public static boolean impact(Entity shot, BlockPos pos) {
        var tags = shot.getTags();
        return FlightRune.has(shot, FlightRune.BLAST) && !tags.contains(StaffCasting.TAG_NO_BLAST)
                && !tags.contains(StaffCasting.TAG_HARMLESS) && !tags.contains(StaffCasting.TAG_PHASING)
                && shot instanceof TraceableEntity source && mine(shot.level(), source.getOwner(), pos, TrueNames.snapshot(shot));
    }

    static boolean mine(Level world, Entity owner, BlockPos pos) {
        return mine(world,owner,pos,null);
    }

    static boolean mine(Level world, Entity owner, BlockPos pos, net.minecraft.nbt.CompoundTag options) {
        if (!(world instanceof ServerLevel level) || !(owner instanceof Player player)
                || player.level() != level || !player.isAlive() || player.isSpectator() || !player.mayBuild()
                || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || !level.isInWorldBounds(pos) || !level.hasChunkAt(pos)
                || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getBlock() instanceof GameMasterBlock
                || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0
                || !state.canEntityDestroy(level, pos, player)) return false;
        var pick = new ItemStack(switch(TrueNames.get(options,"mineTier",1)) {
            case 0 -> Items.STONE_PICKAXE;
            case 2 -> Items.DIAMOND_PICKAXE;
            default -> Items.IRON_PICKAXE;
        });
        if (!pick.isCorrectToolForDrops(state)) return false;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()
                || level.getBlockState(pos) != state) return false;

        // Keep the vanilla player break hooks, drops and XP without touching the current hand.
        var block = state.getBlock();
        var broken = block.playerWillDestroy(level, pos, state, player);
        boolean harvest = !player.isCreative() && TrueNames.get(options,"mineDrops",1)!=0;
        if (!broken.onDestroyedByPlayer(level, pos, player, harvest, level.getFluidState(pos))) return false;
        block.destroy(level, pos, broken);
        if (harvest) block.playerDestroy(level, player, pos, broken, null, pick);
        return true;
    }
}
