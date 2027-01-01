package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.spell.TimeStop;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class StaffMotionState {
    private static final Map<LivingEntity, EnumMap<InteractionHand, State>> STATES = new WeakHashMap<>();
    private static final Map<StaffMotionCurve.Track, LivingEntity> CONFIRMED = new IdentityHashMap<>();
    private static Object world;
    private record State(Item item, StaffMotionCurve.Track track) { }

    private StaffMotionState() { }

    private static StaffMotionCurve.Track track(LivingEntity entity, InteractionHand hand) {
        var hands = STATES.computeIfAbsent(entity, ignored -> new EnumMap<>(InteractionHand.class));
        var state = hands.get(hand);
        Item item = entity.getItemInHand(hand).getItem();
        if (state == null || state.item != item) {
            state = new State(item, new StaffMotionCurve.Track());
            hands.put(hand, state);
        }
        return state.track;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level != world) { STATES.clear(); CONFIRMED.clear(); world = level; }
        if (level == null || mc.isPaused()) return;
        for (var player : level.players()) {
            for (var hand : InteractionHand.values()) {
                var stack = player.getItemInHand(hand);
                if (!(stack.getItem() instanceof StaffItem staff) || !player.isAlive()) {
                    var hands = STATES.get(player);
                    if (hands != null) hands.remove(hand);
                    continue;
                }
                if (TimeStop.frozen(player)) continue;
                boolean held = player.isUsingItem() && player.getUsedItemHand() == hand;
                int elapsed = held ? staff.activeChantTicks(player, stack, player.getTicksUsingItem()) : 0;
                track(player, hand).update(player.tickCount, held, held && StaffItem.isAutomatic(stack),
                        elapsed, held ? staff.chantDurationTicks(stack) : 0);
            }
        }
    }

    public static void released(LivingEntity entity, InteractionHand hand) {
        if (!(entity.getItemInHand(hand).getItem() instanceof StaffItem) || !entity.isAlive()) return;
        // Packets run before the client ticks. The timer may already have wrapped to
        // the next frame while tickCount still belongs to the previous one.
        CONFIRMED.put(track(entity, hand), entity);
    }

    @SubscribeEvent
    public static void beginFrame(RenderFrameEvent.Pre event) {
        if (CONFIRMED.isEmpty()) return;
        double partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        CONFIRMED.forEach((track, entity) -> track.fire(entity.tickCount + partial));
        CONFIRMED.clear();
    }

    static StaffMotionCurve.Sweep sweep(LivingEntity entity, InteractionHand hand, float partial) {
        if (!(entity instanceof Player) || !entity.isAlive() || entity.isFallFlying()
                || entity.isSwimming() || entity.isAutoSpinAttack()) return StaffMotionCurve.Sweep.REST;
        return track(entity, hand).sweep(entity.tickCount + (TimeStop.frozen(entity) ? 1.0 : (double) partial));
    }

    public static StaffMotionCurve.Pose sample(LivingEntity entity, InteractionHand hand, float partial) {
        if (entity == null || !entity.isAlive() || !(entity.getItemInHand(hand).getItem() instanceof StaffItem staff))
            return StaffMotionCurve.IDLE;
        float fraction = TimeStop.frozen(entity) ? 1 : partial;
        // Only players are ticked above. Keep providers that animate another living holder working.
        if (!(entity instanceof Player) && entity.isUsingItem() && entity.getUsedItemHand() == hand) {
            var stack = entity.getItemInHand(hand);
            int elapsed = staff.activeChantTicks(entity, stack, entity.getTicksUsingItem());
            return StaffMotionCurve.charge(elapsed + fraction, staff.chantDurationTicks(stack), StaffMotionCurve.IDLE);
        }
        return track(entity, hand).sample(entity.tickCount + (double) fraction);
    }
}
