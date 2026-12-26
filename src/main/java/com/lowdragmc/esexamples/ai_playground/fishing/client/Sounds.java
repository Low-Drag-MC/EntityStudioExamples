package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingSounds;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.client.Effects.Cue;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What goes on sounding in a bottle: the sea by its weather, the keeper's lamp and the Old One's, every reel and line, feet
 * on the pier, and the music. Only who is in there hears the weather and the music, and close to the glass a little of the
 * rest is heard from outside.
 */
final class Sounds {

    private static final float MUSIC = 0.5f;
    private static final float LOUDER = 0.65f;
    /** The tune of the calm sea is played, and then there is only the sea, for so many ticks. */
    private static final int RESTS = 700;
    /** Ticks after the storm came until there is music to it. */
    private static final int STORM_AFTER = 70;
    /** Ticks from the message to the morning's first light, and from that to its music, which that sound leads into. */
    static final int DAWN_AFTER = 40;
    private static final int DAWN_MUSIC = DAWN_AFTER + 135;
    private static final int DAWN_LASTS = 72 * 20;
    /** The keeper's lamp, in the hut behind the counter. */
    private static final Vector3f HUT = new Vector3f(Bottle.COUNTER).add(0f, 1.7f, 0f);
    /** Blocks between two steps, as Minecraft counts them. */
    private static final float STEP = 1.67f;
    /** From so much of the storm on the pier is wet. */
    private static final float WET = 0.12f;

    private static final List<SoundSource> HEARD =
            List.of(SoundSource.RECORDS, SoundSource.AMBIENT, SoundSource.HOSTILE, SoundSource.NEUTRAL);

    /** One that is there all the time, louder or not. */
    private static final class Track extends AbstractTickableSoundInstance {

        private float wants;
        private float changes = 0.03f;
        private float wantsPitch = 1f;
        private boolean ends;

        Track(String name, SoundSource source, boolean loops) {
            super(FishingSounds.of(name), source, SoundInstance.createUnseededRandom());
            volume = 0.001f;
            looping = loops;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
        }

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

        void pitch(float pitch) {
            wantsPitch = pitch;
        }

        boolean isOver() {
            return isStopped() || !Minecraft.getInstance().getSoundManager().isActive(this);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume += Math.clamp(wants - volume, -changes, changes);
            pitch += (wantsPitch - pitch) * 0.35f;
            if (ends && volume <= 0.01f) {
                stop();
            }
        }

        void end() {
            wants(0f, 0.05f);
            ends = true;
        }
    }

    private final SeaView view;
    private final List<Track> all = new ArrayList<>();
    private Track lap;
    private Track waves;
    private Track rain;
    private Track wind;
    private Track lamp;
    private Track light;
    private final Track[] reels = new Track[Voyage.FISHERS];
    private final Track[] runs = new Track[Voyage.FISHERS];
    private final Track[] strains = new Track[Voyage.FISHERS];

    @Nullable
    private Track calm;
    @Nullable
    private Track storm;
    @Nullable
    private Track morning;
    private int rests = 60;
    private int ticks;
    private int volumes;

    /** How far each of the crew went since their last step. */
    private final float[] went = new float[Voyage.FISHERS];
    private final Vec3[] stood = new Vec3[Voyage.FISHERS];

    Sounds(SeaView view) {
        this.view = view;
    }

    private Track track(String name, SoundSource source) {
        Track track = new Track(name, source, true);
        all.add(track);
        return track;
    }

    private static Track play(Track track) {
        Minecraft.getInstance().getSoundManager().play(track);
        return track;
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
        float hears = view.hears();
        if (hears <= 0f) {
            end();
            return;
        }
        if (all.isEmpty()) {
            Vec3 middle = view.place().origin();
            lap = track("lap_loop", SoundSource.AMBIENT);
            waves = track("waves_loop", SoundSource.AMBIENT);
            rain = track("rain_loop", SoundSource.AMBIENT);
            wind = track("wind_loop", SoundSource.AMBIENT);
            lamp = track("lamp_loop", SoundSource.AMBIENT).from(view.place().level(HUT));
            light = track("light_loop", SoundSource.HOSTILE).from(middle);
            for (int i = 0; i < Voyage.FISHERS; i++) {
                reels[i] = track("reel_loop", SoundSource.NEUTRAL).from(middle);
                runs[i] = track("run_loop", SoundSource.NEUTRAL).from(middle);
                strains[i] = track("strain_loop", SoundSource.NEUTRAL).from(middle);
            }
            // all in one go, or the calm sea and the wild one are never together again
            all.forEach(Sounds::play);
        } else if (++ticks % 20 == 0) {
            anew();
        }
        weather(hears);
        old(hears);
        for (int i = 0; i < Voyage.FISHERS; i++) {
            line(i, hears);
            steps(i, hears);
        }
        music(hears >= 1f && !view.chart().crew().isEmpty());
    }

