package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusSounds;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Field;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What goes on sounding for whoever is in the arena: the morning, the wind up there, stones that work, the mirrors' hum,
 * and the music. Its four tracks run together all the time, and one of them is heard.
 */
final class Sounds {

    private static final float MUSIC = 0.72f;
    /** Ticks after the last seal until it is quiet enough for the music it rests to. */
    private static final int REST_AFTER = 150;

    /** Ticks between two looks whether all of it is played. */
    private static final int LOOKS = 20;
    private static final List<SoundSource> HEARD = List.of(SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.HOSTILE);

    /** One that is always there, louder or not. */
    private static final class Track extends AbstractTickableSoundInstance {

        private float wants;
        private float changes = 0.03f;
        private boolean ends;

        Track(String name, SoundSource source, boolean loops) {
            super(ColossusSounds.of(name), source, SoundInstance.createUnseededRandom());
            volume = 0.001f;
            looping = loops;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        /** One that comes from somewhere. */
        Track from(Vec3 at) {
            relative = false;
            attenuation = Attenuation.LINEAR;
            x = at.x;
            y = at.y;
            z = at.z;
            return this;
        }

        void wants(float volume, float perTick) {
            wants = volume;
            changes = perTick;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume += Math.clamp(wants - volume, -changes, changes);
            if (ends && volume <= 0.01f) {
                stop();
            }
        }

        void end() {
            wants(0f, 0.05f);
            ends = true;
        }
    }

    private final ArenaComponent arena;
    private final List<Track> all = new ArrayList<>();
    private final Track[] hums;
    private Track still;
    private Track awake;
    private Track climbs;
    private Track last;
    private Track valley;
    private Track wind;
    private Track creaks;
    @Nullable
    private Track rests;
    private int won;
    private int ticks;
    private int volumes;

    Sounds(ArenaComponent arena) {
        this.arena = arena;
        hums = new Track[arena.seals().size()];
    }

    private Track track(String name, SoundSource source) {
        Track track = new Track(name, source, true);
        all.add(track);
        return track;
    }

    /** What Minecraft has stopped, as with new sounds or another device, or had no place for, is begun again. */
    private static void anew(List<Track> all) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        List<Track> missing = all.stream().filter(track -> !sounds.isActive(track)).toList();
        missing.forEach(sounds::play);
    }

    /** How many of the options' volumes that are heard here are not at nothing. */
    private static int volumes() {
        int on = 0;
        for (SoundSource source : HEARD) {
            on += Minecraft.getInstance().options.getSoundSourceVolume(source) > 0f ? 1 : 0;
        }
        return on;
    }

    /** @param mine this player's mover, null while they are not in the arena */
    void tick(@Nullable ClimberMovement mine) {
        if (mine == null) {
            end();
            return;
        }
        int now = volumes();
        if (now > volumes) {
            // what was at nothing Minecraft has dropped, and still says that it is played
            end();
        }
        volumes = now;
        if (all.isEmpty()) {
            still = track("music_still", SoundSource.RECORDS);
            awake = track("music_awake", SoundSource.RECORDS);
            climbs = track("music_climb", SoundSource.RECORDS);
            last = track("music_last", SoundSource.RECORDS);
            valley = track("valley_loop", SoundSource.AMBIENT);
            wind = track("wind_high_loop", SoundSource.AMBIENT);
            creaks = track("creak_loop", SoundSource.HOSTILE).from(arena.origin());
            for (int i = 0; i < hums.length; i++) {
                hums[i] = track("seal_hum_loop", SoundSource.HOSTILE).from(arena.origin());
            }
            // all in one go, or they are never together again
            all.forEach(Minecraft.getInstance().getSoundManager()::play);
        } else if (++ticks % LOOKS == 0) {
            anew(all);
        }
        Climb c = mine.climb();
        String clip = arena.timeline().at(arena.clock()).clip();
        music(clip, c);
        float high = (float) (mine.hostEntity().getY() - arena.origin().y);
        float up = c.on() ? Mth.clamp((high - 6f) / 16f, 0f, 1f) : 0f;
        valley.wants(0.65f - 0.35f * up, 0.02f);
        wind.wants(0.75f * up, 0.02f);
        boolean lives = !clip.equals("dead") && !clip.equals("sleep");
        creaks.wants(c.on() && lives ? 0.7f : 0f, 0.04f);
        if (c.on()) {
            Vec3 at = mine.hostEntity().position();
            creaks.from(at.add(0, 1, 0));
        }
        for (int i = 0; i < hums.length; i++) {
            Field.Mark mark = arena.seals().get(i);
            Vector3f at = arena.frame(arena.clock()).toArena(mark.bone(), mark.at(), new Vector3f());
            hums[i].from(arena.origin().add(at.x, at.y, at.z));
            hums[i].wants(arena.health().isOpen(i) ? 0.8f : 0f, 0.05f);
        }
    }

    private void music(String clip, Climb c) {
        boolean sleeps = clip.equals("sleep");
        won = arena.isWon() ? won + 1 : 0;
        boolean ends = won > 0;
        boolean theLast = arena.health().broken() == arena.health().count() - 1;
        Track heard = ends ? null : sleeps ? still : theLast ? last : c.on() ? climbs : awake;
        for (Track each : List.of(still, awake, climbs, last)) {
            // the bell of the last mirror is in another key: nothing may be left of it then
            each.wants(each == heard ? MUSIC : 0f, ends ? 0.05f : each == heard ? 0.03f : 0.015f);
        }
        if (won == REST_AFTER) {
            rests = new Track("music_rest", SoundSource.RECORDS, false);
            rests.wants(MUSIC, 0.1f);
            Minecraft.getInstance().getSoundManager().play(rests);
        } else if (!ends && rests != null) {
            rests.end();
            rests = null;
        }
    }

    void end() {
        all.forEach(Track::end);
        all.clear();
        if (rests != null) {
            rests.end();
            rests = null;
        }
    }
}
