package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.core.animgraph.AnimGraphInstance;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.SpineRig;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne.Phase;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Track;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The Old One as this client shows it: its head where the server has it, its body wherever the head has been. */
final class OldLook {

    /** From the head's bone to the next, blocks: as long as the model's. */
    private static final float JOINT = OldOne.LONG / 13f;
    private static final float KEEPS = OldOne.LONG + 3f;
    private static final float LAMP_BACK = 2.8f;
    private static final float LAMP_HIGH = 3.0f;

    private record Heard(int tick, Report.Old old) {}

    private final Place place;
    private final PrefabInstance tree;
    @Nullable
    private final AnimationBlueprintComponent graph;
    /** The message in its mouth, a thing of its own. */
    private final PrefabInstance message;
    private final Map<String, Integer> slots = new HashMap<>();
    @Nullable
    private AnimGraphInstance told;

    private final ArrayDeque<Heard> heard = new ArrayDeque<>();
    /** Where the head was, the latest first, and the way it had come by then. */
    private final List<Vector3f> trail = new ArrayList<>();
    final Vector3f at = new Vector3f();
    float yaw;
    float pitch;
    float speed;
    private boolean known;
    private String clip = "";
    private float phase;
    @Nullable
    private Report.Old now;

    OldLook(Level level, Place place) {
        this.place = place;
        tree = LocalPrefabs.spawn(level, Parts.OLD_ONE, place.origin(), new Quaternionf(), null);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        message = LocalPrefabs.spawn(level, Parts.MESSAGE, place.origin(), new Quaternionf(), null);
        tree.root().setVisible(false);
        message.root().setVisible(false);
    }

    void hear(int tick, @Nullable Report.Old old) {
        if (old == null) {
            heard.clear();
            known = false;
            now = null;
            tree.root().setVisible(false);
            message.root().setVisible(false);
            return;
        }
        heard.addLast(new Heard(tick, old));
        while (heard.size() > 12) {
            heard.removeFirst();
        }
    }

    /** What it does at the moment that is shown, or null while it is not about. */
    @Nullable
    Report.Old now() {
        return now;
    }

    boolean isShown() {
        return known;
    }

    void frame(double show, float seconds) {
        if (heard.isEmpty()) {
            return;
        }
        Heard from = heard.peekFirst();
        Heard to = null;
        for (Heard one : heard) {
            if (one.tick <= show) {
                from = one;
            } else {
                to = one;
                break;
            }
        }
        now = from.old;
        Vector3f was = new Vector3f(at);
        Track track = from.old.track();
        track.at(show, at);
        yaw = track.yaw(show);
        pitch = track.pitch();
        speed = track.speed();
        if (to != null) {
            // each side's reckoning, the nearer the more
            float part = (float) Math.clamp((show - from.tick) / (to.tick - from.tick), 0, 1);
            part = part * part * (3f - 2f * part);
            Track next = to.old.track();
            at.lerp(next.at(show, new Vector3f()), part);
            yaw += wrap(next.yaw(show) - yaw) * part;
            pitch += (next.pitch() - pitch) * part;
        }
        if (!known || at.distance(was) > 6f) {
            known = true;
            trail.clear();
            for (float back = 0f; back < KEEPS; back += 0.5f) {
                trail.add(new Vector3f(at).sub((float) Math.sin(yaw) * back, 0f, (float) Math.cos(yaw) * back));
            }
            tree.root().setVisible(true);
        }
        if (trail.getFirst().distance(at) > 0.22f) {
            trail.addFirst(new Vector3f(at));
        }
        shorten();
        tree.place(place.level(at), place.facing(yaw, pitch, 0f));
        moves();
        AnimGraphInstance instance = graph == null ? null : graph.instance();
        if (instance == null) {
            return;
        }
        if (instance != told) {
            told = instance;
            slots.clear();
        }
        phase += (2f + speed * 0.9f) * seconds;
        tell(SpineRig.WAVE, now.phase() == Phase.TIRED ? 0.01f : 0.045f);
        tell(SpineRig.PHASE, phase);
        joints();
        boolean offers = now.phase() == Phase.TIRED;
        if (message.root().isVisible() != offers) {
            message.root().setVisible(offers);
        }
        if (offers) {
            message.place(place.level(mouth().add(0f, 0.12f, 0f)), place.facing(yaw + 0.9f, pitch + 0.2f, 0f));
        }
    }

