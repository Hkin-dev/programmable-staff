package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.event.StaffProgress;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.*;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.*;

import static com.hkin.programmable_staff.event.StaffProgress.give;
import static com.hkin.programmable_staff.spell.StaffCasting.*;

/** One trace per cast, one layer per payload execution, one flight per carrier.
 * Weak keys let an unloaded shot release its history without retaining a world. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID)
public final class SpellProgress {
    private SpellProgress() {}
    private static final Map<Entity,Flight> FLIGHTS = new WeakHashMap<>();
    private static final Map<DamageSource,Trace> RAYS = new IdentityHashMap<>();
    private static final Map<ServerPlayer,Window> COUNTS = new WeakHashMap<>();

    // Fixed-size ring; expire only elapsed ticks, never scan all projectiles.
    static final class Window {
        private final int[] counts = new int[100];
        private long tick = Long.MIN_VALUE;
        private int total;
        int add(long now,int count) {
            if (tick == Long.MIN_VALUE || now < tick || now-tick>=100) {
                Arrays.fill(counts,0);
                total=0;
                tick=now;
            }
            while (tick<now) {
                int i=Math.floorMod(++tick,100);
                total-=counts[i];
                counts[i]=0;
            }
            counts[Math.floorMod(tick,100)]+=count;
            return total+=count;
        }
    }

    static final class Trace {
        final UUID owner;
        final Vec3 origin;
        final Object dimension;
        final boolean paid;
        Set<UUID> victims;
        Trace(Entity p, boolean paid) {
            owner=p.getUUID();
            origin=p.position();
            dimension=p.level().dimension();
            this.paid=paid;
        }
    }

    static final class Layer {
        final Trace trace;
        final int depth;
        final List<Integer> slots;
        int launched;
        boolean modified,multi,ten;
        String first;
        Set<Integer> read;
        Group group;
        Layer(Trace trace,int depth,List<Integer> slots) {
            this.trace=trace; this.depth=depth; this.slots=slots;
        }
        void modifier(ModifierRuneItem mod) {
            switch (mod.rule().directive()) {
                case MORE, FRONT_BACK -> multi=true;
                case HOMING, APPLY -> modified=true;
                default -> {}
            }
            if (mod.getModifierType().equals("split_ten")) ten=true;
        }
        void spell(Entity caster,ProjectileDef def,int index) {
            if (modified) give(caster,"modify");
            if (multi && first!=null && !first.equals(def.kind())) give(caster,"dual");
            if (first==null) first=def.kind();
            if (slots!=null && index<slots.size()) {
                if (read==null) read=new HashSet<>();
                if (!read.add(slots.get(index))) give(caster,"digit");
            }
        }
    }

    private static final class Group {
        final Vec3 focus;
        int arrived;
        Group(Vec3 focus) { this.focus=focus; }
    }
    private static final class Flight {
        final Trace trace;
        final int depth;
        final List<Integer> payload;
        Group group;
        int pulses, orbit, lastOrbit=-1;
        boolean bounced, phased, spread;
        UUID turned;
        Set<UUID> targets;
        Flight(Layer layer,List<Integer> payload) {
            this.trace=layer.trace; this.depth=layer.depth; this.payload=payload;
            this.group=layer.group;
        }
    }

    static void beginVolley(CastState state) {
        if (state.progress==null) return;
        state.progress.launched=0;
        state.progress.group=state.split==10 && state.focus!=null ? new Group(state.focus) : null;
    }

    static void attach(Entity shot,CastState state) {
        var layer=state.progress;
        if (layer==null) return;
        var slots=layer.slots;
        List<Integer> payload=null;
        if (slots!=null && !state.payloadRunes.isEmpty() && state.payloadStart+state.payloadRunes.size()<=slots.size())
            payload=slots.subList(state.payloadStart,state.payloadStart+state.payloadRunes.size());
        FLIGHTS.put(shot,new Flight(layer,payload));
    }

    static void launched(Entity caster,Layer layer) {
        if (layer==null || !(caster instanceof ServerPlayer p)) return;
        int total=COUNTS.computeIfAbsent(p,k->new Window()).add(p.server.getTickCount(),1);
        if (Arrays.binarySearch(StaffProgress.POWERS,total)>=0)
            StaffProgress.series(p,"firepower",StaffProgress.POWERS,total);
        if (++layer.launched==10 && layer.ten) give(p,"tenfold");
    }

    static Layer child(Entity source, LivingEntity caster) {
        var flight=FLIGHTS.get(source);
        return flight==null ? new Layer(new Trace(caster,false),1,null)
                : new Layer(flight.trace,flight.depth+1,flight.payload);
    }
    static void triggered(Entity source,LivingEntity caster,Layer layer) {
        var tags=source.getTags();
        if (tags.contains(TAG_TRIGGER_COLLISION)) give(caster,"collision");
        if (tags.contains(TAG_TRIGGER_TIMER)) give(caster,"timer");
        if (tags.contains(TAG_TRIGGER_EXPIRE)) give(caster,"expire");
        if (tags.contains(FlightRune.PERIOD)) {
            var flight=FLIGHTS.get(source);
            if (flight!=null && ++flight.pulses==10) give(caster,"periodic");
        }
        if (layer.depth>=3) give(caster,"nested");
    }
    public static void turn(Entity shot,LivingEntity target,Vec3 direction) {
        var f=FLIGHTS.get(shot);
        if (f!=null && shot.getDeltaMovement().lengthSqr()>1e-9 &&
                shot.getDeltaMovement().normalize().dot(direction)<.999999) f.turned=target.getUUID();
    }
    static void rebound(Entity shot) {
        var f=FLIGHTS.get(shot);
        if (f!=null) f.bounced=true;
    }
    public static void orbit(Entity shot,LivingEntity owner,Vec3 tangent) {
        var f=FLIGHTS.get(shot);
        if (f==null || tangent.lengthSqr()<1e-9 || f.lastOrbit==shot.tickCount) return;
        f.orbit=(f.lastOrbit==shot.tickCount-1 ? f.orbit : 0)+1;
        f.lastOrbit=shot.tickCount;
        if (f.orbit==200) give(owner,"orbit");
    }
    public static void travel(Entity shot,Vec3 to) {
        var f=FLIGHTS.get(shot);
        if (f==null || f.group==null || !(shot.level() instanceof ServerLevel level)) return;
        var from=new Vec3(shot.xOld,shot.yOld,shot.zOld);
        Vec3 move=to.subtract(from);
        if (move.lengthSqr()<1e-9) return;
        var aim=f.group.focus.subtract(from);
        if (aim.lengthSqr()>4 && move.normalize().dot(aim.normalize())<.999999) f.spread=true;
        double t=Math.clamp(aim.dot(move)/move.lengthSqr(),0,1);
        if (f.spread && aim.subtract(move.scale(t)).lengthSqr()<=4) {
            if (++f.group.arrived==10) give(level.getServer().getPlayerList().getPlayer(f.trace.owner),"focus");
            f.group=null;
        }
    }
    public static void phase(Entity shot) {
        var f=FLIGHTS.get(shot);
        if (f!=null) f.phased=true;
    }
    public static void hit(Entity shot,LivingEntity target) {
        var f=FLIGHTS.get(shot);
        if (f==null || !(shot.level() instanceof ServerLevel level)) return;
        var p=level.getServer().getPlayerList().getPlayer(f.trace.owner);
        if (target.getUUID().equals(f.turned)) give(p,"lock");
        if (f.bounced && target instanceof Enemy) give(p,"bounce");
        if (f.phased) give(p,"wall");
    }

    // Fire and frost use shared vanilla damage sources. Scope attribution to the
    // actual call so later environmental damage cannot be credited to a spell.
    static boolean hurt(Trace trace,LivingEntity target,DamageSource source,float amount) {
        if (trace==null) return target.hurt(source,amount);
        var previous=RAYS.put(source,trace);
        try { return target.hurt(source,amount); }
        finally {
            if (previous==null) RAYS.remove(source);
            else RAYS.put(source,previous);
        }
    }
    static void drain(Entity shot,LivingEntity caster,float loss) {
        var f=FLIGHTS.get(shot);
        drain(f==null?null:f.trace,caster,loss);
    }
    static void drain(Trace trace,LivingEntity caster,float loss) {
        float hp=caster.getHealth();
        caster.heal(loss*.2f);
        if (trace!=null && trace.paid && caster.getHealth()>hp) {
            give(caster,"return_blood");
        }
    }
    private static Trace trace(DamageSource source) {
        var f=FLIGHTS.get(source.getDirectEntity());
        return f==null?RAYS.get(source):f.trace;
    }

    @SubscribeEvent public static void damaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage()<=0 || !(event.getEntity() instanceof Enemy)
                || !(event.getEntity().level() instanceof ServerLevel level)) return;
        var source=event.getSource();
        var t=trace(source);
        if (t==null) return;
        var p=level.getServer().getPlayerList().getPlayer(t.owner);
        if (p==null) return;
        StaffProgress.series(p,"strike",StaffProgress.POWERS,event.getNewDamage());
        UUID id=event.getEntity().getUUID();
        if (t.victims==null) t.victims=new HashSet<>();
        if (t.victims.size()<5 && t.victims.add(id) && t.victims.size()==5) give(p,"crowd");
        var f=FLIGHTS.get(source.getDirectEntity());
        if (f!=null && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            if (f.targets==null) f.targets=new HashSet<>();
            if (f.targets.size()<3 && f.targets.add(id) && f.targets.size()==3) give(p,"pierce");
        }
        // The dragon can start its death flight well before LivingDeathEvent.
        if (event.getEntity() instanceof EnderDragon && event.getEntity().getHealth()<=0) give(p,"dragon");
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity().level() instanceof ServerLevel level)) return;
        var t=trace(event.getSource());
        if (t==null) return;
        var p=level.getServer().getPlayerList().getPlayer(t.owner);
        if (p==null) return;
        var victim=event.getEntity();
        if (victim==p) give(p,"self_kill");
        if (!(victim instanceof Enemy) || SurvivalSummons.isProjection(victim)) return;
        give(p,"combat");
        if (victim instanceof EnderDragon) give(p,"dragon");
        if (t.dimension!=level.dimension()) return;
        double d=t.origin.distanceToSqr(victim.position());
        if (d>=10000) give(p,"sniper");
        if (d>=9000000 && victim instanceof WitherBoss) give(p,"wither");
        if (d>=100000000) give(p,"missile");
    }
}
