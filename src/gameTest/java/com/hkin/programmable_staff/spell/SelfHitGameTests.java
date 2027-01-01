package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.component.StaffData;
import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.event.ModProjectileEvents;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static com.hkin.programmable_staff.spell.ContentFixtures.*;
import static com.hkin.programmable_staff.spell.TriggerFixtures.RUNE_TNT_COLLISION;

@GameTestHolder("programmable_staff")
@PrefixGameTestTemplate(false)
public final class SelfHitGameTests {
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);

    // GameTestHelper's mock server player always reports creative mode.
    private static ServerPlayer player(ServerLevel level, String name, Vec3 pos) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.moveTo(pos);
        return player;
    }

    private static void reset(ServerPlayer p) {
        p.setHealth(20);
        p.invulnerableTime = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.removeAllEffects();
        p.clearFire();
    }

    private static void cast(GameTestHelper h, ServerPlayer p, ResourceLocation... ids) {
        var stack = new ItemStack(MASTER_STAFF.get());
        var data = new StaffData(800, (int)h.getLevel().getGameTime(), 0, 0, List.of(ids));
        stack.set(ModDataComponents.STAFF_DATA.get(), data);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(StaffCasting.performCast(h.getLevel(), p, InteractionHand.MAIN_HAND, stack,
                data, data.runes(), 60, 1, SOUTH) > 0, "Cast failed " + data.runes());
    }

    private static <T extends Entity> T find(ServerPlayer p, Class<T> type) {
        return p.level().getEntitiesOfClass(type, p.getBoundingBox().inflate(8),
                e -> StaffCasting.casterUuid(e).filter(p.getUUID()::equals).isPresent()).getFirst();
    }

    private static void returnTo(Projectile shot, ServerPlayer p) {
        // First leave the shooter, then sweep the whole player in a single tick.
        shot.setPos(p.position().add(0, 1, -4));
        shot.setDeltaMovement(SOUTH);
        shot.tick();
        shot.setPos(p.position().add(0, 1, -2));
        shot.setDeltaMovement(SOUTH.scale(3));
        shot.tick();
    }

    @GameTest(template = "survival_qa_room", batch = "self_return", timeoutTicks = 120)
    public static void returningShotsAndRays(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(level, "returning", h.absoluteVec(new Vec3(4, 32, 4)));
        h.runAfterDelay(80, () -> {
            boolean original = level.getServer().isPvpAllowed();
            try {
                for (boolean pvp : List.of(false, true)) {
                    level.getServer().setPvpAllowed(pvp);
                    for (var rune : List.of(RUNE_MINI_MAGIC_BOLT, RUNE_MAGIC_BOLT, RUNE_SAW_BLADE,
                            RUNE_ARROW, RUNE_MAGIC_ARROW, RUNE_ICICLE)) {
                        reset(p);
                        cast(h, p, rune.getId());
                        var shot = find(p, Projectile.class);
                        returnTo(shot, p);
                        h.assertTrue(p.getHealth() < 20, "No self-hit " + rune.getId() + " pvp=" + pvp);
                        if (rune == RUNE_ICICLE) {
                            h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "No chill");
                            for (var shard : level.getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(8)))
                                shard.discard();
                        }
                        shot.discard();
                    }
                    reset(p);
                    cast(h, p, RUNE_LIGHTSABER.getId());
                    cast(h, p, SPELL_RUNE.getId());
                    h.assertTrue(p.getHealth() == 20, "Outgoing ray hit its launch point");
                    cast(h, p, RUNE_TURNBACK.getId(), RUNE_LIGHTSABER.getId());
                    h.assertTrue(p.getHealth() == 13, "Returning saber missed or hit twice " + p.getHealth());
                    reset(p);
                    var wall = BlockPos.containing(p.getEyePosition().add(0, 0, 1.2));
                    level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                    try {
                        cast(h, p, RUNE_RICOCHET.getId(), RUNE_LIGHTSABER.getId());
                        h.assertTrue(p.getHealth() == 13, "Reflected saber missed");
                        reset(p);
                        cast(h, p, RUNE_RICOCHET.getId(), RUNE_MINI_MAGIC_BOLT.getId());
                        var bolt = find(p, ElementalProjectile.class);
                        bolt.tick();
                        FlightRune.after(bolt);
                        h.assertTrue(bolt.getDeltaMovement().z < 0 && p.getHealth() == 20, "No wall rebound");
                        bolt.tick();
                        h.assertTrue(p.getHealth() == 18, "Short rebound skipped shooter");
                        bolt.discard();
                    } finally {
                        level.removeBlock(wall, false);
                    }
                    for (String kind : List.of("spark", "lightsaber")) {
                        reset(p);
                        var state = new StaffCasting.CastState();
                        state.caster = p;
                        state.casterUuid = p.getUUID();
                        state.triggered = true;
                        var def = RuneCatalog.base(kind);
                        def.shot().fire(level, p, state, p.position().add(0, 1, -2), SOUTH, def);
                        h.assertTrue(p.getHealth() == 20 - def.damage(), "Remote ray missed " + kind);
                    }
                }
            } finally {
                level.getServer().setPvpAllowed(original);
                level.getServer().getPlayerList().remove(p);
            }
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "self_contact", timeoutTicks = 120)
    public static void contactAndExplosions(GameTestHelper h) {
        var level = h.getLevel();
        var base = h.absoluteVec(new Vec3(4, 40, 4));
        var p = player(level, "contact", base);
        var other = player(level, "bystander", base.add(1.5, 0, 0));
        h.runAfterDelay(80, () -> {
            boolean original = level.getServer().isPvpAllowed();
            try {
                level.getServer().setPvpAllowed(false);
                h.assertTrue(!p.hurt(level.damageSources().indirectMagic(p, p), 1), "Changed vanilla PvP rules");
                cast(h, p, RUNE_ICICLE.getId());
                var ice = find(p, ElementalProjectile.class);
                returnTo(ice, other);
                h.assertTrue(other.getHealth() == 20 && !other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "Ice hurt or slowed a different player with PvP off");
                var shard = find(p, ElementalProjectile.class);
                h.assertTrue(shard.isShard(), "Missing ice fragment");
                shard.setPos(base.add(0, 1, 1));
                shard.setDeltaMovement(SOUTH.scale(-1.5));
                shard.tick();
                h.assertTrue(p.getHealth() == 18 && p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "First-tick shard crossing missed the caster");
                for (var s : level.getEntitiesOfClass(ElementalProjectile.class, p.getBoundingBox().inflate(8))) s.discard();
                reset(p);
                cast(h, p, RUNE_BLACK_HOLE.getId());
                var well = find(p, ElementalProjectile.class);
                well.setPos(base.add(0, 1, .8));
                reset(p);
                reset(other);
                BlackHole.attract(level, well);
                h.assertTrue(p.getDeltaMovement().z > 0 && other.getDeltaMovement().lengthSqr() == 0, "Pull");
                BlackHole.contact(level, well, p);
                h.assertTrue(p.getHealth() == 18, "Core");
                reset(p);
                BlackHole.collapse(level, well, well.position());
                h.assertTrue(p.getHealth() == 12 && other.getHealth() == 20, "Collapse with PvP off");
                level.getServer().setPvpAllowed(true);
                BlackHole.collapse(level, well, well.position());
                h.assertTrue(other.getHealth() == 12, "Collapse with PvP on");
                level.getServer().setPvpAllowed(false);
                well.discard();
                other.moveTo(base.add(9, 0, 0));
                reset(p);
                cast(h, p, RUNE_TNT_COLLISION.getId(), SPELL_RUNE.getId());
                var tnt = find(p, PrimedTnt.class);
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(tnt));
                h.assertTrue(!tnt.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED), "TNT triggered on launch");
                tnt.setPos(base.add(0, 0, 4));
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(tnt));
                tnt.setPos(base);
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(tnt));
                h.assertTrue(tnt.getTags().contains(StaffCasting.TAG_TRIGGER_RELEASED), "TNT missed caster");
                tnt.setPos(base.add(0, 0, 4));
                tnt.setFuse(1);
                tnt.tick();
                h.assertTrue(p.getHealth() < 20, "TNT explosion");
                reset(p);
                cast(h, p, RUNE_HARMLESS.getId(), RUNE_FIREBALL.getId());
                var safe = find(p, LargeFireball.class);
                safe.setPos(base.add(0, 1, 2));
                safe.setDeltaMovement(SOUTH.reverse());
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(safe));
                h.assertTrue(safe.isRemoved() && p.getHealth() == 20, "Harmless fireball on return");
                cast(h, p, RUNE_FIREBALL.getId());
                var fire = find(p, LargeFireball.class);
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(fire));
                h.assertTrue(!fire.isRemoved(), "Fireball triggered on launch");
                fire.setPos(base.add(0, 1, 6));
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(fire));
                fire.setPos(base.add(0, 1, 2));
                ModProjectileEvents.onEntityTick(new EntityTickEvent.Post(fire));
                h.assertTrue(fire.isRemoved() && p.getHealth() < 20, "Fireball failed to re-arm");
            } finally {
                level.getServer().setPvpAllowed(original);
                level.getServer().getPlayerList().remove(p);
                level.getServer().getPlayerList().remove(other);
            }
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "gate_self_off", timeoutTicks = 350)
    public static void gatePvpOff(GameTestHelper h) { gate(h, false); }

    @GameTest(template = "survival_qa_room", batch = "gate_self_on", timeoutTicks = 350)
    public static void gatePvpOn(GameTestHelper h) { gate(h, true); }

    private static void gate(GameTestHelper h, boolean pvp) {
        var level = h.getLevel();
        var base = h.absoluteVec(new Vec3(4, 46, 4));
        var p = player(level, "gate_caster", base);
        var other = player(level, "gate_target", base.add(2, 0, 0));
        for (var target : List.of(p, other)) {
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
            target.setHealth(100);
        }
        boolean original = level.getServer().isPvpAllowed();
        h.assertTrue(HeavenGate.open(level, p, base, SOUTH, true, 0, SpellDamage.NONE, false), "Gate");
        h.runAfterDelay(210, () -> level.getServer().setPvpAllowed(pvp));
        h.runAfterDelay(320, () -> {
            try {
                h.assertTrue(p.getHealth() == 60 && other.getHealth() == (pvp ? 60 : 100),
                        "Gate pvp=" + pvp + " owner=" + p.getHealth() + " other=" + other.getHealth());
            } finally {
                level.getServer().setPvpAllowed(original);
                level.getServer().getPlayerList().remove(p);
                level.getServer().getPlayerList().remove(other);
            }
            h.succeed();
        });
    }

    private static ResourceLocation guard(boolean isolate) {
        return ResourceLocation.fromNamespaceAndPath("programmable_staff", isolate ? "rune_self_isolation" : "rune_self_protection");
    }

    @GameTest(template = "survival_qa_room", batch = "guard_scope", timeoutTicks = 130)
    public static void guardedCastOnlyProtectsItsCaster(GameTestHelper h) {
        var level = h.getLevel();
        var base = h.absoluteVec(new Vec3(4.5, 48, 4.5));
        var caster = player(level, "guard_owner", base);
        var other = player(level, "guard_other", base.add(1.5, 0, 0));
        h.runAfterDelay(80, () -> {
            boolean original = level.getServer().isPvpAllowed();
            try {
                level.getServer().setPvpAllowed(true);
                for (boolean isolate : List.of(false, true)) {
                    reset(caster);
                    reset(other);
                    cast(h, caster, guard(isolate), RUNE_MAGIC_BOLT.getId());
                    var guarded = find(caster, Projectile.class);
                    cast(h, caster, RUNE_MAGIC_BOLT.getId());
                    var bare = level.getEntitiesOfClass(Projectile.class, caster.getBoundingBox().inflate(3),
                            e -> e != guarded && e.getOwner() == caster).getFirst();
                    caster.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    returnTo(guarded, caster);
                    h.assertTrue(caster.getHealth() == 20, "Protection lost on hand swap");
                    guarded.discard();
                    returnTo(bare, caster);
                    h.assertTrue(caster.getHealth() == 10, "Protection leaked to the next cast");
                    bare.discard();
                    reset(caster);
                    cast(h, caster, guard(isolate), RUNE_BLACK_HOLE.getId());
                    var well = find(caster, ElementalProjectile.class);
                    well.setPos(base.add(0, 1, .8));
                    BlackHole.collapse(level, well, well.position());
                    h.assertTrue(caster.getHealth() == 20 && caster.getDeltaMovement().lengthSqr() == 0
                            && other.getHealth() == 12 && other.getDeltaMovement().lengthSqr() > 0, "Black hole scope");
                    well.discard();
                    reset(other);
                    cast(h, caster, guard(isolate), RUNE_TNT.getId());
                    var tnt = find(caster, PrimedTnt.class);
                    tnt.setPos(base.add(0, 0, 5));
                    tnt.setDeltaMovement(Vec3.ZERO);
                    tnt.setFuse(1);
                    tnt.tick();
                    h.assertTrue(caster.getHealth() == 20 && caster.getDeltaMovement().lengthSqr() == 0
                            && other.getHealth() < 20 && other.getDeltaMovement().lengthSqr() > 0, "Explosion scope");
                    reset(other);
                    cast(h, other, guard(isolate), RUNE_MAGIC_BOLT.getId());
                    var incoming = find(other, Projectile.class);
                    returnTo(incoming, caster);
                    h.assertTrue(caster.getHealth() == 10, "Another player's spell must still hurt");
                    incoming.discard();
                }
            } finally {
                level.getServer().setPvpAllowed(original);
                level.getServer().getPlayerList().remove(caster);
                level.getServer().getPlayerList().remove(other);
            }
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "guard_status", timeoutTicks = 130)
    public static void guardKeepsOnlyAllowedEffects(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(level, "guard_status", h.absoluteVec(new Vec3(4, 64, 4)));
        h.runAfterDelay(80, () -> {
            try {
                for (boolean isolate : List.of(false, true)) {
                    reset(p);
                    p.setHealth(10);
                    cast(h, p, guard(isolate), TriggerFixtures.RUNE_MINI_MAGIC_BOLT_TIMER.getId(),
                            ResourceLocation.fromNamespaceAndPath("programmable_staff", "rune_effect_heal"),
                            ResourceLocation.fromNamespaceAndPath("programmable_staff", "rune_effect_poison"),
                            RUNE_MAGIC_BOLT.getId());
                    var shot = find(p, ElementalProjectile.class);
                    StaffCasting.releaseStoredSpell(shot, false, p.position().add(0, 1, -3));
                    shot.discard();
                    var child = find(p, Projectile.class);
                    returnTo(child, p);
                    h.assertTrue(p.getHealth() == (isolate ? 10 : 14) && !p.hasEffect(MobEffects.POISON),
                            "Incorrect child damage or status filtering");
                    child.discard();
                    cast(h, p, guard(isolate), RUNE_TURNBACK.getId(), RUNE_LIGHTSABER.getId());
                    h.assertTrue(p.getHealth() == (isolate ? 10 : 14), "Returning ray damaged caster");
                }
            } finally {
                level.getServer().getPlayerList().remove(p);
            }
            h.succeed();
        });
    }

    @GameTest(template = "survival_qa_room", batch = "guard_mob", timeoutTicks = 130)
    public static void guardedSummonAndLightning(GameTestHelper h) {
        var level = h.getLevel();
        var base = h.absoluteVec(new Vec3(4.5, 45, 4.5));
        var p = player(level, "guard_mob", base);
        h.runAfterDelay(80, () -> {
            try {
                for (boolean isolate : List.of(false, true)) {
                    reset(p);
                    cast(h, p, guard(isolate), ResourceLocation.fromNamespaceAndPath("programmable_staff", "rune_spawn_zombie"));
                    returnTo(find(p, Projectile.class), p);
                    var zombie = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,
                            p.getBoundingBox().inflate(4)).getFirst();
                    zombie.setTarget(p);
                    zombie.doHurtTarget(p);
                    h.assertTrue(zombie.getTarget() == null && p.getHealth() == 20, "Summon targeted or hurt caster");
                    zombie.setPos(base.add(1.5, 0, 0));
                    float hp = zombie.getHealth();
                    StaffCasting.summonLightning(level, base, p.getUUID());
                    var bolt = find(p, net.minecraft.world.entity.LightningBolt.class);
                    bolt.tick();
                    h.assertTrue(p.getHealth() == 20 && !p.isOnFire() && zombie.getHealth() < hp, "Lightning scope");
                    bolt.discard();
                    zombie.discard();
                }
            } finally {
                level.getServer().getPlayerList().remove(p);
            }
            h.succeed();
        });
    }
}
