package com.hkin.programmable_staff.spell;

import com.hkin.programmable_staff.entity.ElementalProjectile;
import com.hkin.programmable_staff.entity.MagicBoltProjectile;
import com.hkin.programmable_staff.entity.SawBladeProjectile;
import com.hkin.programmable_staff.particle.ModParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import com.hkin.programmable_staff.network.SaberPathPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-authored spell visuals using vanilla sprites and bounded client-side beams. */
public final class SpellVfx {
    private static final ThreadLocal<VisualBudget> CURRENT_CAST = new ThreadLocal<>();
    private static final Map<ServerLevel, VisualBudget> WORLD_BUDGETS = new WeakHashMap<>();

    public static CastVisualScope beginCast() { return new CastVisualScope(); }

    public static final class CastVisualScope implements AutoCloseable {
        private final VisualBudget previous = CURRENT_CAST.get();
        private CastVisualScope() { CURRENT_CAST.set(new VisualBudget()); }
        @Override public void close() {
            if (previous == null) CURRENT_CAST.remove(); else CURRENT_CAST.set(previous);
        }
    }

    private static boolean allowEvent(ServerLevel level) {
        return WORLD_BUDGETS.computeIfAbsent(level, ignored -> new VisualBudget()).event(level.getGameTime());
    }
    public static final DustParticleOptions ARCANE_CYAN = dust(0x55E6FF, 0.52F);
    private static final DustParticleOptions ARCANE_BLUE = dust(0x4B72FF, 0.62F);
    private static final DustParticleOptions ARCANE_TEAL = dust(0x34CDB9, 0.38F);
    private static final DustParticleOptions TRIGGER_COLLISION = dust(0xFF5A66, 0.50F);
    private static final DustParticleOptions TRIGGER_TIMER = dust(0xFFD45A, 0.50F);
    private static final DustParticleOptions TRIGGER_EXPIRE = dust(0x70F1AD, 0.50F);
    public static final DustParticleOptions SPARK = dust(0xFFD84C, 0.63F);
    public static final DustParticleOptions CRYSTAL = dust(0xB085EF, 0.56F);
    private static final DustParticleOptions STEEL = dust(0xAEB9C8, 0.48F);
    public static final DustParticleOptions FIRE_CORE = dust(0xFFB13B, 0.62F);

    private SpellVfx() {
    }

    public static void castCircle(Level level, Vec3 eye, Vec3 direction) {
        if (!(level instanceof ServerLevel server) || !allowEvent(server)) return;
        Vec3 forward = safeDirection(direction);
        Vec3 center = eye.add(forward.scale(1.5D));
        // count=0 sends precisely one particle; offset*speed carries its plane normal.
        // Clients animate all sparks locally, rather than sending hundreds of packets.
        server.sendParticles(ModParticles.CAST_CIRCLE.get(), center.x, center.y, center.z,
                0, forward.x, forward.y, forward.z, 1.0D);
    }

