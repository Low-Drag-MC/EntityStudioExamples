package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.SpineRig;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish.Mood;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Track;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A fish as this client shows it: on along the way it was last told to go, and bent by it. */
public final class FishLook {

    /** From how big it is drawn, its height over the window's, it is posed every frame, and every second one. */
    private static final float BIG = 0.07f;
    private static final float SMALL = 0.03f;

    final Kind kind;
    private final Place place;
    private final PrefabInstance tree;
    @Nullable
    private final AnimationBlueprintComponent graph;
    private final Map<String, Integer> slots = new HashMap<>();
    @Nullable
    private AnimGraphInstance told;

    private Track track;
    private Mood mood = Mood.CAUGHT;
    private float size = 1f;
    /** What it was off by when it was last told, and is let go bit by bit. */
    private final Vector3f off = new Vector3f();
    private float offYaw;
    private float offPitch;
    public final Vector3f at = new Vector3f();
    float yaw;
    float pitch;
    private float turns;
    private float phase;
    private float hurry;
    private float visible;
    private boolean placed;
    private final int number;

    public FishLook(Level level, Place place, Kind kind, int number) {
        this.place = place;
        this.kind = kind;
        this.number = number;
        tree = LocalPrefabs.spawn(level, Parts.fish(kind), place.origin(), new Quaternionf(), null);
        tree.updateRate().setThresholds(BIG * BIG / 4, SMALL * SMALL / 4);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        tree.root().setVisible(false);
        phase = number * 1.7f;
    }

    Mood mood() {
        return mood;
    }

    float length() {
        return kind.body.length() * size;
    }

    public void hear(Report.Told news, double show) {
        boolean anew = mood == Mood.CAUGHT || track == null;
        if (news.mood() != mood && (news.mood() == Mood.FLEES || news.mood() == Mood.BITES)) {
            play("dart");
        }
        mood = news.mood();
        size = news.size();
        if (news.track() == null) {
            return;
        }
        Vector3f was = new Vector3f(at);
        float wasYaw = yaw;
        float wasPitch = pitch;
        track = news.track();
        track.at(show, at);
        if (anew || at.distance(was) > 3f) {
            off.zero();
            offYaw = offPitch = 0f;
            yaw = track.yaw(show);
            pitch = track.pitch();
        } else {
            was.sub(at, off);
            offYaw = wrap(wasYaw - track.yaw(show));
            offPitch = wasPitch - track.pitch();
        }
    }

    private static float wrap(float turn) {
        return (float) (turn - 2 * Math.PI * Math.round(turn / (2 * Math.PI)));
    }

