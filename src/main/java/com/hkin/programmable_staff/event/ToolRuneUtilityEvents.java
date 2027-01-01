package com.hkin.programmable_staff.event;

import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.item.ToolRuneItem;
import com.hkin.programmable_staff.item.ToolRuneResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ToolRuneUtilityEvents {
    private ToolRuneUtilityEvents() {
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }

        Player player = event.getEntity();
        Level level = player.level();
        BlockPos pos = event.getPos();
        Direction face = event.getFace();
        ItemStack staffStack = player.getMainHandItem();
        if (!player.isShiftKeyDown()
                || player.isSpectator()
                || face == null
                || !(staffStack.getItem() instanceof StaffItem)
                || !level.getWorldBorder().isWithinBounds(pos)
                || !player.canInteractWithBlock(pos, 1.0D)
                || !level.mayInteract(player, pos)) {
            return;
        }

        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(pos).add(normal.scale(0.5D)),
                face,
                pos,
                false);

        for (ToolRuneItem rune : ToolRuneResolver.utilityToolsInSlotOrder(staffStack)) {
            ItemStack referenceStack = rune.referenceStack();
            UseOnContext context = new UseOnContext(
                    level,
                    player,
                    InteractionHand.MAIN_HAND,
                    referenceStack,
                    hit);
            boolean farmland = level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FARMLAND);
            InteractionResult result = referenceStack.useOn(context);
            if (result == InteractionResult.PASS) {
                continue;
            }

            event.setCanceled(true);
            if (result.consumesAction()) {
                if (!level.isClientSide() && !farmland && rune.toolKind()==ToolRuneItem.ToolKind.HOE
                        && level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
                    StaffProgress.give(player,"farm");
                    StaffProgress.tool(player,staffStack,8);
                }
                NeoForge.EVENT_BUS.post(new UtilityUseEvent(player, pos, face, rune));
                if (!level.isClientSide() && result.indicateItemUse()) {
                    staffStack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                }
            }
            return;
        }
    }

    public static final class UtilityUseEvent extends Event {
        private final Player player;
        private final BlockPos pos;
        private final Direction face;
        private final ToolRuneItem rune;

        public UtilityUseEvent(Player player, BlockPos pos, Direction face, ToolRuneItem rune) {
            this.player = player;
            this.pos = pos.immutable();
            this.face = face;
            this.rune = rune;
        }

        public Player player() {
            return player;
        }

        public BlockPos pos() {
            return pos;
        }

        public Direction face() {
            return face;
        }

        public ToolRuneItem rune() {
            return rune;
        }
    }
}