    public static void trail(Entity entity) {
        if (!(entity.level() instanceof ServerLevel server) || !isStaffProjectile(entity)) {
            return;
        }
        Vec3 position = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        Vec3 motion = safeDirection(entity.getDeltaMovement());
        double phase = entity.tickCount * 0.72D + entity.getId() * 0.37D;
        Vec3 side = perpendicular(motion);
        Vec3 up = motion.cross(side).normalize();
        Vec3 orbit = side.scale(Math.cos(phase) * 0.15D).add(up.scale(Math.sin(phase) * 0.15D));

        // The base wake is sampled from the client's previous position. Only server-only
        // trigger and modifier tags need particles sent here.
        if ((entity.tickCount & 1) == 0) {
            if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_COLLISION)) {
                send(server, TRIGGER_COLLISION, position.add(orbit.scale(1.25D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            } else if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_TIMER)) {
                send(server, TRIGGER_TIMER, position.add(orbit.scale(1.25D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            } else if (entity.getTags().contains(StaffCasting.TAG_TRIGGER_EXPIRE)) {
                send(server, TRIGGER_EXPIRE, position.add(orbit.scale(1.25D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }

        if (entity.tickCount % 3 == 0) {
            if (entity.getTags().contains(StaffCasting.TAG_HOMING)) {
                send(server, ParticleTypes.ENCHANT, position.add(orbit), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_PHASING)) {
                send(server, ARCANE_BLUE, position, 2, 0.09D, 0.09D, 0.09D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_PIERCING)) {
                send(server, ParticleTypes.CRIT, position.add(motion.scale(0.16D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_ILLUMINATE)) {
                int count = TrueNames.param(entity,"sparks",1);
                if (count>0) send(server, ParticleTypes.END_ROD, position, count, 0.05D, 0.05D, 0.05D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_MAGIC_EATER)) {
                send(server, ARCANE_TEAL, position, 2, 0.22D, 0.22D, 0.22D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_WORLD_HEART)) {
                send(server, ParticleTypes.ENCHANT, position.add(0.0D, -0.18D, 0.0D), 2,
                        0.22D, 0.04D, 0.22D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_ORBIT)
                    || entity.getTags().contains(StaffCasting.TAG_REPEL)) {
                send(server, ARCANE_TEAL, position.add(orbit.scale(1.5D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    public static void phasePass(Entity entity, HitResult result) {
        if (!(entity.level() instanceof ServerLevel server)) {
            return;
        }
        send(server, ARCANE_BLUE, result.getLocation(), 6, 0.12D, 0.12D, 0.12D, 0.02D);
        send(server, ARCANE_TEAL, result.getLocation(), 3, 0.06D, 0.06D, 0.06D, 0.0D);
    }

    public static void impact(Entity entity, HitResult result) {
        if (!(entity.level() instanceof ServerLevel server) || !isStaffProjectile(entity)) {
            return;
        }
        Vec3 point = result.getLocation();
        Vec3 normal = safeDirection(entity.getDeltaMovement());
        Vec3 side = perpendicular(normal);
        Vec3 up = normal.cross(side);
        Vec3 center = point.subtract(normal.scale(.10));
        if (entity instanceof ElementalProjectile shot) {
            if (shot.isIce()) {
                send(server, ParticleTypes.SNOWFLAKE, center, shot.isShard() ? 1 : 6, .16, .16, .16, .12);
                send(server, ARCANE_CYAN, center, shot.isShard() ? 1 : 5, .10, .10, .10, .06);
            } else if (!shot.isBlackHole()) {
                send(server, CRYSTAL, center, 4, .043, .043, .043, .035);
                send(server, ParticleTypes.END_ROD, center, 2, .02, .02, .02, .025);
            }
        } else if (entity instanceof MagicBoltProjectile bolt) {
            if (bolt.isSummonVariant()) {
                send(server, ParticleTypes.HAPPY_VILLAGER, center, 4, .18, .18, .18, .02);
                send(server, ARCANE_TEAL, center, 6, .10, .10, .10, .045);
            } else if (bolt.isSparkVariant()) {
                for (int i = 0; i < 4; i++) {
                    Vec3 axis = (i < 2 ? side : up).scale((i & 1) == 0 ? .18 : -.18);
                    send(server, SPARK, center.add(axis), 2, .018, .018, .018, .015);
                }
                send(server, FIRE_CORE, center, 5, .055, .055, .055, .045);
            } else {
                // A broken diamond around a violet core.
                for (int i = 0; i < 8; i++) {
                    double angle = i * Math.PI / 4;
                    double r = (i & 1) == 0 ? .34 : .19;
                    Vec3 shard = center.add(side.scale(r * Math.cos(angle))).add(up.scale(r * Math.sin(angle)));
                    send(server, ARCANE_CYAN, shard, 1, 0, 0, 0, 0);
                }
                send(server, CRYSTAL, center, 7, .075, .075, .075, .06);
            }
        } else if (entity instanceof SawBladeProjectile) {
            send(server, STEEL, center, 8, .17, .045, .17, .07);
            send(server, ParticleTypes.CRIT, center, 6, .15, .045, .15, .08);
        } else if (entity.getTags().contains(StaffCasting.TAG_MAGIC_ARROW)) {
            send(server, SPARK, center, 5, .09, .09, .09, .05);
            send(server, ParticleTypes.ENCHANTED_HIT, center, 6, .11, .11, .11, .055);
        } else if (entity instanceof AbstractArrow) {
            send(server, ParticleTypes.CRIT, center, 4, .04, .04, .04, .04);
        } else if (entity.getTags().contains(StaffCasting.TAG_PROXIMITY_EXPLODE)) {
            send(server, FIRE_CORE, center, 9, .18, .18, .18, .12);
        }
        if (entity.getTags().contains(StaffCasting.TAG_LIGHTNING_RING)) {
            send(server, ParticleTypes.ELECTRIC_SPARK, point, 18, 0.38D, 0.38D, 0.38D, 0.12D);
        }
    }

    public static void implosion(ServerLevel level, Vec3 point) {
        send(level, ModParticles.IMPLOSION.get(), point, 1, 0, 0, 0, 0);
    }

    public static void triggerRelease(Entity entity, Vec3 point) {
        if (!(entity.level() instanceof ServerLevel server)) return;
        ring(server, point, ARCANE_TEAL, 0.48D, 16);
        send(server, TRIGGER_EXPIRE, point, 5, 0.16D, 0.16D, 0.16D, 0.035D);
    }

    public static void finish(Entity entity) {
        if (entity instanceof ElementalProjectile shot && (shot.isBlackHole() || shot.isShard())) return;
        if (!(entity.level() instanceof ServerLevel server)) {
            return;
        }
        Vec3 point = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        ParticleOptions color = entity.getTags().contains(StaffCasting.TAG_TELEPORT) ? ARCANE_TEAL : TRIGGER_EXPIRE;
        ring(server, point, color, 0.30D, 10);
        if (entity.getTags().contains(StaffCasting.TAG_TELEPORT)) {
            send(server, ARCANE_BLUE, point, 9, 0.30D, 0.55D, 0.30D, 0.08D);
        }
    }

    static void saberPath(ServerLevel level, List<Vec3> points) {
        VisualBudget budget = CURRENT_CAST.get();
        if ((budget != null && !budget.beam()) || !allowEvent(level)) return;
        var payload = new SaberPathPayload(level.dimension().location(), points);
        for (var player : level.players()) {
            if (player.connection == null || !player.connection.hasChannel(payload)) continue;
            Vec3 eye = player.getEyePosition();
            for (int i = 1; i < points.size(); i++) {
                Vec3 start = points.get(i - 1), delta = points.get(i).subtract(start);
                double u = Mth.clamp(eye.subtract(start).dot(delta) / Math.max(1e-12, delta.lengthSqr()), 0, 1);
                if (eye.distanceToSqr(start.add(delta.scale(u))) <= 32 * 32) {
                    PacketDistributor.sendToPlayer(player, payload);
                    break;
                }
            }
        }
    }

    public static void beam(Level level, Vec3 from, Vec3 to, String kind) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return;
        }
        VisualBudget budget = CURRENT_CAST.get();
        if ((budget != null && !budget.beam()) || !allowEvent(server)) return;
        var type = "lightsaber".equals(kind) ? ModParticles.SABER_BEAM.get() : ModParticles.ARCANE_BEAM.get();
        Vec3 midpoint = from.add(to).scale(.5D);
        // One message contains midpoint and full endpoint delta. Select observers by
        // distance to the segment, not its midpoint (important for 72-block beams).
        for (ServerPlayer player : server.players()) {
            double t = Mth.clamp(player.getEyePosition().subtract(from).dot(delta) / delta.lengthSqr(), 0, 1);
            if (player.getEyePosition().distanceToSqr(from.add(delta.scale(t))) <= 32 * 32) {
                // Long-distance transport avoids the vanilla midpoint cutoff.
                // The provider explicitly honours minimal/decreased particle settings.
                server.sendParticles(player, type, true, midpoint.x, midpoint.y, midpoint.z,
                        0, delta.x, delta.y, delta.z, 1.0D);
            }
        }
    }

    public static void summoned(Level level, Vec3 position) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        ring(server, position, ARCANE_TEAL, 0.55D, 18);
        send(server, ParticleTypes.POOF, position, 14, 0.32D, 0.12D, 0.32D, 0.04D);
        send(server, ParticleTypes.ENCHANT, position, 18, 0.45D, 0.55D, 0.45D, 0.0D);
    }

    public static void lightning(ServerLevel level, Vec3 position) {
        ring(level, position, TRIGGER_TIMER, 0.65D, 20);
        send(level, ParticleTypes.ELECTRIC_SPARK, position, 24, 0.50D, 0.65D, 0.50D, 0.16D);
    }

    private static boolean isStaffProjectile(Entity entity) {
        return entity.getTags().stream().anyMatch(tag -> tag.startsWith(StaffCasting.TAG_CASTER_UUID_PREFIX));
    }


    private static void ring(ServerLevel level, Vec3 center, ParticleOptions particle, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            Vec3 point = center.add(Math.cos(angle) * radius, Math.sin(angle * 2.0D) * radius * 0.16D,
                    Math.sin(angle) * radius);
            send(level, particle, point, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static Vec3 perpendicular(Vec3 direction) {
        Vec3 reference = Math.abs(direction.y) > 0.90D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        return direction.cross(reference).normalize();
    }

    private static Vec3 safeDirection(Vec3 direction) {
        return direction.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : direction.normalize();
    }

    private static DustParticleOptions dust(int rgb, float scale) {
        return new DustParticleOptions(Vec3.fromRGB24(rgb).toVector3f(), scale);
    }

    private static void send(ServerLevel level, ParticleOptions particle, Vec3 position, int count,
                             double spreadX, double spreadY, double spreadZ, double speed) {
        if (!allowEvent(level)) return;
        level.sendParticles(particle, position.x, position.y, position.z, count,
                spreadX, spreadY, spreadZ, speed);
    }
}
