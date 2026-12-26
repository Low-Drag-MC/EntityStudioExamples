package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.CrowdRoom;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The four strings of light from the stage to this player, and the notes on them: buds of water lilies, that open where they
 * are struck and sink into the water where they are not. Nothing of a note is kept here: where it is follows from the time.
 */
final class Strings {

    /** The strings' colours, as the shaders have them. */
    static final Vector3f[] COLOURS = {
            new Vector3f(0.42f, 1.00f, 0.80f), new Vector3f(1.00f, 0.50f, 0.72f), new Vector3f(1.00f, 0.82f, 0.34f), new Vector3f(0.66f, 0.62f, 1.00f)};

    /** How long an opened bud is seen, and how long one that was missed. */
    private static final float BLOOMS = 0.62f;
    private static final float SINKS = 0.75f;
    private static final float FAST = (StageRoom.FAR - StageRoom.STRIKE);

    /** A thing of the strings, with what it looked like last. */
    private static final class Thing {
        final ESObject object;
        final List<MeshRendererBase> meshes = new ArrayList<>();
        final Vector4f shown = new Vector4f(-1f);
        boolean seen;
        boolean used;

        Thing(ESObject object) {
            this.object = object;
            object.getComponentsInChildren(MeshRendererBase.class, meshes);
        }

        void put(Vector3f at, Quaternionf turned, float x, float y, float z) {
            object.transform().localPosition(at.x, at.y, at.z);
            object.transform().localRotation(turned);
            object.transform().localScale(x, y, z);
            used = true;
        }

        void colour(String name, float r, float g, float b, float a) {
            Vector4f to = new Vector4f(r, g, b, a);
            if (!to.equals(shown, 0.002f)) {
                shown.set(to);
                meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(name, to));
            }
        }