    /** What the game has stopped by itself, as the sounds were loaded again, or had no place for, is begun again. */
    private void anew() {
        if (lap.isOver() || waves.isOver()) {
            Minecraft.getInstance().getSoundManager().stop(lap);
            Minecraft.getInstance().getSoundManager().stop(waves);
            play(lap);
            play(waves);
        }
        all.stream().filter(Track::isOver).forEach(Sounds::play);
        if (storm != null && storm.isOver()) {
            play(storm);
        }
    }

    private void weather(float hears) {
        boolean inside = hears >= 1f;
        float now = view.weather();
        float wild = Mth.clamp((now - 0.2f) / 0.6f, 0f, 1f);
        // from outside it is the glass one hears lapped at
        lap.wants(inside ? 0.5f * (1f - 0.85f * wild) : 0.4f * hears, 0.02f);
        waves.wants(inside ? 0.7f * wild : 0f, 0.02f);
        rain.wants(inside ? 0.65f * Mth.clamp((now - 0.15f) / 0.45f, 0f, 1f) : 0f, 0.02f);
        wind.wants(inside ? 0.05f + 0.6f * now * now + 0.1f * now : 0f, 0.02f);
        lamp.wants(0.5f * hears, 0.03f);
    }

    private void old(float hears) {
        Report.Old old = view.old.now();
        boolean there = old != null && view.old.isShown() && old.phase() != OldOne.Phase.GONE;
        if (there) {
            light.from(view.place().level(view.old.lamp()));
        }
        light.wants(there ? hears * (old.phase() == OldOne.Phase.AIMS ? 1f : 0.6f) : 0f, 0.05f);
    }

    private void line(int who, float hears) {
        Report.Line line = view.hand(who);
        SeaView.Winding winding = view.winding(who);
        boolean fast = line != null && line.state() == Tackle.State.FAST;
        Vec3 at = view.place().level(view.reel(who));
        reels[who].from(at);
        runs[who].from(at);
        strains[who].from(view.place().level(view.tip(who)));
        reels[who].wants(line != null && winding.in() > 0f ? 0.55f * hears : 0f, 0.15f);
        reels[who].pitch(winding.in() > 0f ? winding.in() : 1f);
        runs[who].wants(fast && winding.out() > 0.35f ? hears * Mth.clamp(0.3f + 0.12f * winding.out(), 0f, 0.8f) : 0f, 0.15f);
        runs[who].pitch(Mth.clamp(0.75f + 0.14f * winding.out(), 0.7f, 1.4f));
        strains[who].wants(fast ? hears * 0.75f * Mth.clamp((line.strain() - 0.55f) / 0.5f, 0f, 1f) : 0f, 0.08f);
    }

    private void steps(int who, float hears) {
        Chart.Sailor sailor = view.chart().sailor(who);
        Player player = sailor == null || sailor.boat() >= 0 ? null : view.bottle().level().getPlayerByUUID(sailor.player());
        Vec3 now = player == null ? null : player.position();
        Vec3 was = stood[who];
        stood[who] = now;
        if (now == null || was == null || now.distanceTo(was) > 1 || !player.onGround()) {
            return;
        }
        went[who] += (float) now.with(Direction.Axis.Y, 0).distanceTo(was.with(Direction.Axis.Y, 0));
        if (went[who] < STEP || player.isShiftKeyDown()) {
            return;
        }
        went[who] = 0f;
        // what one walks on there is no block, so Minecraft has no steps for it
        if (view.weather() > WET) {
            view.effects.sound(Cue.WADE, view.place().rules(now));
        } else {
            view.bottle().level().playLocalSound(now.x, now.y, now.z, SoundEvents.WOOD_STEP, SoundSource.PLAYERS, 0.15f * hears, 1f, false);
        }
    }

    private void music(boolean plays) {
        Phase phase = view.chart().phase();
        double since = view.clock.now() - view.chart().since();
        boolean dawns = phase == Phase.DAWN && since < DAWN_MUSIC + DAWN_LASTS + RESTS;

        if (plays && phase != Phase.STORM && !dawns) {
            if (calm != null && calm.isOver()) {
                calm = null;
                rests = RESTS;
            }
            if (calm == null && --rests < 0) {
                calm = play(new Track("music", SoundSource.RECORDS, false));
                calm.wants(MUSIC, 0.01f);
            }
        } else {
            calm = fades(calm);
            rests = 60;
        }
        if (plays && phase == Phase.STORM) {
            if (storm == null && since > STORM_AFTER) {
                storm = play(new Track("music_storm", SoundSource.RECORDS, true));
                storm.wants(LOUDER, 0.02f);
            }
        } else {
            storm = fades(storm);
        }
        if (plays && dawns) {
            // it goes on from the sound of the dawn, so who comes later goes without
            if (morning == null && since >= DAWN_MUSIC && since < DAWN_MUSIC + 10) {
                morning = play(new Track("music_dawn", SoundSource.RECORDS, false));
                morning.wants(LOUDER, 0.05f);
            }
        } else {
            morning = fades(morning);
        }
    }

    @Nullable
    private static Track fades(@Nullable Track track) {
        if (track != null) {
            track.end();
        }
        return null;
    }

    void end() {
        all.forEach(Track::end);
        all.clear();
        calm = fades(calm);
        storm = fades(storm);
        morning = fades(morning);
        rests = 60;
    }
}
