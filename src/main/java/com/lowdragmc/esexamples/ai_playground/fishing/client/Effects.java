package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayback;
import com.lowdragmc.entitystudio.runtime.fx.FxPlaybacks;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingSounds;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Water;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What is seen and heard for a moment, by name: a cue's sound is the event of its name ({@link FishingSounds}), and so is its
 * effect. What goes on sounding is {@link Sounds}'.
 */
final class Effects {

    /** How a cue is heard. */
    private enum Heard {
        /** Where it happens, a little higher or lower each time. */
        THERE,
        /** Where it happens, and always as it was made: it has a tune, or a beat to be kept. */
        TUNED,
        /** By all in the bottle alike, from everywhere. */
        ALL
    }

    enum Cue {
        CAST(0.8f, Heard.THERE),
        PLOP(0.8f, Heard.THERE, true),
        NIBBLE(0.8f, Heard.THERE, true),
        BITE(0.9f, Heard.TUNED, true),
        SCARED(0.8f, Heard.THERE, true),
        SPAT(0.8f, Heard.THERE, true),
        HOOKED(0.8f, Heard.THERE, true),
        LEAPS(0.8f, Heard.THERE, true),
        FALLS(0.8f, Heard.THERE, true),
        SNAPS(0.8f, Heard.THERE),
        CATCH(0.8f, Heard.TUNED, true),
        NEW_KIND(0.8f, Heard.TUNED, true),
        RECORD(0.8f, Heard.TUNED, true),
        FLOPS(0.7f, Heard.THERE, true),
        LURE(0.6f, Heard.THERE),
        STROKE(0.55f, Heard.THERE, true),
        BUMP(0.8f, Heard.THERE),
        SPLASH(0.8f, Heard.THERE, true),
        WADE(0.5f, Heard.THERE),
        INKS(0.8f, Heard.THERE, true),
        WEIGHED(0.8f, Heard.THERE, true),
        BOUGHT(0.8f, Heard.THERE, true),
        PAGE(0.6f, Heard.THERE),
        /** A notch of the reel, and a button. */
        CLICK(0.3f, Heard.THERE),
        CLICKS(0.4f, Heard.THERE),
        STORM_COMES(0.9f, Heard.ALL),
        THUNDER(1f, Heard.THERE),
        ROARS(1f, Heard.THERE),
        AIMS(0.9f, Heard.TUNED),
        RAMS(1f, Heard.THERE, true),
        MISSES(0.9f, Heard.THERE, true),
        DIVES(0.9f, Heard.THERE, true),
        BREACH(0.9f, Heard.ALL, true),
        CRASH(1f, Heard.ALL, true),
        SINKS(0.9f, Heard.ALL, true),
        BROKE(0.8f, Heard.ALL),
        PLUCKED(0.9f, Heard.ALL, true),
        GIVES(1f, Heard.TUNED, true),
        DAWN(0.8f, Heard.ALL, true),
        WON(0.8f, Heard.ALL);

        final float loud;
        final Heard heard;
        /** Whether there is an effect of its name as well. */
        final boolean seen;

        Cue(float loud, Heard heard) {
            this(loud, heard, false);
        }

        Cue(float loud, Heard heard, boolean seen) {
            this.loud = loud;
            this.heard = heard;
            this.seen = seen;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Blocks. */
    private static final double SEEN = 100;

    private record Later(long tick, Runnable what) {}

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.5f).blend(0.01f, 0.42f).frequency(15f)
            .rotation(2.2f, 0.8f, 2.0f).position(0.07f, 0.14f, 0f).build();

    private final Level level;
    private final Place place;
    private final SeaView view;
    final RandomSource random = RandomSource.create();
    private final List<Later> later = new ArrayList<>();
    /** Those that are heard from everywhere: whoever goes takes no end of them along. */
    private final List<SoundInstance> everywhere = new ArrayList<>();
    private long ticks;

    Effects(SeaView view, Level level, Place place) {
        this.view = view;
        this.level = level;
        this.place = place;
    }

    void tick() {
        ticks++;
        List<Later> now = later.stream().filter(one -> one.tick <= ticks).toList();
        later.removeAll(now);
        now.forEach(one -> one.what.run());
        everywhere.removeIf(sound -> !Minecraft.getInstance().getSoundManager().isActive(sound));
        if (view.hears() < 1f) {
            hush();
        }
    }

    /** So many ticks from now, if one is still here then. */
    void after(int ticks, Runnable what) {
        later.add(new Later(this.ticks + ticks, what));
    }

    /** At a place of the rules: heard and seen. */
    void play(Cue cue, Vector3f at) {
        play(cue, at, 1f, 1f);
    }

    /** @param much how much of it there is, 1 for what is usual; it is as loud, and as large */
    void play(Cue cue, Vector3f at, float much, float pitch) {
        sound(cue, at, much, pitch);
        show(cue, at, much);
    }

    /** Only heard. */
    void sound(Cue cue, Vector3f at) {
        sound(cue, at, 1f, 1f);
    }

    void sound(Cue cue, Vector3f at, float much, float pitch) {
        float hears = view.hears();
        if (cue.heard == Heard.ALL) {
            if (hears >= 1f) {
                SoundInstance sound = new SimpleSoundInstance(FishingSounds.of(cue.id()).getLocation(), SoundSource.NEUTRAL, cue.loud * much, pitch,
                        SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
                everywhere.add(sound);
                Minecraft.getInstance().getSoundManager().play(sound);
            }
        } else if (hears > 0f) {
            Vec3 there = place.level(at);
            level.playLocalSound(there.x, there.y, there.z, FishingSounds.of(cue.id()), SoundSource.NEUTRAL, cue.loud * much * hears,
                    cue.heard == Heard.TUNED ? pitch : pitch * (0.95f + 0.1f * random.nextFloat()), false);
        }
    }

    /** Only seen. What happens about the water's face is shown on it, however high it is there. */
    void show(Cue cue, Vector3f at, float much) {
        FxPlayback playback = cue.seen ? FxPlaybacks.current() : null;
        if (playback == null || place.level(at).distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) > SEEN * SEEN) {
            return;
        }
        float high = at.y > -2f && at.y < 1.5f ? Math.max(at.y, Water.high(at.x, at.z, view.show(SeaView.partial()), view.weather())) : at.y;
        Vector3f none = new Vector3f();
        playback.spawnAtLocation(view.bottle().owner().tree(), FishingExample.NS + ":" + cue.id(), place.level(at.x, high, at.z), none, none, none,
                new Vector3f(Mth.clamp(much, 0.4f, 1.6f)), cue.id());
    }

    /** Heard by this player alone. */
    static void tell(Cue cue, float loud, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(FishingSounds.of(cue.id()), pitch, loud));
    }

    static void shake(float strength) {
        ViewOverlays.shake(BLOW, strength);
    }

    /** What is heard from everywhere stops. */
    private void hush() {
        everywhere.forEach(Minecraft.getInstance().getSoundManager()::stop);
        everywhere.clear();
    }

    void close() {
        hush();
        later.clear();
    }
}
