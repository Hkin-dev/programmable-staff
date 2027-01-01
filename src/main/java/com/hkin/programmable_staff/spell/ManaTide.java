package com.hkin.programmable_staff.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class ManaTide extends MobEffect {
    private static final int RANGE = 4;
    private static final int INTERVAL = 10;
    private static final int AURA_TICKS = 20;

    ManaTide() {
        super(MobEffectCategory.BENEFICIAL, 0x39D8EA);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || (player.tickCount + player.getId()) % INTERVAL != 0) return;
        var active = player.getEffect(ModEffects.MANA_TIDE);
        if (active == null || (!active.isInfiniteDuration() && active.getDuration() <= INTERVAL)) {
            refreshNearTable(player);
        }
    }

    // Also checked on demand so entering range and opening the editor can happen in the same tick.
    public static boolean canOpenEditor(Player player) {
        return player.hasEffect(ModEffects.MANA_TIDE) || refreshNearTable(player);
    }

    private static boolean refreshNearTable(Player player) {
        if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()) return false;
        BlockPos center = player.blockPosition();
        for (int x = (center.getX() - RANGE) >> 4; x <= (center.getX() + RANGE) >> 4; x++) {
            for (int z = (center.getZ() - RANGE) >> 4; z <= (center.getZ() + RANGE) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    if (!(entity instanceof EnchantingTableBlockEntity) || entity.isRemoved()) continue;
                    var pos = entity.getBlockPos();
                    if (pos.distToCenterSqr(player.position()) > RANGE * RANGE || !hasFullPower(level, pos)) continue;
                    player.addEffect(new MobEffectInstance(ModEffects.MANA_TIDE, AURA_TICKS, 0, true, false, true));
                    return player.hasEffect(ModEffects.MANA_TIDE);
                }
            }
        }
        return false;
    }

    // Mirror EnchantmentMenu: sum one table's valid bonuses before truncating to an integer.
    private static boolean hasFullPower(ServerLevel level, BlockPos table) {
        float power = 0;
        for (var offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            var shelf = table.offset(offset);
            if (!level.hasChunkAt(shelf) || !level.hasChunkAt(table.offset(offset.getX() / 2, offset.getY(), offset.getZ() / 2))
                    || !EnchantingTableBlock.isValidBookShelf(level, table, offset)) continue;
            power += level.getBlockState(shelf).getEnchantPowerBonus(level, shelf);
        }
        return (int) power >= 15;
    }
}
