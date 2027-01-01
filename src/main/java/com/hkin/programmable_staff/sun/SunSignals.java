package com.hkin.programmable_staff.sun;

import com.hkin.programmable_staff.item.StaffItem;
import com.hkin.programmable_staff.network.SunQuestPayload;
import com.hkin.programmable_staff.spell.SpellSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

final class SunSignals {
    private SunSignals() {}

    static void beam(ServerLevel level, Vec3 p, double step) {
        double a = step * Math.PI*12, r = .68*(1-step)+.12;
        level.sendParticles(ParticleTypes.END_ROD, p.x+Math.sin(a)*r, p.y+.12, p.z+Math.cos(a)*r, 2,.015,.04,.015,.016);
        level.sendParticles(ParticleTypes.WAX_ON,p.x,p.y+.3,p.z,3,.09,1,.09,.02);
    }

    static void chime(ServerLevel level, Vec3 at, boolean dark) {
        level.sendParticles(dark ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD, at.x,at.y,at.z,40,.18,.18,.18,.12);
        level.sendParticles(ParticleTypes.FLASH, at.x,at.y,at.z,1,0,0,0,0);
        SpellSounds.burst(level, at, dark ? SoundEvents.RESPAWN_ANCHOR_CHARGE : SoundEvents.AMETHYST_BLOCK_CHIME, 2, dark?.61f:1.55f);
    }

    static void ring(ServerLevel level, Vec3 at, double r) {
        for (int i=0; i<36; i++) {
            double a=i*Math.PI/18;
            level.sendParticles(ParticleTypes.END_ROD,at.x+r*Math.cos(a),at.y,at.z+r*Math.sin(a),0,Math.cos(a),0,Math.sin(a),.2);
        }
    }

    static void birth(ServerLevel level, CultivatedStar star) {
        chime(level,star.center,star.has(SunItems.CORRUPT));
        ring(level,star.center,star.radius());
        SpellSounds.burst(level,star.center,SoundEvents.GENERIC_EXPLODE.value(),4,.58f);
    }

    static void sync(MinecraftServer server, SunLedger data, boolean moving) {
        if (!data.sync && (data.stars.isEmpty() && data.crowned.isEmpty() || server.getTickCount() % (moving ? 2 : 20) != 0)) return;
        for (var level : server.getAllLevels()) {
            if (level.players().isEmpty()) continue;
            var bodies = new ArrayList<SunQuestPayload.Pose>();
            for (var s : data.stars) {
                if (s.dimension != level.dimension() || s.phase == CultivatedStar.Phase.FLASH && s.age > 100) continue;
                if (bodies.size() >= SunQuestPayload.MAX_BODIES) break;
                boolean stopped = SunMotion.frozen(level,s);
                Vec3 vector = s.merging() ? s.impactAxis : stopped ? Vec3.ZERO : s.velocity;
                bodies.add(new SunQuestPayload.Pose(s.center, vector, s.radius(),
                        s.phase.ordinal(), s.age, s.lastHeart | (s.elements & 16), s.chilled>0 || stopped, s.stable));
            }
            List<UUID> visible = level.players().stream().map(ServerPlayer::getUUID)
                    .filter(id -> data.crowned.contains(id) && !data.hidden.contains(id)).toList();
            if (!data.sync && bodies.isEmpty() && visible.isEmpty()) continue;
            var packet = new SunQuestPayload(level.dimension().location(),level.getGameTime(),bodies,visible);
            for (var p : level.players())
                if (p.connection.hasChannel(packet)) PacketDistributor.sendToPlayer(p,packet);
        }
        data.sync = false;
    }

    static void inspect(ServerLevel level, CultivatedStar s) {
        if (s.age % 20 != 0 || s.merging()) return;
        for (var p : level.players()) {
            if (p.isSpectator() || !p.isShiftKeyDown() || !(p.getMainHandItem().getItem() instanceof StaffItem)) continue;
            Vec3 offset = s.center.subtract(p.getEyePosition());
            double dist = offset.length();
            if (dist > s.radius() && p.getLookAngle().dot(offset.normalize()) < .98) continue;
            int y = (int)Math.round(s.center.y);
            var line = switch(s.phase) {
                case EGG -> Component.translatable("sun.programmable_staff.egg", s.kills, (CultivatedStar.DECAY - s.age + 19)/20);
                case CHILD -> Component.translatable("sun.programmable_staff.child", Integer.bitCount(s.elements & 15))
                        .append(s.has(SunItems.CORRUPT) ? "  ✦" : "");
                case SUN -> Component.translatable("sun.programmable_staff.sun", y, s.absorbed);
                case DARK -> Component.translatable("sun.programmable_staff.dark", y, s.lava, s.wither ? "✓" : "–");
                default -> throw new IllegalStateException();
            };
            if (s.chilled > 0) line.append("  ❄ " + ((s.chilled+19)/20));
            if (s.stable) line.append("  ✧");
            p.displayClientMessage(line,true);
        }
    }
}