        void done() {
            if (used != seen) {
                seen = used;
                object.setVisible(used);
            }
            used = false;
        }
    }

    private record Bloom(int lane, double at, boolean perfect) {}

    private final Place place;
    private final PrefabInstance tree;
    private final Thing road;
    private final Thing[] targets = new Thing[Note.LANES];
    private final Thing[] buds = new Thing[CrowdRoom.BUDS];
    private final Thing[] blooms = new Thing[CrowdRoom.BLOOMS];
    private final Thing[] tails = new Thing[CrowdRoom.TAILS];
    private final List<Bloom> open = new ArrayList<>();
    private final float[] pressed = new float[Note.LANES];
    private final float[] glows = new float[Note.LANES];
    private final float[] plucks = new float[Note.LANES];
    private final float[] holds = new float[Note.LANES];
    private float seen;

    Strings(Level level, Place place, Board board) {
        this.place = place;
        tree = LocalPrefabs.spawn(level, StageRoom.STRINGS, place.origin(), new Quaternionf(place.turned()), null);
        board.show(tree);
        road = thing("road");
        road.seen = true;
        for (int i = 0; i < targets.length; i++) {
            targets[i] = thing("target" + i);
            targets[i].seen = true;
        }
        for (int i = 0; i < targets.length; i++) {
            Vector4f dyed = new Vector4f(new Vector3f(COLOURS[i]).mul(0.85f), 1f);
            targets[i].meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(StageLook.DYE, dyed));
        }
        fill(buds, "bud");
        fill(blooms, "bloom");
        fill(tails, "tail");
        for (int i = 0; i < buds.length; i++) {
            Vector3f dyed = COLOURS[i % Note.LANES];
            buds[i].colour(StageLook.DYE, dyed.x, dyed.y, dyed.z, 1f);
        }
    }

    private Thing thing(String name) {
        return new Thing(tree.root().findByName(name));
    }

    private void fill(Thing[] pool, String name) {
        for (int i = 0; i < pool.length; i++) {
            pool[i] = thing(name + i);
        }
    }

    /** Where a note of {@code lane} is struck, in the level. */
    Vec3 target(int lane) {
        return place.world(StageRoom.string(lane, StageRoom.STRIKE, 0.06f));
    }

    void struck(int lane, double time, boolean perfect) {
        open.add(new Bloom(lane, time, perfect));
        plucks[lane] = 1f;
        glows[lane] = perfect ? 1.6f : 1.1f;
    }

    void missed(int lane) {
        glows[lane] = 0f;
    }

    /** Whether there is anything to be seen of it. */
    boolean isSeen() {
        return seen > 0f;
    }

    /**
     * @param shown how far the strings are there, 0 to 1
     * @param run what is played on them, or null
     */
    void frame(float seconds, double time, float beat, float shown, @Nullable Run run, Board board) {
        seen = shown;
        for (int lane = 0; lane < Note.LANES; lane++) {
            boolean down = run != null && run.isDown(lane);
            pressed[lane] += ((down ? 1f : 0f) - pressed[lane]) * Math.min(1f, 28f * seconds);
            glows[lane] *= (float) Math.exp(-7f * seconds);
            plucks[lane] *= (float) Math.exp(-5f * seconds);
            boolean held = run != null && run.judge.held(lane) >= 0;
            holds[lane] += ((held ? 1f : 0f) - holds[lane]) * Math.min(1f, 20f * seconds);
            board.set(StageLook.Board.PLUCKED, lane, plucks[lane] + 0.35f * holds[lane]);
            board.set(StageLook.Board.STRUCK, lane, 0.75f * pressed[lane] + glows[lane]);
            board.set(StageLook.Board.HELD, lane, holds[lane]);
            target(lane, shown);
        }
        float ahead = run == null ? 1.5f : run.level.ahead;
        float bpm = run == null ? 100f : run.song.bpm();
        float beats = ahead * bpm / 60f * (StageRoom.FAR - StageRoom.NEAR) / FAST;
        road.colour(StageLook.GLOW, beats / 8f, 0f, 0f, shown);
        road.used = shown > 0.01f;
        road.done();
        if (run != null && shown > 0.5f) {
            notes(run, time, beat);
        }
        opened(time);
        for (Thing[] pool : List.of(targets, buds, blooms, tails)) {
            for (Thing thing : pool) {
                thing.done();
            }
        }
    }

    private void target(int lane, float shown) {
        if (shown <= 0.01f) {
            return;
        }
        float size = shown * (1f + 0.10f * glows[lane] - 0.05f * pressed[lane]);
        targets[lane].put(StageRoom.string(lane, StageRoom.STRIKE, -0.02f - 0.035f * pressed[lane] - 0.8f * (1f - shown)),
                new Quaternionf().rotationY(lane * 1.9f), size, size, size);
        Vector3f dyed = COLOURS[lane];
        targets[lane].colour(StageLook.GLOW, dyed.x, dyed.y, dyed.z, round(0.35f + 1.1f * pressed[lane] + 0.9f * glows[lane]));
    }

    /** What changes by less is not told the graphics card. */
    private static float round(float number) {
        return Math.round(number * 50f) / 50f;
    }

    private static float deep(double left, float ahead) {
        return StageRoom.STRIKE + FAST * (float) left / ahead;
    }

    private void notes(Run run, double time, float beat) {
        int[] budOf = new int[Note.LANES];
        int tail = 0;
        float ahead = run.level.ahead;
        // some of those that are over are still on their way down
        for (int i = Math.max(0, run.judge.first() - 14); i < run.notes.size(); i++) {
            Note note = run.notes.get(i);
            float left = (float) (note.at() - time);
            if (left > ahead) {
                break;
            }
            Judge.State state = run.judge.state(i);
            boolean lost = state == Judge.State.MISSED || state == Judge.State.DROPPED;
            boolean held = state == Judge.State.HELD;
            float gone = state == Judge.State.DROPPED ? (float) (time - note.end()) : -left;
            if (state == Judge.State.DONE || lost && gone > SINKS) {
                continue;
            }
            float at = held ? StageRoom.STRIKE : deep(left, ahead);
            float sinks = lost ? Math.max(0f, gone - 0.10f) : 0f;
            float comes = Math.min(1f, (ahead - left) / 0.22f);
            if (note.isHeld() && tail < tails.length) {
                float end = Math.min(StageRoom.FAR, deep(note.end() - time, ahead));
                if (end > at + 0.02f) {
                    tail(tails[tail++], note.lane(), at, end, sinks, held, lost);
                }
            }
            if (state == Judge.State.DROPPED) {
                continue;
            }
            int number = budOf[note.lane()]++ * Note.LANES + note.lane();
            if (number >= buds.length) {
                continue;
            }
            float pulse = (float) Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * beat), 3);
            float size = comes * comes * (3f - 2f * comes) * (1f + 0.07f * pulse) * (held ? 1.12f : 1f) * (1f - 0.5f * sinks);
            Vector3f where = StageRoom.string(note.lane(), Math.max(at, StageRoom.NEAR - 0.5f), 0.02f + 0.012f * (float) Math.sin(time * 5 + i));
            where.y -= 3.4f * sinks * sinks + 0.25f * (1f - comes);
            buds[number].put(where, new Quaternionf().rotationY(i * 2.4f + (held ? (float) time * 5f : 0f)).rotateX(1.7f * sinks), size, size, size);
        }
    }

    private void tail(Thing tail, int lane, float from, float to, float sinks, boolean held, boolean lost) {
        Vector3f a = StageRoom.string(lane, from, 0.05f);
        Vector3f b = StageRoom.string(lane, to, 0.05f);
        a.y -= 2f * sinks * sinks;
        b.y -= 1.2f * sinks * sinks;
        Vector3f way = new Vector3f(b).sub(a);
        float thick = held ? 1.25f : 0.85f;
        tail.put(a, new Quaternionf().rotationTo(new Vector3f(0f, 0f, 1f), way), thick, thick, way.length());
        Vector3f dyed = COLOURS[lane];
        float dim = lost ? 0.25f : 1f;
        tail.colour(StageLook.GLOW, dyed.x * dim, dyed.y * dim, dyed.z * dim, held ? 2f : lost ? 0.4f : 0.85f);
    }

    /** Those struck lately: they open, rise a little and are gone. */
    private void opened(double time) {
        open.removeIf(bloom -> time - bloom.at > BLOOMS || time < bloom.at - 1);
        while (open.size() > blooms.length) {
            open.removeFirst();
        }
        for (int i = 0; i < open.size(); i++) {
            Bloom bloom = open.get(i);
            float t = (float) Math.max(0, time - bloom.at);
            float grows = t < 0.07f ? 0.45f + 0.75f * t / 0.07f : 1.20f - 0.20f * Math.min(1f, (t - 0.07f) / 0.08f);
            float goes = Math.clamp((BLOOMS - t) / 0.22f, 0f, 1f);
            float size = grows * goes * (bloom.perfect ? 1.18f : 0.92f);
            Vector3f at = StageRoom.string(bloom.lane, StageRoom.STRIKE, 0.03f + 0.55f * t * t);
            Vector3f dyed = COLOURS[bloom.lane];
            blooms[i].put(at, new Quaternionf().rotationY(3.4f * t + bloom.lane), size, size, size);
            blooms[i].colour(StageLook.DYE, dyed.x, dyed.y, dyed.z, 1f);
        }
    }

    void close() {
        LocalPrefabs.destroy(tree);
    }
}
