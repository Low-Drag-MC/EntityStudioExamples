package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Tone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * What a musician does with their hands at any time of a song, out of the song's own notes: a stick is down on its drum the
 * moment it is heard, a string is crossed as it sounds. Lengths and places are those of the models, that {@code tools/ai_playground/band/}
 * makes; they are written in its axes, x to the musician's left, y behind them and z up.
 */
abstract class Hands {

    /** One hand: where its wrist is, where its fingers or its stick point, where its palm looks. In the prefab's axes. */
    static final class Hand {
        final Vector3f at = new Vector3f();
        final Vector3f points = new Vector3f(0f, -1f, 0f);
        final Vector3f palm = new Vector3f(0f, 0f, 1f);
    }

    final Hand[] all;

    private Hands(int count) {
        all = new Hand[count];
        for (int i = 0; i < count; i++) {
            all[i] = new Hand();
        }
    }

    /** Lays them where they are at {@code time}. */
    abstract void at(float time);

    static Hands of(Monster who, Song song) {
        return switch (who) {
            case CROAK -> new Hands(0) {
                @Override
                void at(float time) {}
            };
            case JACK -> new Strings(song, Part.GUITAR, Neck.GUITAR);
            case SNAP -> new Strings(song, Part.BASS, Neck.BASS);
            case BOOM -> new Drums(song);
        };
    }

