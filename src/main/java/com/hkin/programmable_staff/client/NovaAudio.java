package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.NovaAudioPayload;
import com.hkin.programmable_staff.network.NovaAudioPayload.Stage;
import com.hkin.programmable_staff.network.SupernovaPayload;
import com.hkin.programmable_staff.spell.StellarSounds;
import com.hkin.programmable_staff.spell.Supernova;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/** One spatial mix per singularity, keyed like the visual field. No audio is driven by render frames. */
@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class NovaAudio {
    private static final Map<SupernovaPayload, NovaAudio> ACTIVE = new HashMap<>();
    private final Vec3 core;
    private final Bed[] tracks = new Bed[4];
    private SoundInstance burst;
    private Stage stage = Stage.SUSTAIN;
    private long lastUpdate;

    private NovaAudio(SupernovaPayload star) {
        core = star.base().add(0, Supernova.HEIGHT, 0);
    }

    public static void receive(NovaAudioPayload packet) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var star = packet.star();
        if (level == null || !star.dimension().equals(level.dimension().location())) return;
        var sounds = mc.getSoundManager();
        if (packet.stage() == Stage.CANCEL) {
            var old = ACTIVE.remove(star);
            if (old != null) old.stop(sounds);
            return;
        }
        var voice = ACTIVE.computeIfAbsent(star, NovaAudio::new);
        if (voice.stage == Stage.FLASH || voice.stage == Stage.CUT && packet.stage() != Stage.FLASH) return;
        voice.lastUpdate = level.getGameTime();
        voice.stage = packet.stage();
        if (voice.stage == Stage.SUSTAIN) {
            float p = packet.progress();
            if (!Float.isFinite(p)) return;
            // Same four gain curves as the event preview. Join in progress without replaying earlier layers.
            voice.track(sounds, 0, StellarSounds.BIRTH.get(), 1 - up(p, .25f, .70f));
            voice.track(sounds, 1, StellarSounds.VORTEX.get(), .42f + .58f * up(p, 0, .42f) - up(p, .44f, .72f));
            voice.track(sounds, 2, StellarSounds.SPIRAL.get(), up(p, .18f, 1));
            voice.track(sounds, 3, StellarSounds.COLLAPSE.get(), up(p, .63f, 1));
        } else {
            voice.stop(sounds);
            if (voice.stage == Stage.FLASH) {
                var point = voice.core;
                voice.burst = new SimpleSoundInstance(StellarSounds.BURST.get(), SoundSource.PLAYERS,
                        1, 1, SoundInstance.createUnseededRandom(), point.x, point.y, point.z);
                sounds.play(voice.burst);
            }
        }
    }

    private static float up(float p, float start, float end) {
        return Mth.clamp((p - start) / (end - start), 0, 1);
    }

    private void track(SoundManager sounds, int index, SoundEvent event, float gain) {
        Bed bed = tracks[index];
        if (gain <= 0) {
            if (bed != null) bed.end(sounds);
            tracks[index] = null;
        } else if (bed != null && sounds.isActive(bed)) {
            bed.target = gain;
        } else {
            tracks[index] = new Bed(event, core, gain);
            sounds.play(tracks[index]);
        }
    }

    private void stop(SoundManager sounds) {
        for (int i = 0; i < tracks.length; i++) {
            if (tracks[i] != null) tracks[i].end(sounds);
            tracks[i] = null;
        }
        if (burst != null) sounds.stop(burst);
        burst = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        ACTIVE.entrySet().removeIf(entry -> {
            var voice = entry.getValue();
            long idle = now - voice.lastUpdate;
            // A lost sustain heartbeat (out of range, interrupted field) can only silence, never detonate.
            if (idle >= 0 && idle <= (voice.stage == Stage.FLASH ? Supernova.DURATION : 30)) return false;
            voice.stop(mc.getSoundManager());
            return true;
        });
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        var sounds = Minecraft.getInstance().getSoundManager();
        ACTIVE.values().forEach(voice -> voice.stop(sounds));
        ACTIVE.clear();
    }

    private static final class Bed extends AbstractTickableSoundInstance {
        private float target;

        Bed(SoundEvent sound, Vec3 pos, float gain) {
            super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            x = pos.x;
            y = pos.y;
            z = pos.z;
            looping = true;
            target = volume = gain;
        }

        @Override public void tick() {
            volume += (target - volume) * .6f;
        }

        void end(SoundManager sounds) {
            stop();
            sounds.stop(this);
        }
    }
}