    private void shorten() {
        float way = 0f;
        for (int i = 1; i < trail.size(); i++) {
            way += trail.get(i).distance(trail.get(i - 1));
            if (way > KEEPS) {
                trail.subList(i, trail.size()).clear();
                return;
            }
        }
    }

    /** The place on the trail {@code back} blocks behind the head. */
    private Vector3f behind(float back) {
        Vector3f last = at;
        float left = back;
        for (Vector3f one : trail) {
            float far = one.distance(last);
            if (far >= left && far > 1e-4f) {
                return new Vector3f(last).lerp(one, left / far);
            }
            left -= far;
            last = one;
        }
        return new Vector3f(last).sub((float) Math.sin(yaw) * left, 0f, (float) Math.cos(yaw) * left);
    }

    private void joints() {
        float lastYaw = yaw;
        float lastPitch = pitch;
        Vector3f from = behind(JOINT);
        for (int i = 1; i <= SpineRig.JOINTS; i++) {
            Vector3f to = behind(JOINT * (i + 1));
            float x = from.x - to.x;
            float y = from.y - to.y;
            float z = from.z - to.z;
            float flat = (float) Math.sqrt(x * x + z * z);
            float nextYaw = flat < 0.05f ? lastYaw : (float) Math.atan2(x, z);
            float nextPitch = (float) Math.atan2(y, Math.max(flat, 0.05f));
            // no joint bends more than so far: where it would, the rest of the body cuts the corner
            float turn = Math.clamp(wrap(nextYaw - lastYaw), -0.6f, 0.6f);
            float lift = Math.clamp(nextPitch - lastPitch, -0.6f, 0.6f);
            tell(SpineRig.joint(i), turn, -lift);
            lastYaw = wrap(lastYaw + turn);
            lastPitch += lift;
            from = to;
        }
    }

    private static float wrap(float turn) {
        return (float) (turn - 2 * Math.PI * Math.round(turn / (2 * Math.PI)));
    }

    /** The clip its phase is played with. */
    private void moves() {
        String wants = switch (now.phase()) {
            case AIMS, RAMS -> "lunge";
            case LEAPS -> "breach";
            case TIRED -> "tired";
            case GIVES -> "give";
            default -> "";
        };
        if (!wants.equals(clip) && graph != null) {
            clip = wants;
            if (wants.isEmpty()) {
                graph.montages().stop(0.4f, null);
                return;
            }
            String ref = Parts.montage("old_one", wants);
            Montage montage = tree.assets().get(ESAssetKinds.MONTAGE, ref);
            if (montage != null) {
                graph.montages().play(montage, ref, 1f, 0f, true);
            }
        }
    }

    private void tell(String name, float value) {
        int slot = slots.computeIfAbsent(name, told::paramIndex);
        if (slot >= 0) {
            told.setFloat(slot, value);
        }
    }

    private void tell(String name, float x, float y) {
        int slot = slots.computeIfAbsent(name, told::paramIndex);
        if (slot >= 0) {
            told.setFloat(slot, x);
            told.setFloat(slot + 1, y);
        }
    }

    /** The lighthouse on its back, where its light is: upright over the place where it stands. */
    Vector3f lamp() {
        return behind(LAMP_BACK).add(0f, LAMP_HIGH, 0f);
    }

    Vector3f mouth() {
        return new Vector3f(at).add((float) (Math.sin(yaw) * Math.cos(pitch)) * 0.6f, (float) Math.sin(pitch) * 0.6f,
                (float) (Math.cos(yaw) * Math.cos(pitch)) * 0.6f);
    }

    void dress(Board board) {
        board.show(tree.root());
        board.show(message.root());
    }

    void close() {
        LocalPrefabs.destroy(message);
        LocalPrefabs.destroy(tree);
    }
}