    public void play(String clip) {
        String ref = Parts.montage(kind.id(), clip);
        Montage montage = graph == null ? null : tree.assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, 1f, 0f, true);
        }
    }

    /** @param show the moment that is shown, in ticks of the voyage */
    public void frame(double show, float seconds) {
        boolean seen = mood != Mood.CAUGHT && track != null;
        visible = Math.clamp(visible + (seen ? seconds : -4f * seconds), 0f, 0.8f);
        if (tree.root().isVisible() != visible > 0f) {
            tree.root().setVisible(visible > 0f);
        }
        if (!seen) {
            return;
        }
        track.at(show, at);
        float keeps = (float) Math.exp(-7f * seconds);
        off.mul(keeps);
        offYaw *= keeps;
        offPitch *= keeps;
        at.add(off);
        float before = yaw;
        yaw = track.yaw(show) + offYaw;
        pitch = track.pitch() + offPitch;
        // how it turns as it is seen, evened out: that is what bends it
        float now = seconds > 1e-4f && placed ? Math.clamp(wrap(yaw - before) / seconds, -5f, 5f) : 0f;
        turns += (now - turns) * Math.min(1f, 9f * seconds);
        placed = true;
        show(at, yaw, pitch, track.speed(), seconds, gait(show));
    }

    /** How far before or behind its even way it is: some go in beats. Seen here only. */
    private float gait(double show) {
        if (mood != Mood.ROAMS || track.speed() < 0.05f) {
            return 0f;
        }
        double time = show / 20.0 + number * 0.37;
        return switch (kind) {
            // tick, tick, stop
            case PIKE -> saw(time, 1.5f, 0.55f) * track.speed();
            case JELLY -> saw(time, 1.9f, 0.4f) * track.speed();
            case SQUID -> saw(time, 1.3f, 0.3f) * track.speed();
            case CRAB -> saw(time, 1.0f, 0.5f) * track.speed();
            default -> 0f;
        };
    }

    /** Seconds ahead of an even way for one who goes all of it in a {@code part} of the {@code round}. */
    private static float saw(double time, float round, float part) {
        double in = time % round / round;
        double gone = in < part ? 0.5 - 0.5 * Math.cos(Math.PI * in / part) : 1;
        return (float) ((gone - in) * round) * 0.8f;
    }

    /** As it is held up, or lies in the boat: where the code has it, not the sea. */
    void show(Vector3f at, float yaw, float pitch, float speed, float seconds, float ahead) {
        float length = length();
        float big = Math.min(1f, visible / 0.5f);
        Vector3f shown = new Vector3f(at).add((float) (Math.sin(yaw) * Math.cos(pitch)) * ahead, (float) Math.sin(pitch) * ahead,
                (float) (Math.cos(yaw) * Math.cos(pitch)) * ahead);
        float roll = Math.clamp(-turns * 0.12f, -0.5f, 0.5f);
        tree.place(place.level(shown), place.facing(yaw, pitch, roll));
        tree.root().transform().localScale(new Vector3f(size * (0.4f + 0.6f * big)));
        AnimGraphInstance now = graph == null ? null : graph.instance();
        if (now == null) {
            return;
        }
        if (now != told) {
            told = now;
            slots.clear();
        }
        float bodies = speed / Math.max(0.25f, length);
        hurry += (bodies - hurry) * Math.min(1f, 6f * seconds);
        phase += Math.clamp(3f + 6.5f * hurry, 3f, 34f) * seconds;
        tell(SpineRig.BEND, Math.clamp(-turns * length / Math.max(speed, 0.5f) * 1.1f - turns * 0.10f, -1.5f, 1.5f));
        tell(SpineRig.WAVE, wave() * Math.clamp(0.45f + 0.28f * hurry, 0.45f, 1.25f));
        tell(SpineRig.PHASE, phase);
        tell(SpineRig.FLAT, kind == Kind.RAY || kind == Kind.SQUID || kind == Kind.JELLY ? 1f : 0f);
    }

    /** Radians a joint: an eel is all wave, a crab has none. */
    private float wave() {
        return switch (kind) {
            case EEL -> 0.42f;
            case CRAB -> 0.02f;
            case PUFFER, SUNFISH -> 0.12f;
            case RAY, JELLY, SQUID -> 0.14f;
            case SWORDFISH, PIKE -> 0.17f;
            default -> 0.22f;
        };
    }

    private void tell(String name, float value) {
        int at = slots.computeIfAbsent(name, told::paramIndex);
        if (at >= 0) {
            told.setFloat(at, value);
        }
    }

    /** Where the hook is. */
    Vector3f mouth() {
        return nose(yaw, pitch, length()).add(at);
    }

    /** From the middle of one that lies so to its mouth. */
    static Vector3f nose(float yaw, float pitch, float length) {
        float half = 0.46f * length;
        return new Vector3f((float) (Math.sin(yaw) * Math.cos(pitch)) * half, (float) Math.sin(pitch) * half, (float) (Math.cos(yaw) * Math.cos(pitch)) * half);
    }

    void hide() {
        visible = 0f;
        tree.root().setVisible(false);
    }

    void dress(Board board) {
        board.show(tree.root());
    }

    public void close() {
        LocalPrefabs.destroy(tree);
    }
}
