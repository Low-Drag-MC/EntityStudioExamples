package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A sound that goes on for as long as the arcade is there, louder and softer: the claw's motors, the music, the hum of it all.
 * Minecraft plays no more than eight pieces of music at a time, so one that nobody hears any more is stopped until it is.
 */
final class Hum {

    /** Ticks of silence until it is stopped: more than any tune it is silent for, which it is to go on after. */
    private static final int RESTS = 200;
    /** Ticks until it is tried again when there was no place for it. */
    private static final int AGAIN = 20;

    private final class Voice extends AbstractTickableSoundInstance {

        private float wanted;
        private float wantedPitch = 1f;
        private boolean ends;
        private int silent;

        Voice() {
            super(ClawSounds.of(name), Hum.this.source, SoundInstance.createUnseededRandom());
            looping = true;
            volume = 0f;
            if (at == null) {
                relative = true;
                attenuation = Attenuation.NONE;
            } else {
                moves(at);
            }
        }

        private void moves(Vec3 to) {
            x = to.x;
            y = to.y;
            z = to.z;
        }

        private void isAtOnce(float loud) {
            volume = loud;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = Mth.lerp(0.35f, volume, wanted);
            pitch = Mth.lerp(0.35f, pitch, wantedPitch);
            silent = wanted > 0f ? 0 : silent + 1;
            if (silent > RESTS || ends && volume < 0.01f) {
                stop();
            }
        }
    }

    private final String name;
    private final SoundSource source;
    /** Where it comes from; null for what comes from all sides, which is as loud as it is told to be wherever one is. */
    @Nullable
    private Vec3 at;
    @Nullable
    private Voice voice;
    private int waits;
    private boolean onTheBeat;

    Hum(String name, SoundSource source, @Nullable Vec3 at) {
        this.name = name;
        this.source = source;
        this.at = at;
    }

    /** At once as loud as that: it comes on a beat, now or not at all. */
    Hum starts(float volume) {
        is(volume, 1f);
        onTheBeat = true;
        if (voice != null) {
            voice.isAtOnce(volume);
        }
        return this;
    }

    void moves(Vec3 to) {
        at = to;
        if (voice != null) {
            voice.moves(to);
        }
    }

    void is(float volume, float pitch) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        // what is set to nothing in the options Minecraft drops, and still says that it is played
        boolean muted = Minecraft.getInstance().options.getSoundSourceVolume(source) <= 0f;
        if (voice != null && (muted || voice.isStopped() || !sounds.isActive(voice))) {
            end();
        }
        waits = Math.max(0, waits - 1);
        if (voice == null && !muted && volume > 0f && waits == 0 && !onTheBeat) {
            waits = AGAIN;
            Voice next = new Voice();
            sounds.play(next);
            voice = sounds.isActive(next) ? next : null;
        }
        if (voice != null) {
            voice.wanted = volume;
            voice.wantedPitch = pitch;
        }
    }

    /** Dies away. */
    void fades() {
        if (voice != null) {
            voice.wanted = 0f;
            voice.ends = true;
            voice = null;
        }
    }

    void end() {
        if (voice != null) {
            Minecraft.getInstance().getSoundManager().stop(voice);
            voice.wanted = 0f;
            voice.ends = true;
            voice = null;
        }
    }
}
