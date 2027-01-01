package com.hkin.programmable_staff.alchemy;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.OpusPath;
import com.hkin.programmable_staff.spell.StaffCasting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.*;

import static com.hkin.programmable_staff.alchemy.OpusItems.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class MagnumOpus {
    private MagnumOpus() {}
    private static final String ABYSS = "programmable_staff_abyss", MIRROR = "programmable_staff_mirror",
            WASH = "programmable_staff_wash", LAST = "programmable_staff_last_reflection";
    // Only loaded ritual targets participate. Ordinary spell traffic does no additional
    // spatial queries outside a level with an active material.
    private static final Set<ItemEntity> targets = Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel && e.getEntity() instanceof ItemEntity i) {
            if (i.getItem().is(CHAOS.get())) i.setUnlimitedLifetime();
            if (i.getItem().is(PRIMA.get()) || i.getItem().is(MOON.get())) targets.add(i);
        }
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent e) {
        if (e.getLevel() instanceof ServerLevel && e.getEntity() instanceof ItemEntity i) targets.remove(i);
    }

    @SubscribeEvent public static void protect(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof ItemEntity i && (i.getItem().is(CHAOS.get())
                || i.getItem().is(MOON.get()) || i.getItem().is(SUN.get()))
                && (event.getSource().is(DamageTypeTags.IS_EXPLOSION) || event.getSource().is(DamageTypeTags.IS_FIRE)))
            event.setInvulnerable(true);
    }

    static void sound(ServerLevel l, Vec3 p, SoundEvent sound, float pitch) {
        l.playSound(null, p.x,p.y,p.z,sound, SoundSource.BLOCKS,1,pitch);
    }
    static void burst(ServerLevel l, Vec3 p, net.minecraft.core.particles.SimpleParticleType type, int count) {
        l.sendParticles(type,p.x,p.y,p.z,count,.22,.22,.22,.08);
    }

    static int floor(Level l) { return l.dimension() == Level.END ? 0 : -64; }
    static boolean abyss(Level l, double y) {
        return (l.dimension() == Level.END || l.dimension() == Level.OVERWORLD) && y < floor(l);
    }
    private static long elapsed(ItemEntity i) {
        return i.level().getGameTime() - i.getPersistentData().getLong(ABYSS);
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity i) || !i.isAlive() || !(i.level() instanceof ServerLevel l)) return;
        var stack = i.getItem();
        if (stack.is(CHAOS.get())) {
            if (!abyss(l,i.getY())) {
                i.getPersistentData().remove(ABYSS);
                return;
            }
            var tag = i.getPersistentData();
            if (!tag.contains(ABYSS)) tag.putLong(ABYSS,l.getGameTime());
            long age = elapsed(i);
            if (age > 30) { i.discard(); return; }
            if (age < 20) burst(l,i.position(), ParticleTypes.LARGE_SMOKE,3);
            else {
                if (age == 20) {
                    for (var player : l.players()) if (player.distanceToSqr(i) < 128*128)
                        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT,SoundSource.BLOCKS,1,.55f);
                }
                OpusPath.send(l,i.position(),i.position().add(0,128,0),true);
            }
        } else if (stack.is(PRIMA.get())) {
            var tag = i.getPersistentData();
            if (!tag.contains(WASH)) return;
            var charge = tag.getCompound(WASH);
            if (!dark(l,i) || l.getGameTime()-charge.getLong("start")>80) { fail(l,i); return; }
            var p = i.position();
            double t = .25*i.tickCount;
            l.sendParticles(ParticleTypes.ENCHANT,p.x+.5*Math.cos(t),p.y+.4,p.z+.5*Math.sin(t),0,0,-.3,0,1);
            i.setDeltaMovement(0, Math.clamp((charge.getDouble("height") + .12*charge.getInt("hits")-p.y)*.18,-.03,.03),0);
            i.hasImpulse = true;
        } else if (stack.is(MOON.get()) || stack.is(SUN.get()) || stack.is(STONE.get())) {
            Conjunction.tick(l,i);
        }
    }

    // Delegate transfers directly into inventory. Transform at the transfer boundary,
    // before the original ItemStack is mutated. Failures never fall through to pickup.
    public static boolean retrieve(Player caster, ItemEntity i) {
        if (!i.getItem().is(CHAOS.get()) || !i.isAlive() || !(i.level() instanceof ServerLevel l) || !abyss(l,i.getY())) return false;
        if (!i.getPersistentData().contains(ABYSS) || elapsed(i)<20) return false;
        Player nearest = l.getNearestPlayer(i,-1);
        i.discard();
        if (elapsed(i)>30 || caster.level()!=l || abyss(l,caster.getY()) || !caster.isAlive()
                || nearest != null && abyss(l,nearest.getY())) return true;
        OpusStep.NIGREDO.award(caster);
        var stack = PRIMA.toStack();
        if (!caster.getInventory().add(stack)) caster.drop(stack,false);
        burst(l,caster.position(),ParticleTypes.REVERSE_PORTAL,45);
        burst(l,caster.position(),ParticleTypes.ASH,25);
        sound(l,caster.position(),SoundEvents.ENDERMAN_TELEPORT,.65f);
        return true;
    }

    static boolean dark(ServerLevel l, ItemEntity i) {
        long time = Math.floorMod(l.getDayTime(),24000L);
        return l.dimension()==Level.OVERWORLD && time>=13000 && time<=23000 && l.getMoonPhase()==0
                && l.getBrightness(LightLayer.SKY,i.blockPosition())==15
                && l.getBrightness(LightLayer.BLOCK,i.blockPosition())==0;
    }
    private static void fail(ServerLevel l, ItemEntity i) {
        i.getPersistentData().remove(WASH);
        i.setNoGravity(false);
        i.setDeltaMovement(0,-.42,0);
        i.hasImpulse = true;
        sound(l,i.position(),SoundEvents.GLASS_BREAK,1.35f);
        burst(l,i.position(),ParticleTypes.FLASH,1);
        burst(l,i.position(),ParticleTypes.LARGE_SMOKE,12);
    }

    static boolean luminous(Entity shot) {
        var tags = shot.getTags();
        return shot.isOnFire() || shot instanceof Fireball || shot.isCurrentlyGlowing()
                || tags.contains(StaffCasting.TAG_ILLUMINATE) || tags.contains(StaffCasting.TAG_MAGIC_ARROW)
                || tags.contains(StaffCasting.TAG_TRIGGER_BURN) || tags.contains(StaffCasting.TAG_LIGHTNING_RING)
                || tags.contains(StaffCasting.TAG_STATUS_EFFECT_PREFIX+"glowing");
    }

    public static void reflected(Projectile shot, BlockHitResult hit) {
        if (!(shot.level() instanceof ServerLevel l) || l.dimension()!=Level.OVERWORLD || targets.isEmpty()) return;
        var pos = hit.getBlockPos();
        var block = l.getBlockState(pos);
        var tag = shot.getPersistentData();
        tag.remove(MIRROR);
        if (!(block.is(Blocks.AMETHYST_BLOCK) || block.is(Blocks.AMETHYST_CLUSTER) || block.is(Blocks.ICE)
                || block.is(Blocks.PACKED_ICE) || block.is(Blocks.BLUE_ICE))) return;
        tag.putLong(MIRROR,pos.asLong());
        if (!luminous(shot)) {
            int n = tag.getInt(LAST);
            sound(l,hit.getLocation(),SoundEvents.AMETHYST_BLOCK_RESONATE,
                    new float[]{.7f,.786f,.882f,1.05f,1.178f}[Math.min(n,4)]);
            tag.putInt(LAST,n+1);
        }
    }

    static void wash(ServerLevel l, ItemEntity i, Entity shot, Vec3 direction) {
        var memory = shot.getPersistentData();
        if (!dark(l,i) || luminous(shot) || !memory.contains(MIRROR)) { fail(l,i); return; }
        var data = i.getPersistentData();
        var charge = data.getCompound(WASH);
        if (!charge.contains("start") || l.getGameTime()-charge.getLong("start")>80) {
            charge = new CompoundTag();
            charge.putLong("start",l.getGameTime());
            charge.putDouble("height",i.getY());
        }
        int n = charge.getInt("hits");
        long mirror = memory.getLong(MIRROR);
        Vec3 v = direction.normalize();
        if (v.lengthSqr()<.99) return;
        for (int j=0;j<n;j++) {
            Vec3 previous = new Vec3(charge.getDouble("x"+j),charge.getDouble("y"+j),charge.getDouble("z"+j));
            if (mirror == charge.getLong("mirror"+j) || v.dot(previous)>.500001) return;
        }
        if (n==2) {
            data.remove(WASH);
            i.setNoGravity(false);
            i.setItem(MOON.toStack());
            for (int j=0;j<n;j++) if (charge.hasUUID("caster"+j))
                OpusStep.ALBEDO.award(l,charge.getUUID("caster"+j));
            StaffCasting.casterUuid(shot).ifPresent(id -> OpusStep.ALBEDO.award(l,id));
            burst(l,i.position(),ParticleTypes.END_ROD,32);
            sound(l,i.position(),SoundEvents.AMETHYST_BLOCK_CHIME,1.65f);
            return;
        }
        var owner = StaffCasting.casterUuid(shot);
        if (owner.isPresent()) charge.putUUID("caster"+n,owner.get());
        charge.putLong("mirror"+n,mirror);
        charge.putDouble("x"+n,v.x); charge.putDouble("y"+n,v.y); charge.putDouble("z"+n,v.z);
        charge.putInt("hits",n+1);
        data.put(WASH,charge);
        i.setNoGravity(true);
        burst(l,i.position(),ParticleTypes.WHITE_ASH,12);
        sound(l,i.position(),SoundEvents.AMETHYST_BLOCK_CHIME,n==0?.85f:1.22f);
    }

    // At impact use the actual clipped segment, on a miss the actual completed movement.
    // Thus neither a wall nor a reflected corner allows a hit on its far side.
    public static boolean trace(Entity shot, Vec3 a, Vec3 b) {
        if (targets.isEmpty() || !(shot.level() instanceof ServerLevel l) || l.dimension()!=Level.OVERWORLD
                || !shot.isAlive() || a.distanceToSqr(b)<1e-9 || a.distanceToSqr(b)>256) return false;
        var caster = StaffCasting.casterUuid(shot);
        if (caster.isEmpty()) return false;
        boolean ice = shot instanceof com.hkin.programmable_staff.entity.ElementalProjectile e && e.isIce();
        ItemEntity best = null;
        double first = Double.MAX_VALUE;
        for (var i:l.getEntitiesOfClass(ItemEntity.class,new AABB(a,b).inflate(.31),
                e -> targets.contains(e) && e.isAlive() && (e.getItem().is(PRIMA.get()) || ice && e.getItem().is(MOON.get())))) {
            var box = i.getBoundingBox().inflate(.30);
            var contact = box.contains(a) ? a : box.clip(a,b).orElse(null);
            if (contact != null && contact.distanceToSqr(a)<first) {
                best=i;
                first=contact.distanceToSqr(a);
            }
        }
        if (!luminous(shot) && !shot.isInvisible() && (shot.getPersistentData().contains(MIRROR)
                || com.hkin.programmable_staff.spell.FlightRune.has(shot,com.hkin.programmable_staff.spell.FlightRune.RICOCHET)
                && l.getDayTime()%24000>=13000 && l.getMoonPhase()==0))
            OpusPath.send(l,a,best==null?b:a.add(b.subtract(a).normalize().scale(Math.sqrt(first))),false);
        if (best==null) return false;
        if (best.getItem().is(PRIMA.get())) wash(l,best,shot,b.subtract(a));
        else Conjunction.cold(l,best,caster.get());
        shot.discard();
        return true;
    }

    public static void heat(Projectile shot, HitResult hit) {
        if (shot.level() instanceof ServerLevel l && l.dimension()==Level.NETHER
                && (shot instanceof Fireball || shot.isOnFire() || shot.getTags().contains(StaffCasting.TAG_TRIGGER_BURN)))
            StaffCasting.casterUuid(shot).ifPresent(id -> Conjunction.hot(l,hit.getLocation(),id));
    }

    @SubscribeEvent public static void finish(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel l) Conjunction.finish(l);
    }
}
