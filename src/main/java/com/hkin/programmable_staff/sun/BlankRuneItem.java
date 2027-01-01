package com.hkin.programmable_staff.sun;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Throw a single physical blank vertically. Neither launch nor reaching altitude grants a heart. */
public final class BlankRuneItem extends Item {
    static final String LIFT = "programmable_staff_sky_rune";

    public BlankRuneItem() { super(new Properties()); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || player.getXRot() > -80 || player.getY() >= 1000)
            return InteractionResultHolder.pass(held);
        if (level instanceof ServerLevel server) {
            var p = player.getEyePosition();
            var entity = new ItemEntity(server, p.x, p.y, p.z, held.copyWithCount(1), 0, 3, 0);
            entity.setThrower(player);
            entity.setNoGravity(true);
            entity.setPickUpDelay(20);
            entity.getPersistentData().putInt(LIFT, 1);
            if (!server.addFreshEntity(entity)) return InteractionResultHolder.fail(held);
            held.consume(1, player);
            player.getCooldowns().addCooldown(this, 15);
            server.playSound(null, entity.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1, .8f);
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide());
    }

    static void fly(ServerLevel level, ItemEntity item, int t) {
        if (t == 0) return;
        // After 90 seconds or on contact with a roof, return to ordinary gravity.
        if (t > 1800 || item.verticalCollision || item.isInWater() || item.isInLava()) {
            release(item);
            return;
        }
        item.getPersistentData().putInt(LIFT, t + 1);
        if (item.getY() < 1016) {
            item.setDeltaMovement(0, Math.min(3, 1016 - item.getY()), 0);
        } else {
            if (item.getDeltaMovement().lengthSqr() > 0 && item.getOwner() instanceof Player p) {
                p.displayClientMessage(Component.translatable("sun.programmable_staff.sky"), true);
            }
            item.setDeltaMovement(Vec3.ZERO);
        }
        if (t % 3 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, item.getX(), item.getY(), item.getZ(), 3, .1, .4, .1, .04);
    }

    static void release(ItemEntity item) {
        item.getPersistentData().remove(LIFT);
        item.setNoGravity(false);
        item.setDeltaMovement(Vec3.ZERO);
    }
}
