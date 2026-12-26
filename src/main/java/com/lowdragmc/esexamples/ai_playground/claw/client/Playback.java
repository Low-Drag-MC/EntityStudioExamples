package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Crane;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Rail;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What the server has sent of the machine, shown a little later than it comes, so that there is always a tick before and one
 * after what is drawn. A toy that sleeps is not sent: it stays where it was until the tick before it moves again.
 */
final class Playback {

    /** Ticks behind the server at the least and at the most; between them as uneven as the messages come. */
    private static final float LEAST = 1.5f;
    private static final float MOST = 6f;
    /** Further off than this many ticks the clock is set, not brought nearer. */
    private static final float LOST = 12f;

    /** The crane at one time. */
    static final class CranePose {
        Phase phase = Phase.IDLE;
        final Vector3f rail = new Vector3f(Machine.HOME_X, Machine.RAIL, Machine.HOME_Z);
        final Vector3f head = new Vector3f(Machine.HOME_X, Machine.RAIL - 0.4f, Machine.HOME_Z);
        final Quaternionf turned = new Quaternionf();
        final float[] fingers = new float[Crane.FINGERS];

        CranePose set(CranePose other) {
            return between(other, other, 0f);
        }

        CranePose between(CranePose from, CranePose to, float part) {
            phase = to.phase;
            from.rail.lerp(to.rail, part, rail);
            from.head.lerp(to.head, part, head);
            from.turned.slerp(to.turned, part, turned);
            for (int i = 0; i < fingers.length; i++) {
                fingers[i] = from.fingers[i] + (to.fingers[i] - from.fingers[i]) * part;
            }
            return this;
        }
    }

    private record Sample<T>(int tick, T value) {}

    /** What a thing was at some ticks. */
    private static final class Track<T> {
        private final List<Sample<T>> samples = new ArrayList<>();

        void add(int tick, T value) {
            if (!samples.isEmpty()) {
                Sample<T> last = samples.getLast();
                if (tick <= last.tick) {
                    return;
                }
                if (tick > last.tick + 1) {
                    samples.add(new Sample<>(tick - 1, last.value));
                }
            }
            samples.add(new Sample<>(tick, value));
        }

        /** The last sample at or before a time; what lies before it is dropped. */
        int before(float time) {
            while (samples.size() > 1 && samples.get(1).tick <= time) {
                samples.removeFirst();
            }
            return 0;
        }

        T from() {
            return samples.getFirst().value;
        }

        T to() {
            return samples.size() > 1 ? samples.get(1).value : from();
        }

        float part(float time) {
            if (samples.size() < 2) {
                return 0f;
            }
            float from = samples.get(0).tick;
            return Math.clamp((time - from) / (samples.get(1).tick - from), 0f, 1f);
        }
    }

    /** A toy as it is shown now. */
    static final class Toy {
        final int id;
        final ToyPose pose;
        boolean held;
        /** Whether it was moved by the last {@link Playback#show}. */
        boolean moved = true;
        private final Track<Frame.Toy> track = new Track<>();
        private int goneAt = Integer.MAX_VALUE;
        private Frame.Toy shown;

        private Toy(int id, ToyPose pose) {
            this.id = id;
            this.pose = pose;
        }
    }

    private final Map<Integer, Toy> toys = new LinkedHashMap<>();
    private final Track<CranePose> cranes = new Track<>();
    private final PriorityQueue<Note> notes = new PriorityQueue<>(Comparator.comparingInt(Note::tick));
    private final CranePose crane = new CranePose();
    private boolean started;
    /** The server's tick less this client's clock, and how unevenly the messages come. */
    private double offset;
    private float uneven;
    private float time;

    /** Something that happened, for when its tick is shown. */
    record Note(int tick, Frame.Note what) {}

    /** The last frame with a crane in it, as it came. */
    private Frame latest;

    void take(Frame frame, double now) {
        double sample = frame.tick - now * 20;
        if (!started || frame.full || Math.abs(sample - offset) > LOST) {
            offset = sample;
            uneven = Math.min(uneven, 2f);
        } else {
            offset += (sample - offset) * 0.08;
        }
        uneven = Math.max(uneven * 0.99f, (float) (offset - sample));
        started = true;
        if (frame.full) {
            toys.clear();
        }
        if (frame.hasCrane) {
            CranePose pose = new CranePose();
            pose.phase = frame.phase;
            pose.rail.set(frame.rail.x, Machine.RAIL, frame.rail.z);
            pose.head.set(frame.head);
            pose.turned.set(frame.headTurn);
            System.arraycopy(frame.fingers, 0, pose.fingers, 0, pose.fingers.length);
            cranes.add(frame.tick, pose);
            latest = frame;
        }
        for (Frame.Toy each : frame.toys) {
            toys.computeIfAbsent(each.id(), id -> new Toy(id, new ToyPose(each.pose().kind))).track.add(frame.tick, each);
        }
        for (int id : frame.gone) {
            if (toys.get(id) != null) {
                toys.get(id).goneAt = frame.tick;
            }
        }
        frame.notes.forEach(note -> notes.add(new Note(frame.tick, note)));
    }

    boolean isStarted() {
        return started && latest != null;
    }

    Frame latest() {
        return latest;
    }

    /** The rail of the last frame, which the driver's own goes on from. */
    Rail rail() {
        return latest.rail;
    }

    /** The machine's time that is shown, in its ticks. */
    float time() {
        return time;
    }

    float behind() {
        return Math.clamp(LEAST + uneven, LEAST, MOST);
    }

    /** Works out how everything is at this client's time {@code now}, seconds. */
    void show(double now) {
        // it never goes back
        time = (float) Math.max(time, now * 20 + offset - behind());
        if (time - (now * 20 + offset) > LOST) {
            time = (float) (now * 20 + offset - behind());
        }
        cranes.before(time);
        crane.between(cranes.from(), cranes.to(), cranes.part(time));
        for (Toy toy : toys.values()) {
            toy.track.before(time);
            Frame.Toy from = toy.track.from();
            Frame.Toy to = toy.track.to();
            boolean rests = from == to;
            toy.moved = !rests || toy.shown != from;
            toy.shown = rests ? from : null;
            toy.held = to.held();
            if (toy.moved) {
                toy.pose.between(from.pose(), to.pose(), toy.track.part(time));
            }
        }
    }

    CranePose crane() {
        return crane;
    }

    Collection<Toy> toys() {
        return toys.values();
    }

    Toy toy(int id) {
        return toys.get(id);
    }

    /** The toys that are gone by now, taken out. */
    List<Toy> takeGone() {
        List<Toy> gone = toys.values().stream().filter(toy -> toy.goneAt <= time).toList();
        gone.forEach(toy -> toys.remove(toy.id));
        return gone;
    }

    /** The next thing that has happened by now, or null. */
    Note takeNote() {
        return !notes.isEmpty() && notes.peek().tick <= time ? notes.poll() : null;
    }
}
