package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * What goes on sounding round a board: the night outside, the cat, the train, feet, and the music of whoever commands. The
 * march is there twice, for peace and for war; both run together, and as they fight one gives way to the other.
 */
final class Sounds {

    private static final float MUSIC = 0.60f;
    /** So near one hears the nursery without sitting down at the board. */
    private static final double NEAR = 16;
    /** Ticks after a battle until the song of the menu begins. */
    private static final int RESTS = 180;
    /** Ticks between two whistles of the train, about. */
    private static final int WHISTLES = 20 * 47;

    /** Ticks between two looks whether all of it is played. */
    private static final int LOOKS = 20;
    private static final List<SoundSource> HEARD = List.of(SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.NEUTRAL);

    /** One that is always there, louder or not. */
    private static final class Track extends AbstractTickableSoundInstance {

        private float wants;
        private float changes = 0.03f;
        private boolean ends;

        Track(String name, SoundSource source) {
            super(SoundEvent.createVariableRangeEvent(TabletopExample.id(name)), source, SoundInstance.createUnseededRandom());
            volume = 0.001f;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        void from(Vec3 at) {
            relative = false;
            attenuation = Attenuation.LINEAR;
            x = at.x;
            y = at.y;
            z = at.z;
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
            wants(0f, 0.04f);
            ends = true;
        }
    }

    private final Scene scene;
    private final List<Track> room = new ArrayList<>();
    private final List<Track> music = new ArrayList<>();
    private Track night;
    private Track purr;
    private Track train;
    private Track toys;
    private Track mice;
    private Track peace;
    private Track war;
    private Track song;
    /** How hot the battle is: every blow makes it hotter, and it cools down by itself. */
    private float heat;
    private boolean atWar;
    private int rests;
    private int whistles = WHISTLES / 3;
    private int ticks;
    private int volumes;

    Sounds(Scene scene) {
        this.scene = scene;
    }

    /** They fight: {@code strength} of 1 is a battle for a moment. */
    void heat(float strength) {
        heat = Math.min(1.6f, heat + strength);
    }

    private static Track track(List<Track> on, String name, SoundSource source) {
        Track track = new Track(name, source);
        on.add(track);
        return track;
    }

    private static void play(List<Track> all) {
        // all in one go, or they are never together again
        all.forEach(Minecraft.getInstance().getSoundManager()::play);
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

    void tick() {
        int now = volumes();
        if (now > volumes) {
            // what was at nothing Minecraft has dropped, and still says that it is played
            end();
        }
        volumes = now;
        if (++ticks % LOOKS == 0) {
            anew(room);
            anew(music);
        }
        heat *= 0.988f;
        atWar = heat > (atWar ? 0.12f : 0.4f);
        boolean commands = scene.crane().isOpen();
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean near = commands || ear.distanceTo(scene.place().origin()) < NEAR;
        if (near) {
            room(commands, ear);
        } else if (!room.isEmpty()) {
            room.forEach(Track::end);
            room.clear();
        }
        if (commands) {
            music();
        } else if (!music.isEmpty()) {
            music.forEach(Track::end);
            music.clear();
        }
    }

    private void room(boolean commands, Vec3 ear) {
        if (room.isEmpty()) {
            night = track(room, "night_loop", SoundSource.AMBIENT);
            purr = track(room, "cat_purr_loop", SoundSource.NEUTRAL);
            train = track(room, "train_loop", SoundSource.NEUTRAL);
            toys = track(room, "march_toys_loop", SoundSource.NEUTRAL);
            mice = track(room, "march_mice_loop", SoundSource.NEUTRAL);
            place(ear);
            play(room);
        }
        place(ear);
        night.wants(0.5f, 0.02f);
        purr.wants(0.55f * scene.effects().loud(scene.cat().at()), 0.03f);
        train.wants(0.30f * scene.effects().loud(scene.train().engine()), 0.03f);
        float goToys = 0f;
        float goMice = 0f;
        for (Figurine one : scene.figurines()) {
            if (one.speed() > 0.15f) {
                float loud = scene.effects().loud(one.at(0f));
                if (one.side() == com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side.TOYS) {
                    goToys += loud;
                } else {
                    goMice += loud;
                }
            }
        }
        toys.wants(march(goToys), 0.04f);
        mice.wants(march(goMice), 0.04f);
        if (--whistles < 0) {
            whistles = WHISTLES * 2 / 3 + scene.effects().random().nextInt(WHISTLES * 2 / 3);
            scene.effects().sound("train_whistle", scene.train().engine(), 0.5f, 1f);
        }
    }

    private void place(Vec3 ear) {
        purr.from(scene.effects().heardAt(ear, scene.cat().at()));
        train.from(scene.effects().heardAt(ear, scene.train().engine()));
    }

    /** One pair of feet is hardly heard, a dozen are an army. */
    private static float march(float feet) {
        return feet < 0.5f ? 0f : Math.min(0.55f, 0.16f * (float) Math.sqrt(feet));
    }

    private void music() {
        if (music.isEmpty()) {
            peace = track(music, "music_peace_loop", SoundSource.RECORDS);
            war = track(music, "music_war_loop", SoundSource.RECORDS);
            song = track(music, "music_menu_loop", SoundSource.RECORDS);
            play(music);
        }
        boolean battle = scene.board().isRunning() && !scene.isOver();
        boolean over = scene.isOver();
        rests = over ? rests + 1 : 0;
        Track heard = battle ? atWar ? war : peace : over && rests < RESTS ? null : song;
        for (Track each : music) {
            each.wants(each == heard ? MUSIC : 0f, over && rests < RESTS ? 0.05f : each == war ? 0.03f : 0.012f);
        }
    }

    void end() {
        room.forEach(Track::end);
        room.clear();
        music.forEach(Track::end);
        music.clear();
    }
}
