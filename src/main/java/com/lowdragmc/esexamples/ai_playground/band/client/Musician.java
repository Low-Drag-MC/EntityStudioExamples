package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Loop;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Move;
import com.lowdragmc.esexamples.ai_playground.band.MusicianRig;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Tone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One of the band as this client sees it: in its groove on the beat, its hands on what it plays, its mouth on the words. */
final class Musician {

    /** How long it takes a hand to go to its instrument, or away from it. */
    private static final float TAKES = 0.16f;
    /** How far under the deck it waits. */
    private static final float DOWN = 3.3f;

    final Monster who;
    private final Place place;
    private final PrefabInstance tree;
    private final AnimationBlueprintComponent graph;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    private final RandomSource random = RandomSource.create();
    private final Quaternionf turned;

    @Nullable
    private Song song;
    private Hands hands;

    private Loop wants = Loop.IDLE;
    @Nullable
    private Loop loop;
    private int looping = -1;
    private float moving;
    private float plays;
    private float idles;

    private final Vector3f looksAt = new Vector3f();
    private float yaw;
    private float pitch;
    private float blinks = 1f;
    private float mouth;
    private float throat;
    private float throatShown = -1f;
    private float grin;
    private float swells;
    /** How far it is up from under the deck: 0 to 1. */
    private float risen;
    private float under;

    /** Where a variable is in the running graph, found once for each graph. */
    @Nullable
    private AnimGraphInstance told;
    private final Map<String, Integer> slots = new HashMap<>();

    Musician(Level level, Place place, Monster who, Board board) {
        this.who = who;
        this.place = place;
        turned = new Quaternionf().rotationY((float) Math.toRadians(who.yaw));
        tree = LocalPrefabs.spawn(level, who.prefab(), place.world(who.at), place.turned(turned), null);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        board.show(tree);
        hands = Hands.of(who, Songs.of(0));
        looksAt.set(0f, 2f, -6f);
    }

    /** What it is going to play. */
    void plays(Song song) {
        this.song = song;
        hands = Hands.of(who, song);
    }

    void loop(Loop loop) {
        wants = loop;
    }

