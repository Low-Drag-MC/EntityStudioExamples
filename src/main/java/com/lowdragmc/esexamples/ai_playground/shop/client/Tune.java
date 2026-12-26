package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.esexamples.ai_playground.shop.ShopSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * A loop as loud as it is told to be, every tick. Minecraft plays no more than eight pieces of music at a time, so one that
 * nobody hears is stopped and leaves its place to others.
 */
final class Tune {

    private static final float FADES = 1 / 25f;
    /** Ticks of silence until it is stopped. */
    private static final int RESTS = 40;
    /** Ticks until it is tried again when there was no place for it. */
    private static final int AGAIN = 20;

    private static final class Voice extends AbstractTickableSoundInstance {

        private float wanted;
        private boolean ends;
        private int silent;

        Voice(String name, SoundSource source) {
            super(ShopSounds.of(name), source, SoundInstance.createUnseededRandom());
            volume = 0f;
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume += Math.clamp((ends ? 0f : wanted) - volume, -FADES, FADES);
            silent = volume > 0f || wanted > 0f ? 0 : silent + 1;
            if (silent > RESTS || ends && volume <= 0f) {
                stop();
            }
        }
    }

    private final String name;
    private final SoundSource source;
    @Nullable
    private Voice voice;
    private int waits;

    Tune(String name, SoundSource source) {
        this.name = name;
        this.source = source;
    }

    void loud(float volume) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        // what is set to nothing in the options Minecraft drops, and still says that it is played
        boolean muted = Minecraft.getInstance().options.getSoundSourceVolume(source) <= 0f;
        if (voice != null && (muted || voice.isStopped() || !sounds.isActive(voice))) {
            end();
        }
        waits = Math.max(0, waits - 1);
        if (voice == null && !muted && volume > 0f && waits == 0) {
            waits = AGAIN;
            Voice next = new Voice(name, source);
            sounds.play(next);
            voice = sounds.isActive(next) ? next : null;
        }
        if (voice != null) {
            voice.wanted = volume;
        }
    }

    void end() {
        if (voice != null) {
            voice.ends = true;
            voice = null;
        }
    }
}
