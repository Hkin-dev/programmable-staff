package com.hkin.programmable_staff.spell;

import static com.hkin.programmable_staff.spell.TrueNames.param;
import com.hkin.programmable_staff.component.ModDataComponents;
import com.hkin.programmable_staff.entity.AbstractSpellProjectile;
import com.hkin.programmable_staff.item.ModifierRuneItem;
import com.hkin.programmable_staff.item.StaffItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.EnumSet;
import java.util.Locale;

/** Per-carrier modifiers. Unmodified shots never allocate a trajectory or query neighbours. */
public enum FlightRune {
    RICOCHET, TURNBACK, SPIRAL, WAVE, SCATTER, FOCUS, DIVERGE, VERTICAL, REVERSE, WALL_GLIDE,
    INERTIA, ERRATIC, DECAY, ADHESIVE, STATIONARY, INVISIBLE_SHOT, HEAVY, KINETIC, STORED_FORCE,
    LIFE_STEAL, MANA_SIPHON, BLAST;

    private static final String ACTIVE = "ps_flight", DATA = "programmable_staff:flight";
    static final String PERIOD = "ps_periodic";
    private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0);
    private final String tag = "ps_" + name().toLowerCase(Locale.ROOT);
    public static boolean active(Entity e) { return e != null && e.getTags().contains(ACTIVE); }
    public static boolean has(Entity e, FlightRune rune) { return e.getTags().contains(rune.tag); }
    public static boolean attached(Entity e) { return has(e, ADHESIVE) && data(e).contains("anchor"); }
    public static boolean hidden(Entity e) {
        return e.isInvisible() && (e instanceof AbstractSpellProjectile ||
                (e instanceof PrimedTnt || e instanceof AbstractArrow || e instanceof LargeFireball) && e.hasData(SpellFlight.MARK));
    }

    private static CompoundTag data(Entity e) { return e.getPersistentData().getCompound(DATA); }
    private static void put(CompoundTag n, String key, Vec3 v) {
        n.putLongArray(key, new long[] {Double.doubleToLongBits(v.x), Double.doubleToLongBits(v.y), Double.doubleToLongBits(v.z)});
    }
    private static Vec3 get(CompoundTag n, String key) {
        long[] a = n.getLongArray(key);
        return a.length == 3 ? new Vec3(Double.longBitsToDouble(a[0]), Double.longBitsToDouble(a[1]),
                Double.longBitsToDouble(a[2])) : Vec3.ZERO;
    }
    private static Vec3 right(Vec3 v) { return v.cross(Math.abs(v.y) > .95 ? EAST : UP).normalize(); }
    static Vec3 scatter(RandomSource r, Vec3 v) { return scatter(r,v,.62); }

    static Vec3 scatter(RandomSource r, Vec3 v, double width) {
        Vec3 side = right(v);
        double a = r.nextDouble() * Math.TAU, radius = Math.sqrt(r.nextDouble()) * width;
        return v.add(side.scale(Math.cos(a) * radius)).add(v.cross(side).scale(Math.sin(a) * radius)).normalize();
    }

    private static final String LEAVING = "programmable_staff_leaving_caster";

    // TNT uses body contact, fireballs use a larger proximity box. Ignore only the
    // initial overlap. A child spawned clear of its caster is armed immediately.
    private static boolean overlapsCaster(Entity shot, LivingEntity caster) {
        double radius = shot instanceof LargeFireball ? param(shot, "near", 25) / 10. : 0;
        return shot.getBoundingBox().inflate(radius).intersects(caster.getBoundingBox());
    }

    public static void updateLaunchContact(Entity shot) {
        if (!shot.getTags().contains(LEAVING)) return;
        if (!(shot instanceof TraceableEntity trace) || !(trace.getOwner() instanceof LivingEntity caster)
                || !overlapsCaster(shot, caster)
                || shot.getDeltaMovement().dot(caster.getEyePosition().subtract(shot.position())) > 0)
            shot.removeTag(LEAVING);
    }

    public static boolean canTrigger(Entity shot, Entity target) {
        return !shot.getTags().contains(LEAVING)
                || !(shot instanceof TraceableEntity trace) || target != trace.getOwner();
    }

    static void launch(Entity e, LivingEntity caster, EnumSet<FlightRune> runes, Vec3 focus, int life, boolean triggered) {
        if (!triggered && (e instanceof PrimedTnt || e instanceof LargeFireball) && caster != null && overlapsCaster(e, caster))
            e.addTag(LEAVING);
        if (runes.isEmpty() && !e.getTags().contains(PERIOD)) return;
        e.addTag(ACTIVE);
        for (var rune : runes) e.addTag(rune.tag);
        var n = new CompoundTag();
        e.getPersistentData().put(DATA, n);
        n.putInt("life", e instanceof PrimedTnt tnt && !e.getTags().contains(StaffCasting.TAG_ETERNAL) ? tnt.getFuse() : life);
        if (has(e, INVISIBLE_SHOT)) {
            e.setInvisible(param(e,"hiddenBody",1)!=0);
            e.setGlowingTag(false);
        }
        if (has(e, INERTIA)) {
            // On a server the player's delta can be zero between position packets.
            Vec3 move = caster.getDeltaMovement();
            Vec3 step = caster.position().subtract(caster.xOld, caster.yOld, caster.zOld);
            if (step.lengthSqr() < 16 && step.horizontalDistanceSqr() > move.horizontalDistanceSqr())
                move = new Vec3(step.x, caster.onGround() ? 0 : move.y, step.z);
            else if (caster.onGround()) move = move.multiply(1, 0, 1);
            e.setDeltaMovement(e.getDeltaMovement().add(move.scale(param(e,"inheritSpeed",10)/10.)));
        }
        Vec3 v = e.getDeltaMovement();
        put(n, "launch", v);
        if (focus != null) {
            put(n, "focus", focus);
            n.putInt("bend", Math.max(1, (int)(focus.distanceTo(e.position()) / Math.max(.1, v.length()) * param(e,"focusDelay",25)/100.)));
        }
        if (has(e, ERRATIC)) n.putInt("turn", param(e,"errMin",3) + e.getRandom().nextInt(1+param(e,"errRand",4)));
        if (has(e, STATIONARY) || has(e, STORED_FORCE)) {
            n.putBoolean("gravityOff", e.isNoGravity());
            e.setNoGravity(true);
            put(n, "heldAt", e.position());
            e.setDeltaMovement(Vec3.ZERO);
        }
    }

    static Vec3 aim(Entity e, LivingEntity owner) {
        if (active(e)) {
            Vec3 v = get(data(e), data(e).contains("redirect") ? "redirect" : "launch");
            if (v.lengthSqr() > 1e-6) return v.normalize();
        }
        return owner.getViewVector(1);
    }

    private static boolean held(Entity e, CompoundTag n) {
        return n.contains("anchor") || (has(e, STORED_FORCE) ? !n.getBoolean("released") : has(e, STATIONARY) && !n.getBoolean("released"));
    }

    public static void before(Entity e) {
        CompoundTag n = data(e);
        // Vanilla tickCount resets on chunk reload. Preserve the phase of the carrier’s 10-tick clock.
        if (e.tickCount < n.getInt("age")) e.tickCount = n.getInt("age") + 1;
        if (n.hasUUID("target") && e.level() instanceof ServerLevel server) {
            Entity target = server.getEntity(n.getUUID("target"));
            if (target != null && target.isAlive()) {
                Vec3 anchor = target.position().add(get(n, "offset"));
                put(n, "anchor", anchor);
                e.setPos(anchor);
            } else n.remove("target");
        }
        if (held(e, n)) {
            e.setDeltaMovement(Vec3.ZERO);
            e.setNoGravity(true);
        } else if (has(e, HEAVY) && n.contains("last")) {
            e.setDeltaMovement(get(n, "last").lerp(e.getDeltaMovement(), .25));
        }
        if (e instanceof PrimedTnt && (has(e, BLAST) || has(e, RICOCHET) || has(e, WALL_GLIDE) || has(e, ADHESIVE))) {
            put(n, "incoming", e.getDeltaMovement());
        }
    }

    public static void after(Entity e) {
        CompoundTag n = data(e);
        n.putInt("age", e.tickCount);
        if (e instanceof PrimedTnt tnt && n.contains("incoming") && !held(e, n)) tntContact(tnt, n);
        if (n.contains("anchor")) e.setPos(get(n, "anchor"));
        if (n.contains("redirect")) {
            e.setDeltaMovement(get(n, "redirect"));
            n.remove("redirect");
            e.hasImpulse = true;
        }
        if (held(e, n)) {
            if (!n.contains("anchor") && n.contains("heldAt")) e.setPos(get(n, "heldAt"));
            e.setDeltaMovement(Vec3.ZERO);
            e.setNoGravity(true);
            if (!has(e, STORED_FORCE) && !n.contains("anchor") && param(e,"holdStill",0)>0 && e.tickCount>=param(e,"holdStill",0)) {
                n.putBoolean("released",true);
                e.setNoGravity(n.getBoolean("gravityOff"));
                e.setDeltaMovement(get(n,"launch"));
                e.hasImpulse = true;
            }
            if (has(e, STORED_FORCE) && !n.contains("anchor")) {
                int duration = Math.min(param(e,"chargeTime",20), Math.max(1, n.getInt("life") - 1));
                n.putInt("charge", Math.min(duration, n.getInt("charge") + 1));
                if (n.getInt("charge") == duration) {
                    n.putBoolean("released", true);
                    e.setNoGravity(n.getBoolean("gravityOff"));
                    e.setDeltaMovement(get(n, "launch"));
                    e.hasImpulse = true;
                }
            }
        } else {
            steer(e, n);
        }
        if (has(e, HEAVY)) put(n, "last", e.getDeltaMovement());
        if (!e.getTags().contains(PERIOD)) return;
        int period = Math.max(1,param(e,"period",10)), start = param(e,"pulseStart",0);
        int limit = param(e,"pulseLimit",0);
        if (start == 0) start = period;
        if (e.tickCount >= start && (e.tickCount - start) % period == 0
                && (limit == 0 || n.getInt("pulses") < limit) && n.getInt("lastPulse") != e.tickCount) {
            n.putInt("pulses",n.getInt("pulses")+1);
            // All carriers share the same cadence, including nested and restored ones.
            n.putInt("lastPulse", e.tickCount);
            StaffCasting.releaseStoredSpell(e, true);
        }
    }

    private static void steer(Entity e, CompoundTag n) {
        Vec3 v = e.getDeltaMovement();
        if (v.lengthSqr() < 1e-8) return;
        int age = e.tickCount;
        if (n.contains("focus") && age >= n.getInt("bend")) {
            Vec3 to = get(n, "focus").subtract(e.position());
            if (to.dot(v) <= 0 || to.lengthSqr() < v.lengthSqr()) n.remove("focus");
            if (to.dot(v) > 0) v = to.normalize().scale(v.length());
        }
        if (has(e, TURNBACK) && !n.getBoolean("returned") && age * 100L >= (long)n.getInt("life") * param(e,"turnRatio",50)) {
            v = v.reverse();
            n.putBoolean("returned", true);
            n.remove("focus");
            n.remove("axis");
        }
        if (has(e, ERRATIC) && age >= n.getInt("turn")) {
            v = scatter(e.getRandom(), v.normalize()).scale(v.length());
            n.putInt("turn", age + param(e,"errMin",3) + e.getRandom().nextInt(1+param(e,"errRand",4)));
            n.remove("axis");
        }
        if (has(e, SPIRAL) || has(e, WAVE)) {
            // A rotating transverse velocity about a fixed axis, not cumulative yaw drift.
            boolean guided = n.contains("focus") || e.getTags().contains(StaffCasting.TAG_HOMING);
            if (!n.contains("axis") || guided) put(n, "axis", v.normalize());
            Vec3 axis = get(n, "axis"), side = right(axis);
            double phase = age * Math.TAU / param(e,"spiralPeriod",12) + (e.getId() % 12) * Math.TAU / 12;
            Vec3 next = axis;
            if (has(e, SPIRAL)) next = next.add(side.scale(param(e,"spiralAmp",38)/100. * Math.cos(phase)))
                    .add(axis.cross(side).scale(param(e,"spiralAmp",38)/100. * Math.sin(phase)));
            if (has(e, WAVE)) next = next.add(side.scale(param(e,"waveAmp",45)/100. * Math.cos(age * Math.TAU / param(e,"wavePeriod",16))));
            v = next.normalize().scale(v.length());
        }
        if (has(e, DIVERGE)) v = Divergence.steer(e, v);
        if (!v.equals(e.getDeltaMovement())) {
            e.setDeltaMovement(v);
            e.hasImpulse = true;
        }
    }

    public static boolean impact(Projectile e, HitResult hit) {
        if (has(e, ADHESIVE) && param(e,hit instanceof EntityHitResult ? "stickMob" : "stickWall",1)!=0) {
            stick(e, hit.getLocation(), hit instanceof EntityHitResult h ? h.getEntity() : null);
            return true;
        }
        if (!(hit instanceof BlockHitResult block) || !(has(e, RICOCHET) || has(e, WALL_GLIDE))) return false;
        Vec3 normal = Vec3.atLowerCornerOf(block.getDirection().getNormal());
        Vec3 v = e.getDeltaMovement();
        if (v.dot(normal) >= 0) return false;
        if (has(e, RICOCHET)) com.hkin.programmable_staff.alchemy.MagnumOpus.reflected(e, block);
        Vec3 next = redirect(e, v, normal);
        // Vanilla still moves a full step after a cancelled hit. End this tick at the face
        // and resume in Post, so a fast rebound cannot skip the opposite wall or a target.
        put(data(e), "redirect", next);
        e.setPos(hit.getLocation().add(normal.scale(.015)));
        e.setDeltaMovement(Vec3.ZERO);
        e.hasImpulse = true;
        return true;
    }

    // Cancelling the native arrow/fireball impact prevents its removal, but must not
    // remove the initial hit. Apply it once before the projectile becomes inert.
    public static void stickyContact(Projectile p, LivingEntity target) {
        if (!attached(p) || p.getTags().contains(StaffCasting.TAG_HARMLESS)) return;
        if (p instanceof AbstractArrow arrow) {
            float amount = (float)Math.ceil(velocity(p).length() * arrow.getBaseDamage());
            target.hurt(p.damageSources().arrow(arrow, p.getOwner()), amount);
        } else if (p instanceof LargeFireball fireball) {
            target.hurt(p.damageSources().fireball(fireball, p.getOwner()), 6f);
        }
    }

    private static Vec3 redirect(Entity e, Vec3 v, Vec3 normal) {
        CompoundTag n = data(e);
        n.remove("axis");
        n.remove("focus");
        if (has(e, RICOCHET)) {
            SpellProgress.rebound(e);
            return v.subtract(normal.scale(2 * v.dot(normal))).scale(param(e,"bounce",100)/100.);
        }
        Vec3 along = v.subtract(normal.scale(v.dot(normal)));
        if (along.lengthSqr() < 1e-6) along = normal.y == 0 ? UP : EAST;
        e.setNoGravity(true);
        return along.normalize().scale(v.length()*param(e,"glide",100)/100.);
    }

    private static void stick(Entity e, Vec3 point, Entity target) {
        CompoundTag n = data(e);
        put(n, "anchor", point);
        if (target != null) {
            n.putUUID("target", target.getUUID());
            put(n, "offset", point.subtract(target.position()));
        }
        put(n, "impactVelocity", e.getDeltaMovement());
        e.setPos(point);
        e.setDeltaMovement(Vec3.ZERO);
        e.setNoGravity(true);
        e.hasImpulse = true;
    }

    private static void tntContact(PrimedTnt e, CompoundTag n) {
        if (has(e, ADHESIVE) && param(e,"stickMob",1)!=0) {
            for (var target : e.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox(),
                    mob -> canTrigger(e, mob) && mob.isAlive() && !mob.isSpectator())) {
                stick(e, e.position(), target);
                return;
            }
        }
        if (!e.horizontalCollision && !e.verticalCollision) return;
        Vec3 v = get(n, "incoming");
        Vec3 normal = e.verticalCollision ? UP.scale(v.y < 0 ? 1 : -1)
                : Math.abs(v.x - e.getDeltaMovement().x) > Math.abs(v.z - e.getDeltaMovement().z)
                ? EAST.scale(v.x < 0 ? 1 : -1) : new Vec3(0, 0, v.z < 0 ? 1 : -1);
        if (has(e, BLAST)) {
            // TNT has a bounding-box collision, not a ProjectileImpactEvent. Only its first
            // landing counts, otherwise resting TNT would drill down every server tick.
            Vec3 center = e.getBoundingBox().getCenter();
            double radius = (normal.y == 0 ? e.getBbWidth() : e.getBbHeight()) * .5 + .001;
            var contact = e.level().clip(new net.minecraft.world.level.ClipContext(center, center.subtract(normal.scale(radius)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, e));
            if (contact.getType() == HitResult.Type.BLOCK) {
                BlastMining.impact(e, contact.getBlockPos());
                e.removeTag(BLAST.tag);
            }
        }
        if (has(e, ADHESIVE) && param(e,"stickWall",1)!=0) { stick(e, e.position(), null); return; }
        if (!has(e, RICOCHET) && !has(e, WALL_GLIDE)) return;
        e.setDeltaMovement(redirect(e, v, normal));
        e.hasImpulse = true;
    }

    public static float damageScale(Entity e) {
        CompoundTag n = data(e);
        float factor = 1;
        if (has(e, DECAY)) factor *= param(e,"decayFrom",175)/100f + (param(e,"decayTo",50)-param(e,"decayFrom",175))/100f * Math.min(1f, e.tickCount / (float)Math.max(1, n.getInt("life")));
        if (has(e, KINETIC)) factor *= 1 + Math.min(param(e,"kineticCap",100)/100f, (float)velocity(e).length() * param(e,"kineticRate",25)/100f);
        if (has(e, STORED_FORCE)) factor *= 1 + n.getInt("charge") * (param(e,"chargeFactor",20)/10f-1) / param(e,"chargeTime",20);
        return factor;
    }

    private static Vec3 velocity(Entity e) {
        return attached(e) && data(e).contains("impactVelocity") ? get(data(e), "impactVelocity") : e.getDeltaMovement();
    }

    public static void beforeDamage(LivingDamageEvent.Pre event) {
        Entity e = event.getSource().getDirectEntity();
        if (active(e)) data(e).putFloat("beforeHealth", event.getEntity().getHealth());
    }

    public static void afterDamage(LivingDamageEvent.Post event) {
        Entity e = event.getSource().getDirectEntity();
        if (!active(e) || e.getTags().contains(StaffCasting.TAG_HARMLESS)) return;
        var target = event.getEntity();
        float loss = Math.min(event.getNewDamage(), data(e).getFloat("beforeHealth") - target.getHealth());
        if (loss <= 0 || !(e.level() instanceof ServerLevel level)) return;
        Entity owner = e instanceof TraceableEntity trace ? trace.getOwner() : null;
        if (owner == null) owner = StaffCasting.casterUuid(e).map(level::getEntity).orElse(null);
        if (!(owner instanceof LivingEntity caster) || !caster.isAlive()) return;
        if (has(e, HEAVY)) push(target, velocity(e).normalize().scale(param(e,"kick",10)/10.));
        if (target == owner || SpellGuard.isolated(e)) return; // No life or mana from self-damage or isolation.
        if (has(e, LIFE_STEAL)) SpellProgress.drain(e,caster,loss * param(e,"leech",20)/20f);
        if (has(e, MANA_SIPHON)) refund(caster, loss,param(e,"siphon",5));
    }

    static void push(LivingEntity target, Vec3 v) {
        target.push(v.x * .8, Math.max(.12, v.y * .8), v.z * .8);
        target.hasImpulse = true;
        target.hurtMarked = true;
    }

    static int mana(float loss) { return Math.min(5, (int)Math.ceil(loss)); }

    static void refund(LivingEntity caster, float loss) { refund(caster,loss,5); }

    static void refund(LivingEntity caster, float loss, int cap) {
        for (var stack : caster.getHandSlots()) {
            if (!(stack.getItem() instanceof StaffItem staff)) continue;
            var component = ModDataComponents.STAFF_DATA.get();
            var original = stack.get(component);
            if (original == null || original.runes().stream().map(ModifierRuneItem::ruleOf).noneMatch(rule -> rule != null && rule.flight() == MANA_SIPHON)) continue;
            var data = staff.resolveData(stack, caster.level());
            if (TrueNames.active(stack)) return;
            int restored = Math.min(staff.maxMana(stack), data.mana() + Math.min(cap,(int)Math.ceil(loss)));
            if (restored > data.mana()) stack.set(component, data.withMana(restored, data.lastRegenTick()));
            return;
        }
    }
}
