package com.hkin.programmable_staff.spell;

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
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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
    private static final DustParticleOptions ARCANE_CYAN = dust(0x55E6FF, 0.72F);
    private static final DustParticleOptions ARCANE_BLUE = dust(0x4B72FF, 0.62F);
    private static final DustParticleOptions ARCANE_PURPLE = dust(0xB14DFF, 0.66F);
    private static final DustParticleOptions ARCANE_WHITE = dust(0xE9FBFF, 0.52F);
    private static final DustParticleOptions TRIGGER_COLLISION = dust(0xFF5A66, 0.50F);
    private static final DustParticleOptions TRIGGER_TIMER = dust(0xFFD45A, 0.50F);
    private static final DustParticleOptions TRIGGER_EXPIRE = dust(0xC76BFF, 0.50F);
    private static final DustParticleOptions STEEL = dust(0xAEB9C8, 0.48F);
    private static final DustParticleOptions FIRE_CORE = dust(0xFFB13B, 0.62F);

    private SpellVfx() {
    }

    public static void castCircle(Level level, Vec3 eye, Vec3 direction) {
        if (!(level instanceof ServerLevel server)) return;
        Vec3 forward = safeDirection(direction);
        Vec3 center = eye.add(forward.scale(1.15D));
        // count=0 sends precisely one particle; offset*speed carries its plane normal.
        // Clients animate all sparks locally, rather than sending hundreds of packets.
        server.sendParticles(ModParticles.CAST_CIRCLE.get(), center.x, center.y, center.z,
                0, forward.x, forward.y, forward.z, 1.0D);
    }

    public static void castBurst(Level level, Vec3 origin, Vec3 direction, String kind) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        VisualBudget budget = CURRENT_CAST.get();
        if (budget != null && !budget.burst()) return;
        Vec3 forward = safeDirection(direction);
        Vec3 side = perpendicular(forward);
        Vec3 up = forward.cross(side).normalize();
        ParticleOptions primary = switch (kind) {
            case "fireball", "tnt" -> FIRE_CORE;
            case "saw_blade" -> STEEL;
            case "lightsaber" -> ARCANE_PURPLE;
            default -> ARCANE_CYAN;
        };
        for (int i = 0; i < 10; i++) {
            double angle = Math.PI * 2.0D * i / 10.0D;
            double radius = 0.10D + (i % 2) * 0.055D;
            Vec3 point = origin.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            send(server, primary, point, 1, 0.01D, 0.01D, 0.01D, 0.0D);
        }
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

        if (entity instanceof MagicBoltProjectile || entity.getTags().contains(StaffCasting.TAG_MAGIC_BOLT)) {
            send(server, ARCANE_CYAN, position, 1, 0.015D, 0.015D, 0.015D, 0.0D);
            send(server, ARCANE_PURPLE, position.add(orbit), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            if ((entity.tickCount & 1) == 0) {
                send(server, ParticleTypes.END_ROD, position.subtract(motion.scale(0.12D)), 1,
                        0.01D, 0.01D, 0.01D, 0.0D);
            }
        } else if (entity instanceof SawBladeProjectile || entity.getTags().contains(StaffCasting.TAG_SAW_BLADE)) {
            send(server, ParticleTypes.CRIT, position.subtract(motion.scale(0.10D)), 1,
                    0.03D, 0.03D, 0.03D, 0.0D);
            if ((entity.tickCount & 1) == 0) {
                send(server, STEEL, position.add(orbit.scale(0.65D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        } else if (entity.getTags().contains(StaffCasting.TAG_MAGIC_ARROW)) {
            send(server, ARCANE_BLUE, position, 1, 0.01D, 0.01D, 0.01D, 0.0D);
            send(server, ParticleTypes.ENCHANT, position.subtract(motion.scale(0.18D)), 1,
                    0.03D, 0.03D, 0.03D, 0.0D);
        } else if (entity.getTags().contains(StaffCasting.TAG_PROXIMITY_EXPLODE)) {
            send(server, ParticleTypes.FLAME, position, 1, 0.035D, 0.035D, 0.035D, 0.0D);
            send(server, ParticleTypes.SMOKE, position.subtract(motion.scale(0.16D)), 1,
                    0.035D, 0.035D, 0.035D, 0.0D);
        } else if (entity instanceof PrimedTnt) {
            send(server, ParticleTypes.SMOKE, position, 1, 0.04D, 0.04D, 0.04D, 0.0D);
            if ((entity.tickCount & 1) == 0) {
                send(server, FIRE_CORE, position.subtract(motion.scale(0.10D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        } else if (entity instanceof AbstractArrow && (entity.tickCount & 1) == 0) {
            send(server, ParticleTypes.CRIT, position.subtract(motion.scale(0.12D)), 1,
                    0.025D, 0.025D, 0.025D, 0.0D);
        }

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
            if (hasHoming(entity)) {
                send(server, ParticleTypes.ENCHANT, position.add(orbit), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_PHASING)) {
                send(server, ParticleTypes.PORTAL, position, 2, 0.09D, 0.09D, 0.09D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_PIERCING)) {
                send(server, ParticleTypes.CRIT, position.add(motion.scale(0.16D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_ILLUMINATE)) {
                send(server, ParticleTypes.END_ROD, position, 1, 0.05D, 0.05D, 0.05D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_MAGIC_EATER)) {
                send(server, ParticleTypes.REVERSE_PORTAL, position, 2, 0.22D, 0.22D, 0.22D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_WORLD_HEART)) {
                send(server, ParticleTypes.ENCHANT, position.add(0.0D, -0.18D, 0.0D), 2,
                        0.22D, 0.04D, 0.22D, 0.0D);
            }
            if (entity.getTags().contains(StaffCasting.TAG_ORBIT)
                    || entity.getTags().contains(StaffCasting.TAG_REPEL)) {
                send(server, ParticleTypes.WITCH, position.add(orbit.scale(1.5D)), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    public static void phasePass(Entity entity, HitResult result) {
        if (!(entity.level() instanceof ServerLevel server)) {
            return;
        }
        send(server, ParticleTypes.PORTAL, result.getLocation(), 6, 0.12D, 0.12D, 0.12D, 0.02D);
        send(server, ARCANE_PURPLE, result.getLocation(), 3, 0.06D, 0.06D, 0.06D, 0.0D);
    }

    public static void impact(Entity entity, HitResult result) {
        if (!(entity.level() instanceof ServerLevel server) || !isStaffProjectile(entity)) {
            return;
        }
        Vec3 point = result.getLocation();
        ParticleOptions color = entity.getTags().contains(StaffCasting.TAG_SAW_BLADE) ? STEEL
                : entity.getTags().contains(StaffCasting.TAG_PROXIMITY_EXPLODE) ? FIRE_CORE
                : entity.getTags().contains(StaffCasting.TAG_MAGIC_ARROW) ? ARCANE_BLUE
                : ARCANE_CYAN;
        ring(server, point, color, 0.34D, 12);
        send(server, ParticleTypes.POOF, point, 5, 0.10D, 0.10D, 0.10D, 0.025D);
        if (entity.getTags().contains(StaffCasting.TAG_LIGHTNING_RING)) {
            send(server, ParticleTypes.ELECTRIC_SPARK, point, 18, 0.38D, 0.38D, 0.38D, 0.12D);
        }
    }

    public static void triggerRelease(Entity entity) {
        if (!(entity.level() instanceof ServerLevel server)) {
            return;
        }
        Vec3 point = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        ring(server, point, ARCANE_PURPLE, 0.48D, 16);
        send(server, ParticleTypes.END_ROD, point, 8, 0.16D, 0.16D, 0.16D, 0.035D);
    }

    public static void finish(Entity entity) {
        if (!(entity.level() instanceof ServerLevel server)) {
            return;
        }
        Vec3 point = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        ParticleOptions color = entity.getTags().contains(StaffCasting.TAG_TELEPORT) ? ARCANE_PURPLE : TRIGGER_EXPIRE;
        ring(server, point, color, 0.30D, 10);
        if (entity.getTags().contains(StaffCasting.TAG_TELEPORT)) {
            send(server, ParticleTypes.PORTAL, point, 22, 0.30D, 0.55D, 0.30D, 0.08D);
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
        ring(server, position, ARCANE_PURPLE, 0.55D, 18);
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

    private static boolean hasHoming(Entity entity) {
        return entity.getTags().contains(StaffCasting.TAG_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_SHORT_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_ACCELERATE_HOMING)
                || entity.getTags().contains(StaffCasting.TAG_BLINK_HOMING);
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
