package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.spell.CelestialTerrain;
import com.hkin.programmable_staff.spell.SpellSounds;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

import static com.hkin.programmable_staff.sun.CultivatedStar.Phase.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SunQuest {
    private SunQuest() {}

    // Vanilla small fireballs set fire on a block hit without checking player build permissions.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void flare(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof SmallFireball fire) || !fire.getTags().contains(SunLife.FLARE)
                || !(fire.level() instanceof ServerLevel level)) return;
        if (fire.getOwner() instanceof ServerPlayer owner) {
            if (event.getRayTraceResult() instanceof EntityHitResult hit
                    && hit.getEntity() instanceof LivingEntity target && SunLife.exposed(level,owner,target)) return;
            if (event.getRayTraceResult() instanceof BlockHitResult hit && CelestialTerrain.allowed(level,owner)
                    && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
                var pos = hit.getBlockPos().relative(hit.getDirection());
                if (level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos) && level.isEmptyBlock(pos)
                        && Blocks.FIRE.defaultBlockState().canSurvive(level,pos))
                    CelestialTerrain.change(level,owner,pos,Blocks.FIRE);
            }
        }
        event.setCanceled(true);
        fire.discard();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sun_crown").executes(ctx -> {
            var p = ctx.getSource().getPlayerOrException();
            var data = SunLedger.get(p.server);
            if (!data.crowned.contains(p.getUUID())) {
                p.sendSystemMessage(Component.translatable("sun.programmable_staff.locked"));
                return 0;
            }
            boolean show = data.hidden.remove(p.getUUID());
            if (!show) data.hidden.add(p.getUUID());
            data.changed();
            p.sendSystemMessage(Component.translatable("sun.programmable_staff." + (show ? "show" : "hide")));
            return 1;
        }));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) SunLedger.get(p.server).sync = true;
    }

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) SunLedger.get(p.server).sync = true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        var data = SunLedger.get(server);
        boolean moving = false;
        if (!data.stars.isEmpty()) {
            data.impacts = 0;
            data.activeTerrainStars = 0;
            for (var s : data.stars) {
                if (s.wave != null) ++data.impacts;
                if (s.stable || s.chilled>1 || !(s.mature() || s.phase==CHILD)) continue;
                var level = server.getLevel(s.dimension);
                if (level != null && s.center.y<=level.getMaxBuildHeight()+64
                        && level.hasChunkAt(BlockPos.containing(s.center)) && SunLedger.builder(level,s)!=null)
                    ++data.activeTerrainStars;
            }
            // A body can change dimension, not its place in the clock. Never simulate it twice.
            for (var s : List.copyOf(data.stars)) {
                var level = server.getLevel(s.dimension);
                if (level == null) continue;
                s.previous = s.center;
                if (SunMotion.frozen(level, s)) continue;
                if (s.merging()) {
                    if (supernova(level, data, s)) {
                        data.stars.remove(s);
                        data.changed();
                    }
                    continue;
                }
                SunMotion.advance(level, data, s);
                moving |= s.velocity.lengthSqr() > .0001;
                level = server.getLevel(s.dimension);
                if (level == null) continue;
                boolean loaded = level.hasChunkAt(BlockPos.containing(s.center));
                if (s.phase == EGG && !loaded) continue;
                ++s.age;
                if (s.phase == EGG && s.age >= CultivatedStar.DECAY) {
                    SunSignals.chime(level, s.center, true);
                    data.stars.remove(s);
                    data.changed();
                    continue;
                }
                if (loaded) SunLife.advance(level, data, s);
                SunSignals.inspect(level, s);
            }
            if (data.stars.size() >= 2) collisions(server, data);
            data.setDirty();
        }
        if (data.sync || server.getTickCount() % 10 == 0) data.deliver(server);
        SunSignals.sync(server, data, moving);
    }

    static void collisions(MinecraftServer server, SunLedger data) {
        var dark = data.stars.stream().filter(b -> b.phase == DARK).toList();
        if (dark.isEmpty()) return;
        for (var a : List.copyOf(data.stars)) {
            if (a.phase != SUN) continue;
            var level = server.getLevel(a.dimension);
            if (level == null || SunMotion.frozen(level, a)) continue;
            CultivatedStar b = null;
            double first = 2;
            for (var candidate : dark) {
                if (candidate.dimension != a.dimension || candidate.phase != DARK) continue;
                double time = SunMotion.contactTime(a, candidate);
                if (time < 0 || time >= first || SunMotion.frozen(level,candidate)) continue;
                first = time;
                b = candidate;
            }
            if (b == null) continue;
            Vec3 sunAtContact = a.previous.lerp(a.center, first);
            Vec3 darkAtContact = b.previous.lerp(b.center, first);
            Vec3 contact = sunAtContact.lerp(darkAtContact, .4);
            Vec3 separation = sunAtContact.subtract(darkAtContact);
            if (separation.lengthSqr() > .0001) a.impactAxis = separation.normalize();
            // Consume both originals immediately, including when a third sun touches at the same tick.
            b.phase = MERGER;
            data.stars.remove(b);
            a.phase = MERGER;
            a.age = a.terrainCursor = a.heatCursor = a.chilled = 0;
            a.resetErosion();
            a.center = a.previous = contact;
            a.velocity = Vec3.ZERO;
            a.members.addAll(b.members);
            a.stable = false;
            a.inside.clear();
            a.wave = new ImpactWave();
            a.wave.advance(level,a,SunLedger.builder(level,a),++data.impacts);
            data.award(a, SunStep.COLLISION);
            data.changed();
            SunSignals.birth(level, a);
        }
    }

    private static boolean supernova(ServerLevel level, SunLedger data, CultivatedStar s) {
        // An integrated world starts ticking before the saved player joins.
        // Do not cancel the pending terrain work during that loading screen.
        if (s.wave != null && !level.getServer().isDedicatedServer() && level.getServer().getPlayerCount()==0)
            return false;
        ++s.age;
        var owner = SunLedger.builder(level, s);
        if (s.wave != null && s.wave.advance(level,s,owner,data.impacts)) s.wave = null;
        if (s.phase == FLASH) {
            if (s.age == 101) data.sync = true;
            boolean complete = s.terrainCursor < 0 || SunTerrain.crater(level, s, owner);
            if (complete) s.terrainCursor = -1;
            return complete && s.wave == null && s.age > 100;
        }
        if (s.age < CultivatedStar.COLLAPSE) {
            if (s.age % 60 == 1 && s.age < 500)
                SpellSounds.burst(level, s.center, SoundEvents.RESPAWN_ANCHOR_CHARGE, 12, .5f + s.age*.002f);
            if (s.age >= 100 && s.age % 4 == 0) {
                var area = new AABB(s.center,s.center).inflate(128);
                for (var e : level.getEntities((Entity)null, area, Entity::isAlive)) {
                    if (e.isSpectator() || e.distanceToSqr(s.center)>128*128 ||
                            e instanceof LivingEntity living && !SunLife.exposed(level,owner,living)) continue;
                    // The decorative rubble already spirals into the remnant. Pulling
                    // real sand/gravel entities into one voxel makes vanilla collisions
                    // quadratic. Let debris from outside the impact fall normally.
                    if (e instanceof FallingBlockEntity) continue;
                    SunLife.tug(e,s.center.subtract(e.getBoundingBox().getCenter()),.18 + s.age*.0009);
                }
            }
            return false;
        }

        s.phase = FLASH;
        s.age = 0;
        data.award(s, SunStep.NOVA);
        data.changed();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, s.center.x,s.center.y,s.center.z,10,12,12,12,.4);
        for (var player : level.players()) {
            player.playNotifySound(SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 2, .5f);
        }
        // Death can spawn additional entities. Resolve the initial victims once, without looking up
        // any chunks (especially those outside the simulation distance).
        var victims = new ArrayList<LivingEntity>();
        for (var entity : level.getAllEntities()) {
            if (entity instanceof LivingEntity living && living.distanceToSqr(s.center) <= 3000.*3000)
                victims.add(living);
        }
        for (var target : victims) {
            if (!SunLife.exposed(level,owner,target)) continue;
            var delta = target.position().subtract(s.center);
            double dist = delta.length();
            if (dist > 3000) continue;
            target.igniteForSeconds(dist > 1000 ? 4 : 12);
            target.hurt(level.damageSources().magic(),
                    dist <= 256 ? 12500 : dist <= 512 ? 400 : dist <= 1000 ? 60 : 8);
            if (target instanceof ServerPlayer player && dist <= 32 && player.isAlive())
                data.award(player.getUUID(), SunStep.SURVIVE);
            if (target.isAlive()) {
                target.push(delta.normalize().scale(dist <= 1000 ? 3.5 : .8).add(0,.6,0));
                target.hurtMarked = true;
            }
        }
        return false;
    }
}