    private static float ease(float t) {
        float x = Math.clamp(t, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    // ---- what has a neck

    /** How an instrument lies in its player's arms, and how it is held. */
    private enum Neck {
        GUITAR(new Vector3f(-0.150f, -0.330f, 1.230f), new Vector3f(0.80f, 0.04f, 0.42f), new Vector3f(0.02f, -1f, 0.10f),
                new Vector3f(0.055f, 0.050f, 0f), new Vector3f(-0.75f, -0.55f, 0.30f), new Vector3f(0.55f, -0.80f, 0f),
                new Vector3f(0f, -0.140f, -0.020f), new Vector3f(0.72f, 0.10f, 0.62f), new Vector3f(0.1f, 1f, 0.1f),
                0.100f, 0.78f, 0.36f, 40, 86, 0.055f),
        BASS(new Vector3f(0.080f, -0.670f, 0f), new Vector3f(0.255f, 0.165f, 1f), new Vector3f(-0.10f, -1f, 0.10f),
                new Vector3f(0.02f, 0.035f, 0f), new Vector3f(-0.86f, -0.45f, 0.20f), new Vector3f(-0.40f, -0.90f, 0f),
                new Vector3f(0f, -0.150f, 1.12f), new Vector3f(0.86f, 0.25f, -0.40f), new Vector3f(0.2f, 1f, 0.1f),
                0.105f, 1.62f, 1.30f, 26, 52, 0.040f);

        private final Vector3f at;
        private final Vector3f neck;
        private final Vector3f back;
        private final Vector3f side;
        /** The hand on the neck, but for how far up it is, and the one over the strings: each where, its fingers' way, its palm's. */
        private final Vector3f frets;
        private final Vector3f fretsPoint;
        private final Vector3f fretsPalm;
        private final Vector3f strikes;
        private final Vector3f strikesPoint;
        private final Vector3f strikesPalm;
        private final float fist;
        /** How far along the neck the lowest and the highest tone are, and which those are. */
        private final float low;
        private final float high;
        private final int lowest;
        private final int highest;
        /** How far over the strings a stroke goes to either side. */
        private final float wide;

        Neck(Vector3f at, Vector3f neck, Vector3f face, Vector3f frets, Vector3f fretsPoint, Vector3f fretsPalm,
                Vector3f strikes, Vector3f strikesPoint, Vector3f strikesPalm, float fist, float low, float high, int lowest, int highest,
                float wide) {
            this.at = at;
            this.neck = neck.normalize();
            Vector3f front = new Vector3f(face).fma(-face.dot(this.neck), this.neck).normalize();
            side = new Vector3f(this.neck).cross(front);
            back = front.negate();
            this.frets = frets;
            this.fretsPoint = fretsPoint;
            this.fretsPalm = fretsPalm;
            this.strikes = strikes;
            this.strikesPoint = strikesPoint;
            this.strikesPalm = strikesPalm;
            this.fist = fist;
            this.low = low;
            this.high = high;
            this.lowest = lowest;
            this.highest = highest;
            this.wide = wide;
        }

        private Vector3f way(Vector3f in) {
            return new Vector3f(side).mul(in.x).fma(in.y, back).fma(in.z, neck);
        }

        private void lay(Hand hand, Vector3f in, Vector3f points, Vector3f palm) {
            Vector3f finger = way(points).normalize();
            Vector3f wrist = way(in).add(at).fma(-fist, finger);
            hand.at.set(StageRoom.at(wrist.x, wrist.y, wrist.z));
            hand.points.set(StageRoom.at(finger.x, finger.y, finger.z));
            Vector3f looks = way(palm);
            hand.palm.set(StageRoom.at(looks.x, looks.y, looks.z));
        }

        private float fret(int pitch) {
            return low + (high - low) * Math.clamp((pitch - lowest) / (float) (highest - lowest), 0f, 1f);
        }
    }

    /** One hand goes along the neck to the tones, the other over the strings and back. */
    private static final class Strings extends Hands {

        private final List<Tone> tones;
        private final Neck neck;

        Strings(Song song, Part part, Neck neck) {
            super(2);
            tones = song.tunes().get(part);
            this.neck = neck;
        }

        @Override
        void at(float time) {
            int now = Song.last(tones, time);
            Tone last = now < 0 ? null : tones.get(now);
            Tone next = now + 1 < tones.size() ? tones.get(now + 1) : null;
            float from = last == null ? neck.fret(neck.lowest + 8) : neck.fret(last.pitch());
            float to = next == null ? from : neck.fret(next.pitch());
            float toNext = next == null ? 9f : next.at() - time;
            // there a moment before it is needed; and while a tone lasts it trembles on it
            float gone = last == null ? 9f : time - last.at();
            float moves = 1f - ease((toNext - 0.02f) / 0.13f);
            boolean holds = last != null && gone < last.length();
            float shakes = holds && gone > 0.25f ? 0.006f * (float) Math.sin(time * 34f) : 0f;
            Vector3f frets = new Vector3f(neck.frets);
            frets.z = from + (to - from) * moves + shakes;
            // between tones the fingers come off the strings a little
            frets.y += holds ? 0f : 0.014f;
            neck.lay(all[0], frets, neck.fretsPoint, neck.fretsPalm);

            // over the strings and past them as a tone sounds, and back over them with the next
            float turns = Math.min(0.075f, 0.5f * (Math.min(gone, 1f) + Math.min(toNext, 1f)));
            float past = Math.min(1f, Math.min(gone, toNext) / turns);
            float side = Math.floorMod(now, 2) == 0 ? 1f : -1f;
            Vector3f strikes = new Vector3f(neck.strikes);
            strikes.x += side * neck.wide * (float) Math.sin(past * Math.PI / 2);
            strikes.y -= 0.030f * past * past;
            neck.lay(all[1], strikes, neck.strikesPoint, neck.strikesPalm);
        }
    }

    // ---- the drums

    /** What Boom strikes: the middle of each skin and which way it looks. */
    enum Drum {
        SNARE("snare", 0.300f, -0.800f, 0.930f, -0.10f, 0.26f, 1f),
        TOM_1("", -0.250f, -1.000f, 1.170f, 0.10f, 0.42f, 1f),
        TOM_2("", 0.200f, -1.060f, 1.170f, -0.06f, 0.42f, 1f),
        FLOOR("", -0.660f, -0.660f, 0.830f, 0.24f, 0.18f, 1f),
        HAT("hat", 0.700f, -0.560f, 1.140f, -0.12f, 0.10f, 1f),
        CRASH("crash", -0.640f, -0.860f, 1.600f, 0.34f, 0.34f, 1f),
        RIDE("ride", 0.660f, -0.920f, 1.640f, -0.34f, 0.34f, 1f),
        /** Two sticks against one another, before a song begins. */
        STICKS("", 0f, -0.700f, 1.700f, 0f, 0f, 1f);

        /** The bone that swings when it is struck, or nothing. */
        final String bone;
        final Vector3f at;
        final Vector3f up;

        Drum(String bone, float x, float y, float z, float upX, float upY, float upZ) {
            this.bone = bone;
            at = new Vector3f(x, y, z);
            up = new Vector3f(upX, upY, upZ).normalize();
        }
    }

    /** One stroke of one hand. */
    record Stroke(float at, Drum drum) {}

    static final class Drums extends Hands {

        private static final int LEFT = 0;
        private static final int RIGHT = 1;
        private static final int LOW_LEFT = 2;
        private static final int LOW_RIGHT = 3;
        /** Of a stick, from the fist to its tip; and from a wrist to its fist, of the upper arms and of the lower ones. */
        private static final float STICK = 0.40f;
        private static final float[] FIST = {0.115f, 0.115f, 0.106f, 0.106f};
        /** Where each stick comes from: the shoulders. */
        private static final Vector3f[] FROM = {
                new Vector3f(0.62f, 0.05f, 1.35f), new Vector3f(-0.62f, 0.05f, 1.35f),
                new Vector3f(0.52f, 0.05f, 1.05f), new Vector3f(-0.52f, 0.05f, 1.05f)};
        /** How far out of the way each drum is for each hand. */
        private static final Map<Drum, float[]> REACH = new EnumMap<>(Map.of(
                Drum.SNARE, new float[] {1.4f, 1.1f, 0f, 1.6f},
                Drum.TOM_1, new float[] {1.8f, 0.1f, 1.2f, 0.7f},
                Drum.TOM_2, new float[] {0.4f, 0.6f, 0.5f, 1.4f},
                Drum.FLOOR, new float[] {9f, 0.9f, 9f, 0f},
                Drum.HAT, new float[] {0f, 9f, 0.9f, 9f},
                Drum.CRASH, new float[] {5f, 0f, 9f, 3f},
                Drum.RIDE, new float[] {0.2f, 4f, 3f, 9f}));
        /** Two strokes of one hand are not nearer than this, in seconds, if another hand is free. */
        private static final float RESTS = 0.10f;

        final List<List<Stroke>> byHand = new ArrayList<>();
        final List<Stroke> strokes = new ArrayList<>();

        Drums(Song song) {
            super(4);
            for (int i = 0; i < 4; i++) {
                byHand.add(new ArrayList<>());
            }
            Map<String, float[]> heard = song.strokes();
            for (float at : heard.get("snare")) {
                strokes.add(new Stroke(at, Drum.SNARE));
            }
            for (float at : heard.get("crash")) {
                strokes.add(new Stroke(at, Drum.CRASH));
            }
            for (float at : heard.get("hat")) {
                // where it is loudest he rides on the other one
                strokes.add(new Stroke(at, song.partAt(at).energy() > 0.82f ? Drum.RIDE : Drum.HAT));
            }
            // a roll goes round from the small to the large
            float last = -9f;
            int run = 0;
            for (float at : heard.get("tom")) {
                run = at - last < 0.45f ? run + 1 : 0;
                last = at;
                strokes.add(new Stroke(at, run % 8 < 3 ? Drum.TOM_2 : run % 8 < 5 ? Drum.TOM_1 : Drum.FLOOR));
            }
            strokes.sort(Comparator.comparing(Stroke::at));
            for (Stroke stroke : strokes) {
                byHand.get(best(stroke)).add(stroke);
            }
            for (float at : heard.get("stick")) {
                for (int hand : new int[] {LEFT, RIGHT}) {
                    if (isFree(hand, at)) {
                        byHand.get(hand).add(new Stroke(at, Drum.STICKS));
                    }
                }
            }
            byHand.forEach(each -> each.sort(Comparator.comparing(Stroke::at)));
        }

        /** Only where nothing else is to be struck soon. */
        private boolean isFree(int hand, float at) {
            return byHand.get(hand).stream().noneMatch(stroke -> Math.abs(stroke.at - at) < 0.5f)
                    && byHand.get(LEFT + RIGHT - hand).stream().noneMatch(stroke -> Math.abs(stroke.at - at) < 0.5f);
        }

        private int best(Stroke stroke) {
            int best = 0;
            float least = Float.MAX_VALUE;
            for (int hand = 0; hand < 4; hand++) {
                List<Stroke> had = byHand.get(hand);
                float cost = REACH.get(stroke.drum)[hand];
                if (!had.isEmpty()) {
                    Stroke last = had.getLast();
                    float gap = stroke.at - last.at;
                    cost += gap < RESTS ? 20f : (0.10f + last.drum.at.distance(stroke.drum.at)) * 0.30f / gap;
                }
                if (cost < least) {
                    least = cost;
                    best = hand;
                }
            }
            return best;
        }

        @Override
        void at(float time) {
            for (int hand = 0; hand < 4; hand++) {
                lay(hand, time);
            }
        }

        private void lay(int hand, float time) {
            List<Stroke> own = byHand.get(hand);
            int now = last(own, time);
            Stroke last = now < 0 ? null : own.get(now);
            Stroke next = now + 1 < own.size() ? own.get(now + 1) : null;
            float gone = last == null ? 9f : time - last.at;
            float left = next == null ? 9f : next.at - time;
            Drum from = last == null ? next == null ? home(hand) : next.drum : last.drum;
            Drum to = next == null || left > 2.5f ? home(hand) : next.drum;
            // it springs back, goes over to the next one in the time there is, and comes down in the last of it
            float gap = Math.min(gone + left, 0.62f);
            float way = left < 2.5f ? ease(1f - (left - 0.05f) / Math.max(0.10f, Math.min(gap * 0.8f, 0.45f))) : ease((gone - 0.2f) / 0.5f);
            float springs = Math.min(1f, gone / Math.min(0.10f, 0.35f * gap));
            float falls = Math.min(1f, left / Math.min(0.085f, 0.40f * gap));
            float high = Math.min(springs * (2f - springs), falls * falls);
            // the longer there is time, the higher it is swung
            float swing = 0.30f + 0.70f * Math.clamp((gap - 0.10f) / 0.42f, 0f, 1f);
            float lift = high * swing * (left > 1.0f && gone > 0.4f ? 0.55f : 1f);
            Vector3f tip = new Vector3f(from.at).lerp(to.at, way);
            Vector3f up = new Vector3f(from.up).lerp(to.up, way).normalize();
            if (to == Drum.STICKS && way > 0.5f || from == Drum.STICKS && way <= 0.5f) {
                // these meet from the sides
                float side = hand == LEFT ? 1f : -1f;
                up.set(side, 0.1f, 0.35f).normalize();
                tip.x += side * 0.015f;
            }
            place(all[hand], hand, tip.fma(0.34f * lift + 0.012f, up), lift);
        }

        /** The stick's tip is at {@code tip}, its hand towards the shoulder it hangs from, lower than its tip when it is swung. */
        private void place(Hand out, int hand, Vector3f tip, float lift) {
            Vector3f way = new Vector3f(tip).sub(FROM[hand]);
            way.z = 0f;
            way.normalize();
            float steep = (float) Math.toRadians(-14f + 62f * lift);
            Vector3f stick = new Vector3f(way).mul((float) Math.cos(steep)).add(0f, 0f, (float) Math.sin(steep));
            Vector3f down = new Vector3f(way).mul((float) Math.sin(steep)).add(0f, 0f, -(float) Math.cos(steep));
            Vector3f wrist = new Vector3f(tip).fma(-STICK, stick).fma(-FIST[hand], down);
            out.at.set(StageRoom.at(wrist.x, wrist.y, wrist.z));
            out.points.set(StageRoom.at(stick.x, stick.y, stick.z));
            out.palm.set(StageRoom.at(down.x, down.y, down.z));
        }

        /** Over what a hand waits when it has nothing to do for long. */
        private static Drum home(int hand) {
            return switch (hand) {
                case LEFT -> Drum.HAT;
                case RIGHT -> Drum.TOM_1;
                case LOW_LEFT -> Drum.SNARE;
                default -> Drum.FLOOR;
            };
        }

        static int last(List<Stroke> strokes, float time) {
            int low = 0;
            int high = strokes.size();
            while (low < high) {
                int middle = (low + high) >>> 1;
                if (strokes.get(middle).at <= time) {
                    low = middle + 1;
                } else {
                    high = middle;
                }
            }
            return low - 1;
        }

        /** How long ago {@code drum} was struck last, in seconds. */
        float since(Drum drum, float time) {
            for (int i = last(strokes, time); i >= 0 && time - strokes.get(i).at < 2f; i--) {
                if (strokes.get(i).drum == drum) {
                    return time - strokes.get(i).at;
                }
            }
            return 9f;
        }
    }
}
