package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.joml.Vector3f;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class FlowerRot extends MobEffect {
    public static final DeferredHolder<MobEffect, FlowerRot> ROT = ModEffects.FLOWER_ROT;
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ProgrammableStaff.MODID, "flower_rot"));
    private static final String DATA = ProgrammableStaff.MODID + ":flower_rot";
    private static final double CONTACT = 3.0;
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(.89f, .015f, .055f), 1.25f);

    FlowerRot() {
        super(MobEffectCategory.HARMFUL, 0xb40832);
    }

    // The infinite effect is itself the infection. The extra data only remembers its origin and clock.
    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance instance) {
        cures.clear();
    }

    @SubscribeEvent
    public static void preventCure(MobEffectEvent.Remove event) {
        if (event.getEffect().equals(ROT) && event.getEntity().isAlive()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void permitRot(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(ROT) && event.getResult() == MobEffectEvent.Applicable.Result.DEFAULT) {
            event.setResult(eligible(event.getEntity()) ? MobEffectEvent.Applicable.Result.APPLY
                    : MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private static boolean eligible(LivingEntity entity) {
        return entity.isAlive() && !(entity instanceof ArmorStand) && !entity.isSpectator()
                && !(entity instanceof Player player && player.isCreative());
    }

    static boolean susceptible(LivingEntity entity) {
        return eligible(entity) && !entity.hasEffect(ROT);
    }

    private static boolean protectedPlayer(ServerLevel level, LivingEntity victim, UUID owner) {
        if (!(victim instanceof Player player) || owner.equals(victim.getUUID())) return false;
        if (!level.getServer().isPvpAllowed()) return true;
        ServerPlayer caster = level.getServer().getPlayerList().getPlayer(owner);
        return caster != null && !player.canHarmPlayer(caster);
    }

    private static CompoundTag startClock(LivingEntity victim, UUID owner, long time) {
        CompoundTag data = new CompoundTag();
        data.putUUID("source", owner);
        data.putLong("nextSpread", time + 20);
        data.putLong("nextHurt", time + 40);
        victim.getPersistentData().put(DATA, data);
        return data;
    }

    static void infect(ServerLevel level, LivingEntity victim, UUID owner) {
        infect(level, victim, owner, false);
    }

    static void infect(ServerLevel level, LivingEntity victim, UUID owner, boolean exempt) {
        if (exempt && owner.equals(victim.getUUID())) return;
        if (TimeStop.frozen(victim) || !susceptible(victim) || protectedPlayer(level, victim, owner)) return;
        if (victim.addEffect(new MobEffectInstance(ROT, MobEffectInstance.INFINITE_DURATION, 0, false, true, true))) {
            startClock(victim, owner, level.getGameTime()).putBoolean("exempt", exempt);
            level.sendParticles(CRIMSON, victim.getX(), victim.getY(.6), victim.getZ(), 7, .25, .35, .25, .02);
        }
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 5 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity carrier, int amplifier) {
        if (!(carrier.level() instanceof ServerLevel level) || !eligible(carrier)) return true;
        var data = carrier.getPersistentData().getCompound(DATA);
        if (!data.hasUUID("source")) {
            // Also support effects granted directly by a command.
            data = startClock(carrier, carrier.getUUID(), level.getGameTime());
        }
        UUID owner = data.getUUID("source");
        if (protectedPlayer(level, carrier, owner)) return true;
        long now = level.getGameTime();
        if (now >= data.getLong("nextSpread")) {
            data.putLong("nextSpread", now + 20);
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class,
                    carrier.getBoundingBox().inflate(CONTACT), FlowerRot::susceptible)) {
                if (carrier.distanceToSqr(other) <= CONTACT * CONTACT) infect(level, other, owner, data.getBoolean("exempt"));
            }
        }
        if (now >= data.getLong("nextHurt")) {
            data.putLong("nextHurt", now + 40);
            var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE);
            carrier.hurt(new DamageSource(type), 2.0F);
        }
        return true;
    }

    // Non-death player replacement (such as returning from the End) must not cure the carrier.
    @SubscribeEvent
    public static void clonePlayer(PlayerEvent.Clone event) {
        if (event.isWasDeath() || !event.getOriginal().hasEffect(ROT)) return;
        var copy = event.getEntity();
        copy.getPersistentData().put(DATA, event.getOriginal().getPersistentData().getCompound(DATA).copy());
        if (!copy.hasEffect(ROT)) copy.addEffect(new MobEffectInstance(ROT, MobEffectInstance.INFINITE_DURATION));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !victim.hasEffect(ROT)) return;
        var pos = victim.blockPosition();
        level.sendParticles(CRIMSON, victim.getX(), victim.getY(.45), victim.getZ(), 32, .44, .52, .44, .04);
        if (!plantRose(level, victim, pos)) victim.spawnAtLocation(Items.ROSE_BUSH);
    }

    private static boolean plantRose(ServerLevel level, LivingEntity victim, BlockPos pos) {
        var bush = Blocks.ROSE_BUSH.defaultBlockState();
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || !level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above())
                || !level.getWorldBorder().isWithinBounds(pos) || !level.isEmptyBlock(pos)
                || !level.isEmptyBlock(pos.above()) || !bush.canSurvive(level, pos)) return false;
        var data = victim.getPersistentData().getCompound(DATA);
        if (data.hasUUID("source")) {
            var owner = level.getServer().getPlayerList().getPlayer(data.getUUID("source"));
            if (owner != null && !level.mayInteract(owner, pos)) return false;
        }
        var lower = BlockSnapshot.create(level.dimension(), level, pos);
        var upper = BlockSnapshot.create(level.dimension(), level, pos.above());
        DoublePlantBlock.placeAt(level, bush, pos, 2);
        if (EventHooks.onMultiBlockPlace(victim, List.of(lower, upper), Direction.UP)
                || !level.getBlockState(pos).is(Blocks.ROSE_BUSH)
                || !level.getBlockState(pos.above()).is(Blocks.ROSE_BUSH)) {
            upper.restore(2);
            lower.restore(2);
            return false;
        }
        return true;
    }
}
