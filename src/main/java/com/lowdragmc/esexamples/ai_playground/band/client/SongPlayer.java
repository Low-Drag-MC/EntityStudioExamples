package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ai_playground.band.BandSounds;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.mojang.blaze3d.audio.Channel;
import java.lang.reflect.Field;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.SOFTSourceLatency;
import org.lwjgl.system.MemoryStack;

/**
 * Plays a song, a track for each part of the band, and is the clock of all that is shown and struck with it.
 *
 * <p>Tracks that the game starts one after another are never quite together. So they are started unheard while the shell
 * opens, laid back at their beginnings, and when the song begins all of them are set going at once. The time is then what the
 * sound card says is heard now; between its answers, and when there is no sound at all, it runs by itself.
 */
final class SongPlayer {

    /** Without sound, and in a film, that is not drawn as fast as it is seen, the song goes by the level's time. */
    static boolean byLevel;

    /** So far from the sound the clock jumps to it; nearer it only leans that way, as the card's answers come in steps. */
    private static final double JUMPS = 0.12;
    private static final double LEANS = 3.0;

    private static final Field SOURCE = source();

    /** One part's sound. */
    private static final class Track extends AbstractTickableSoundInstance {

        private float wanted = 1f;
        /** What it is played on, once it is ready to be. */
        @Nullable
        private volatile Channel channel;

        Track(Song song, Part part) {
            super(BandSounds.of(BandSounds.track(song.id(), part)), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            // who comes by far off in the middle of a song does not hear it start
            volume = 0f;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            // away at once, and back a little softer
            volume += Math.clamp(wanted - volume, -0.5f, 0.25f);
        }

        void end() {
            stop();
        }
    }

    private final Song song;
    private final Track[] tracks = new Track[Part.values().length];
    private final Consumer<PlaySoundSourceEvent> ready = this::ready;
    private boolean started;
    private boolean heard;
    /** The sound went away in the middle of the song, and is not to be waited for. */
    private boolean lost;
    private boolean closed;
    private double time;
    private long last = System.nanoTime();

    SongPlayer(Song song) {
        this.song = song;
        NeoForge.EVENT_BUS.addListener(PlaySoundSourceEvent.class, ready);
        for (Part part : Part.values()) {
            tracks[part.ordinal()] = new Track(song, part);
            Minecraft.getInstance().getSoundManager().play(tracks[part.ordinal()]);
        }
    }

    /** On the sound's own thread. */
    private synchronized void ready(PlaySoundSourceEvent event) {
        for (Track track : tracks) {
            if (event.getSound() == track && !closed) {
                AL10.alSourceRewind(source(event.getChannel()));
                track.channel = event.getChannel();
            }
        }
    }

    /** The card's own number of a sound. It is given to another one when that sound is gone. */
    private static int source(Channel channel) {
        try {
            return SOURCE.getInt(channel);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    Song song() {
        return song;
    }

    /** Where in the song it is, in seconds as they are heard; below 0 before it begins. */
    double time() {
        return time;
    }

    /** The same this very moment, between two frames. */
    double now() {
        return isHeard() && !Minecraft.getInstance().isPaused() ? time + (System.nanoTime() - last) / 1e9 : time;
    }

    /** Whether it is the sound that says what time it is. */
    boolean isHeard() {
        return started && heard && !byLevel;
    }

    /** How loud {@code part} is to be, 1 being as it was recorded. */
    void loud(Part part, float volume) {
        tracks[part.ordinal()].wanted = volume;
    }

    /** Each frame: {@code level} is where the song would be by the level's time. */
    void frame(double level) {
        long now = System.nanoTime();
        double gone = Minecraft.getInstance().isPaused() ? 0 : (now - last) / 1e9;
        last = now;
        if (!started) {
            time = level;
            if (level >= 0) {
                started = true;
                heard = !byLevel && begin(level);
            }
            return;
        }
        if (byLevel || !heard) {
            time = level;
            // a slow disk may have kept the tracks from being there in time
            heard = !lost && !byLevel && level < song.length() - 1 && begin(level);
            return;
        }
        time += gone;
        double sounds = sounds();
        if (!Double.isNaN(sounds)) {
            double off = sounds - time;
            time += Math.abs(off) > JUMPS ? off : off * Math.min(1, LEANS * gone);
        } else if (time < song.length() - 1 && !Minecraft.getInstance().isPaused() && tracks[0].channel.stopped()) {
            // as when another device has been chosen
            heard = false;
            lost = true;
        }
    }

    /** All at once, from {@code at} on; false when not every track is there to be heard. */
    private boolean begin(double at) {
        int[] sources = new int[tracks.length];
        for (int i = 0; i < tracks.length; i++) {
            Channel channel = tracks[i].channel;
            if (channel == null || channel.stopped()) {
                return false;
            }
            sources[i] = source(channel);
        }
        AL10.alGetError();
        for (int source : sources) {
            AL10.alSourcef(source, AL11.AL_SEC_OFFSET, (float) at);
        }
        AL10.alSourcePlayv(sources);
        return AL10.alGetError() == AL10.AL_NO_ERROR;
    }

    /** What is heard now, as the sound card tells it, or not a number. */
    private double sounds() {
        Channel channel = tracks[0].channel;
        if (!channel.playing()) {
            return Double.NaN;
        }
        int source = source(channel);
        AL10.alGetError();
        double at;
        if (AL.getCapabilities().AL_SOFT_source_latency) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                var both = stack.mallocDouble(2);
                SOFTSourceLatency.alGetSourcedvSOFT(source, SOFTSourceLatency.AL_SEC_OFFSET_LATENCY_SOFT, both);
                at = both.get(0) - both.get(1);
            }
        } else {
            at = AL10.alGetSourcef(source, AL11.AL_SEC_OFFSET);
        }
        return AL10.alGetError() == AL10.AL_NO_ERROR ? at : Double.NaN;
    }

    void close() {
        NeoForge.EVENT_BUS.unregister(ready);
        synchronized (this) {
            closed = true;
        }
        for (Track track : tracks) {
            track.end();
            Channel channel = track.channel;
            if (channel != null) {
                // what is laid back at its beginning cannot be stopped, and the game only lets go of what is
                if (!channel.playing() && !channel.stopped()) {
                    channel.setVolume(0f);
                    channel.play();
                }
                channel.stop();
            }
            Minecraft.getInstance().getSoundManager().stop(track);
        }
    }

    private static Field source() {
        try {
            Field field = Channel.class.getDeclaredField("source");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }
}
