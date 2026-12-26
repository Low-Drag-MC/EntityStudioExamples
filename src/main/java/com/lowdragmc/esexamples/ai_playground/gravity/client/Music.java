package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravitySounds;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The room's music, for who plays in it: three tracks that run together, of which more are heard the graver it is. */
final class Music {

    private static final float CALM = 0.55f;
    private static final float LOW = 35f;
    /** Not to be heard, but no silence: what is at nothing Minecraft stops as soon as any volume is set. */
    private static final float UNHEARD = 0.001f;

    private static final class Track extends AbstractTickableSoundInstance {

        private float wanted;
        private boolean ends;
        private boolean played;
        private boolean dropped;

        Track(String name, SoundSource source) {
            super(GravitySounds.of(name), source, SoundInstance.createUnseededRandom());
            volume = UNHEARD;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume += Math.clamp(Math.max(wanted, UNHEARD) - volume, -0.03f, 0.05f);
            if (ends && volume <= 0.01f) {
                stop();
            }
        }

        void play() {
            Minecraft.getInstance().getSoundManager().play(this);
            played = Minecraft.getInstance().getSoundManager().isActive(this);
        }

        /**
         * Whether Minecraft has dropped it, and would play it now: it does so with everything when the sound starts afresh,
         * as on another device, and with all of a volume that is set to nothing.
         */
        boolean isLost() {
            Minecraft minecraft = Minecraft.getInstance();
            boolean active = minecraft.getSoundManager().isActive(this);
            if (minecraft.options.getSoundSourceVolume(source) <= 0f
                    || minecraft.options.getSoundSourceVolume(SoundSource.MASTER) <= 0f && !active) {
                dropped = true;
                return false;
            }
            return dropped || played && !active;
        }

        void end() {
            wanted = 0f;
            ends = true;
        }
    }

    private final List<Track> tracks = new ArrayList<>();
    private float gust;

    void tick(ArenaLook look) {
        KitLook mine = GravityClient.mine();
        KitComponent kit = mine == null ? null : mine.kit();
        ArenaComponent arena = look.arena;
        if (kit == null || kit.arena() != arena) {
            stop();
            return;
        }
        if (tracks.stream().anyMatch(Track::isLost)) {
            stop();
        }
        if (tracks.isEmpty()) {
            // all in one go, or they are never together again
            for (String name : List.of("music_calm", "music_fight", "music_danger")) {
                tracks.add(new Track(name, SoundSource.RECORDS));
            }
            tracks.add(new Track("room_loop", SoundSource.AMBIENT));
            tracks.add(new Track("gust_loop", SoundSource.AMBIENT));
            tracks.forEach(Track::play);
        }
        Match.Phase phase = arena.phase();
        boolean fights = phase == Match.Phase.WAVE;
        boolean grave = fights && (arena.wave() == 5 || kit.isUp() && kit.health() < LOW);
        tracks.get(0).wanted = phase.isOver() ? 0f : fights ? 1f : CALM;
        tracks.get(1).wanted = fights ? 1f : 0f;
        tracks.get(2).wanted = grave ? 1f : 0f;
        tracks.get(3).wanted = 0.7f;
        // the air in one's ears
        float speed = (float) Minecraft.getInstance().player.getDeltaMovement().length() * 20f;
        gust += (Math.clamp((speed - 9f) / 18f, 0f, 1f) - gust) * 0.3f;
        tracks.get(4).wanted = gust * 0.8f;
    }

    void stop() {
        tracks.forEach(Track::end);
        tracks.clear();
    }
}
