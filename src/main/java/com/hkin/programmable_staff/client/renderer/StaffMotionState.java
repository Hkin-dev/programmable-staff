package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class StaffMotionState {
    private static final Map<LivingEntity, EnumMap<InteractionHand, State>> STATES = new WeakHashMap<>();
    private static Object world;
    private static final class State {
        Item item;
        boolean using;
        int lastUseTicks, requiredTicks;
        StaffMotionCurve.Pose initial = StaffMotionCurve.IDLE, end = StaffMotionCurve.IDLE;
        double endTick = -100;
        boolean fired;
    }
    private StaffMotionState() { }
    private static State state(LivingEntity entity, InteractionHand hand) {
        var hands = STATES.computeIfAbsent(entity, ignored -> new EnumMap<>(InteractionHand.class));
        var state = hands.computeIfAbsent(hand, ignored -> new State());
        Item item = entity.getItemInHand(hand).getItem();
        if (state.item != item) { state = new State(); state.item = item; hands.put(hand, state); }
        return state;
    }
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != world) { STATES.clear(); world = level; }
        if (level == null || Minecraft.getInstance().isPaused()) return;
        for (var player : level.players()) {
            for (var hand : InteractionHand.values()) {
                if (!(player.getItemInHand(hand).getItem() instanceof StaffItem staff) || !player.isAlive()) {
                    var hands = STATES.get(player); if (hands != null) hands.remove(hand);
                    continue;
                }
                State s = state(player, hand);
                boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
                if (using && (!s.using || player.getTicksUsingItem() < s.lastUseTicks)) {
                    s.initial = StaffMotionCurve.release((float)(player.tickCount - s.endTick), s.end, s.fired);
                    s.endTick = -100;
                    s.fired = false;
                }
                if (!using && s.using && !s.fired) {
                    s.endTick = player.tickCount;
                    // Last rendered charge is retained so a cancelled short chant eases back too.
                }
                if (using && !s.fired) {
                    // Arm, hand and shadow passes share this tick's rune-program calculation.
                    s.requiredTicks = staff.chantDurationTicks(player.getItemInHand(hand));
                    s.end = StaffMotionCurve.charge(player.getTicksUsingItem(), s.requiredTicks, s.initial);
                }
                s.using = using;
                s.lastUseTicks = using ? player.getTicksUsingItem() : 0;
            }
        }
    }
    public static void released(LivingEntity entity, InteractionHand hand) {
        if (!(entity.getItemInHand(hand).getItem() instanceof StaffItem) || !entity.isAlive()) return;
        State s = state(entity, hand);
        s.endTick = entity.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        s.end = StaffMotionCurve.charge(1, 1, StaffMotionCurve.IDLE);
        s.fired = true;
        s.using = entity.isUsingItem() && entity.getUsedItemHand() == hand;
    }
    public static StaffMotionCurve.Pose sample(LivingEntity entity, InteractionHand hand, float partial) {
        if (entity == null || !entity.isAlive() || !(entity.getItemInHand(hand).getItem() instanceof StaffItem staff)) return StaffMotionCurve.IDLE;
        State s = state(entity, hand);
        float age = (float)(entity.tickCount + partial - s.endTick);
        if (s.fired) return StaffMotionCurve.release(Math.max(0, age), s.end, true);
        if (entity.isUsingItem() && entity.getUsedItemHand() == hand) {
            int required = s.using && s.requiredTicks > 0 ? s.requiredTicks : staff.chantDurationTicks(entity.getItemInHand(hand));
            return StaffMotionCurve.charge(entity.getTicksUsingItem() + partial, required, s.initial);
        }
        return StaffMotionCurve.release(Math.max(0, age), s.end, false);
    }
}