    /** Does something once, with its hands off its instrument meanwhile. */
    void move(Move move) {
        String ref = who.montage(move);
        Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, 1f, 0f, true);
            moving = move.seconds;
        }
    }

    /** It comes up through the deck, a little too fast, or goes down again. Says whether it has just come. */
    boolean stands(boolean up, float seconds) {
        float before = risen;
        risen = Math.clamp(risen + (up ? seconds / 0.62f : -seconds / 0.45f), 0f, 1f);
        float t = risen - 1f;
        under = DOWN * (up ? -(1f + 2.2f * t * t * t + 1.2f * t * t - 1f) : 1f - risen * risen);
        boolean seen = risen > 0f;
        if (tree.root().isVisible() != seen) {
            tree.root().setVisible(seen);
        }
        if (before != risen) {
            tree.place(place.world(new Vector3f(who.at).sub(0f, under, 0f)), place.turned(turned));
        }
        return up && risen == 1f && before < 1f;
    }

    /** At once, as when the show was going on before one came. */
    void stands() {
        risen = 1f;
        under = 0f;
    }

    boolean isMoving() {
        return moving > 0f;
    }

    /** Its head goes to {@code at}, a place on the stage. */
    void look(Vector3f at) {
        looksAt.set(at);
    }

    /** How far its throat is blown up for the great croak: 0 to 1. */
    void swell(float much) {
        swells = much;
    }

    /** Where {@code local}, told from its feet with what is before it at -z, is in the level. */
    Vec3 world(float x, float y, float z) {
        return place.world(turned.transform(new Vector3f(x, y, z)).add(who.at).sub(0f, under, 0f));
    }

    /** Over its head. */
    Vec3 over() {
        return switch (who) {
            case CROAK -> world(0f, 1.45f, 0f);
            case JACK -> world(0f, 2.95f, 0f);
            case SNAP -> world(0f, 2.55f, 0f);
            case BOOM -> world(0f, 2.75f, 0f);
        };
    }

    /**
     * @param time where the song is, in seconds
     * @param beat the beat with its fraction
     * @param playing whether it plays now
     */
    void frame(float seconds, float time, float beat, boolean playing) {
        idles += seconds;
        moving = Math.max(0f, moving - seconds);
        // back at its instrument a little before the move is over
        plays = Math.clamp(plays + (playing && moving < 0.25f ? seconds : -seconds) / TAKES, 0f, 1f);
        grooves(beat);
        AnimGraphInstance now = graph.instance();
        if (now == null) {
            return;
        }
        if (now != told) {
            told = now;
            slots.clear();
        }
        hands.at(time);
        for (int i = 0; i < hands.all.length; i++) {
            tell(MusicianRig.at(i), hands.all[i].at);
            tell(MusicianRig.points(i), hands.all[i].points);
            tell(MusicianRig.palm(i), hands.all[i].palm);
            tell(MusicianRig.plays(i), plays * plays * (3f - 2f * plays));
        }
        looks(seconds);
        face(seconds, time, beat, playing);
    }

    private void tell(String name, Vector3f value) {
        int at = slots.computeIfAbsent(name, told::paramIndex);
        if (at >= 0) {
            told.setFloat(at, value.x);
            told.setFloat(at + 1, value.y);
            told.setFloat(at + 2, value.z);
        }
    }

    private void tell(String name, float value) {
        int at = slots.computeIfAbsent(name, told::paramIndex);
        if (at >= 0) {
            told.setFloat(at, value);
        }
    }

    /** By how many degrees {@code bone} is leant forward, turned to its left and rolled to its left. */
    private void turn(String bone, float lean, float turn, float roll) {
        tell(MusicianRig.turn(bone), new Vector3f(lean, turn, roll));
    }

    /** Its loop goes with the song's beats, however fast that is. */
    private void grooves(float beat) {
        if (wants != loop) {
            String ref = who.montage(wants);
            Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
            if (montage == null) {
                return;
            }
            loop = wants;
            looping = graph.montages().play(montage, ref, 1f, 0f, true);
            graph.montages().setPlayRateOf(looping, 0f);
        }
        boolean calm = loop == Loop.IDLE || loop == Loop.SAD;
        float at = calm ? idles : beat * Loop.SECONDS / Loop.BEATS;
        graph.montages().setPositionOf(looping, at - Loop.SECONDS * (float) Math.floor(at / Loop.SECONDS), false);
    }

    private void looks(float seconds) {
        Vector3f way = new Quaternionf(turned).conjugate().transform(new Vector3f(looksAt).sub(who.at)).sub(0f, 1.6f, 0f);
        // to its left is towards +x turned about: it looks along -z
        float toYaw = Math.clamp((float) Math.toDegrees(Math.atan2(-way.x, -way.z)), -48f, 48f);
        float toPitch = Math.clamp((float) Math.toDegrees(Math.atan2(-way.y, Math.hypot(way.x, way.z))), -16f, 18f);
        float quick = 1f - (float) Math.exp(-6f * seconds);
        yaw += (toYaw - yaw) * quick;
        pitch += (toPitch - pitch) * quick;
    }

    private void face(float seconds, float time, float beat, boolean playing) {
        blinks -= seconds;
        if (blinks < -0.16f) {
            blinks = 1.2f + 3.4f * random.nextFloat();
        }
        float shut = blinks < 0f ? 1f - Math.abs(blinks + 0.08f) / 0.08f : 0f;
        float energy = song == null || !playing ? 0f : song.partAt(time).energy();
        float opens = 0f;
        if (song != null && playing && moving <= 0f) {
            opens = who == Monster.CROAK ? sings(time) : who == Monster.JACK ? 0f : shouts(time);
        }
        mouth += (opens - mouth) * (1f - (float) Math.exp(-(opens > mouth ? 38f : 20f) * seconds));
        float calm = 0.6f;
        float headTurn = yaw * calm;
        switch (who) {
            case CROAK -> {
                turn("head", pitch * calm - 9f * mouth, headTurn, 0f);
                turn("jaw", 30f * mouth, 0f, 0f);
                turn("tongue", -8f * mouth, 0f, 0f);
                // she shuts her eyes on the long ones
                float dreams = Math.max(shut, holds(time) * 0.85f);
                turn("lidU.L", 62f * dreams, 0f, 0f);
                turn("lidU.R", 62f * dreams, 0f, 0f);
                turn("lidD.L", -24f * Math.max(dreams, 0.4f * mouth), 0f, 0f);
                turn("lidD.R", -24f * Math.max(dreams, 0.4f * mouth), 0f, 0f);
                turn("pupil.L", 0f, 0.35f * yaw, 0f);
                turn("pupil.R", 0f, 0.35f * yaw, 0f);
                blows(seconds, time, playing);
            }
            case JACK -> {
                turn("head", pitch * calm, headTurn, 0f);
                turn("flame", 5f * (float) Math.sin(idles * 9f) + 4f * (float) Math.sin(idles * 14.3f), 20f * (float) Math.sin(idles * 5f), 0f);
                float pecks = (float) Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * beat), 4);
                turn("crowhead", playing ? 26f * pecks * energy : 0f, playing ? 0f : 30f * (float) Math.sin(idles * 0.8f), 0f);
            }
            case SNAP -> {
                turn("head", pitch * calm - 10f * mouth, headTurn, 0f);
                turn("jaw", 24f * mouth, 0f, 0f);
                turn("hat", -7f * struck(time, "crash", 0.5f), 0f, 0f);
            }
            case BOOM -> {
                grin += ((playing ? 0.25f * energy : 0f) - grin) * Math.min(1f, 4f * seconds);
                turn("head", pitch * calm - 8f * mouth, headTurn, 0f);
                turn("jaw", 26f * Math.max(mouth, grin), 0f, 0f);
                turn("lidU.L", 60f * shut, 0f, 0f);
                turn("lidU.R", 60f * shut, 0f, 0f);
                turn("pupil.L", 0f, 0.4f * yaw, 0f);
                turn("pupil.R", 0f, 0.4f * yaw, 0f);
                float since = song == null ? 9f : since("kick", time);
                // the foot comes up just before the beat and is down on it
                turn("foot.R", playing ? -16f * Math.min(1f, Math.min(since, next("kick", time)) / 0.09f) : 0f, 0f, 0f);
                if (hands instanceof Hands.Drums drums) {
                    swings("hat", drums.since(Hands.Drum.HAT, time), 7f, 26f, 9f);
                    swings("crash", drums.since(Hands.Drum.CRASH, time), 24f, 11f, 2.2f);
                    swings("ride", drums.since(Hands.Drum.RIDE, time), 13f, 12f, 3f);
                }
            }
        }
    }

    private void swings(String brass, float since, float far, float quick, float fades) {
        float swing = since > 3f ? 0f : far * (float) (Math.exp(-fades * since) * Math.sin(quick * since));
        turn(brass, -swing, 0f, 0.5f * swing);
    }

    private float struck(float time, String drum, float fades) {
        return song == null ? 0f : song.struck(drum, time, fades);
    }

    private float since(String drum, float time) {
        float[] times = song.strokes().get(drum);
        int last = Song.last(times, time);
        return last < 0 ? 9f : time - times[last];
    }

    private float next(String drum, float time) {
        if (song == null) {
            return 9f;
        }
        float[] times = song.strokes().get(drum);
        int next = Song.last(times, time) + 1;
        return next >= times.length ? 9f : times[next] - time;
    }

    /** How far her mouth is open for the word she is at. */
    private float sings(float time) {
        List<Tone> words = song.tunes().get(Part.VOICE);
        // lips move a moment before one hears it
        int at = Song.last(words, time + 0.035f);
        if (at < 0) {
            return 0f;
        }
        Tone word = words.get(at);
        float gone = time + 0.035f - word.at();
        if (gone > word.length()) {
            return 0f;
        }
        float high = (word.pitch() - 62) / 20f;
        float wide = word.kind().equals("a") ? 0.75f + 0.35f * high : 0.38f + 0.25f * high;
        float trembles = gone > 0.3f ? 0.06f * (float) Math.sin(gone * 36f) : 0f;
        // it closes between two words that touch
        return wide * Math.min(1f, (word.length() - gone) / 0.05f + 0.25f) + trembles;
    }

    /** 1 while she is on a long one. */
    private float holds(float time) {
        if (song == null) {
            return 0f;
        }
        List<Tone> words = song.tunes().get(Part.VOICE);
        int at = Song.last(words, time);
        if (at < 0 || words.get(at).length() < 0.7f) {
            return 0f;
        }
        Tone word = words.get(at);
        return Math.clamp(Math.min((time - word.at() - 0.12f) / 0.15f, (word.end() - time) / 0.12f), 0f, 1f);
    }

    /** The others shout along where all sing. */
    private float shouts(float time) {
        Song.Section part = song.partAt(time);
        return part.name().equals("chorus") && part.energy() > 0.75f ? 0.8f * sings(time) : 0f;
    }

    /** Her throat: it fills where she draws breath, and is huge in the great croak. */
    private void blows(float seconds, float time, boolean playing) {
        float to = 0.10f + 0.06f * (float) Math.sin(idles * 2.2f);
        if (playing && song != null) {
            to = Math.max(to, 0.30f * holds(time) + 0.12f * mouth);
        }
        to = Math.max(to, swells * (0.85f + 0.15f * (float) Math.sin(idles * 21f)));
        throat += (to - throat) * (1f - (float) Math.exp(-14f * seconds));
        if (Math.abs(throat - throatShown) > 0.004f) {
            throatShown = throat;
            meshes.forEach(mesh -> mesh.setMorphWeight(Monster.THROAT, throat, false));
        }
    }

    void close() {
        LocalPrefabs.destroy(tree);
    }
}
