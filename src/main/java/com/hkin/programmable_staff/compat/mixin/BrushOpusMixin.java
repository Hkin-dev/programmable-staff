package com.hkin.programmable_staff.compat.mixin;

import com.hkin.programmable_staff.alchemy.OpusItems;
import com.hkin.programmable_staff.alchemy.OpusLoot;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrushableBlockEntity.class)
abstract class BrushOpusMixin {
    @Shadow private ResourceKey<LootTable> lootTable;

    // Vanilla only retains the first result. Roll once when the table is resolved,
    // persist that decision across interrupted brushing, pay on completion only.
    @Inject(method="unpackLootTable", at=@At("HEAD"))
    private void programmable_staff$roll(Player player, CallbackInfo ci) {
        var brush = (BrushableBlockEntity)(Object)this;
        if (lootTable == null || !(brush.getLevel() instanceof ServerLevel level)) return;
        int n = OpusLoot.fragment(lootTable.location(), level.random);
        if (n > 0) brush.getPersistentData().putInt("programmable_staff_tablet", n);
    }

    @Inject(method="dropContent", at=@At("TAIL"))
    private void programmable_staff$reveal(Player player, CallbackInfo ci) {
        var brush = (BrushableBlockEntity)(Object)this;
        if (!(brush.getLevel() instanceof ServerLevel level)) return;
        var data = brush.getPersistentData();
        int n = data.getInt("programmable_staff_tablet");
        if (n == 0) return;
        data.remove("programmable_staff_tablet");
        var p = brush.getBlockPos().relative(brush.getHitDirection());
        level.addFreshEntity(new ItemEntity(level, p.getX()+.5, p.getY()+.5, p.getZ()+.5, OpusItems.tablet(n)));
    }
}
