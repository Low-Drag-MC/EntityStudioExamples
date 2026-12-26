package com.lowdragmc.esexamples.ai_playground.band.rules;

import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A song: what is played when, in seconds from its beginning.
 *
 * @param bpm beats to the minute
 * @param swing how late the off beats come, as a share of half a beat
 * @param length how long its sound is
 * @param parts what it goes through, the first from the beginning on
 * @param strokes by the name of what is struck, when
 * @param tunes the notes of guitar, bass and voice
 * @param charts what one plays of it
 */
public record Song(
        String id,
        float bpm,
        int beatsPerBar,
        float swing,
        float length,
        List<Section> parts,
        Map<String, float[]> strokes,
        Map<Part, List<Tone>> tunes,
        float[] beats,
        Map<Level, List<Note>> charts) {

    /**
     * A part of a song.
     *
     * @param focus who leads in it, or null when all do
     * @param energy how wild it is, 0 to 1
     */
    public record Section(float at, String name, @Nullable Part focus, float energy) {}

    /**
     * A tone.
     *
     * @param pitch as MIDI counts it
     * @param kind for a guitar {@code chord} or {@code riff}, for a voice its vowel, {@code a} or {@code o}
     */
    public record Tone(float at, float length, int pitch, String kind) {

        public float end() {
            return at + length;
        }
    }

    public Section partAt(float time) {
        Section now = parts.getFirst();
        for (Section part : parts) {
            if (part.at > time) {
                break;
            }
            now = part;
        }
        return now;
    }

    /** Which beat it is at {@code time}, with its fraction: 0 is the first of the song, and before it there are as many as needed. */
    public float beatAt(float time) {
        return (time - beats[0]) * bpm / 60f;
    }

    public float timeOf(float beat) {
        return beats[0] + beat * 60f / bpm;
    }

    public List<Note> chart(Level level) {
        return charts.get(level);
    }

    /** The number of the last of {@code times} that is not after {@code time}, or -1. */
    public static int last(float[] times, float time) {
        int low = 0;
        int high = times.length;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (times[middle] <= time) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low - 1;
    }

    /** The number of the last tone that has begun at {@code time}, or -1. */
    public static int last(List<Tone> tones, float time) {
        int low = 0;
        int high = tones.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (tones.get(middle).at <= time) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low - 1;
    }

    /** How hard {@code name} was struck lately: 1 as it is, falling to nothing within {@code fades} seconds. */
    public float struck(String name, float time, float fades) {
        float[] times = strokes.get(name);
        int last = times == null ? -1 : last(times, time);
        return last < 0 ? 0f : Math.max(0f, 1f - (time - times[last]) / fades);
    }
}
