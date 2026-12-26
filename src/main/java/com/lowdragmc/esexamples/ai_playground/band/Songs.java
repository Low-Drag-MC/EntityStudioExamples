package com.lowdragmc.esexamples.ai_playground.band;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Section;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Tone;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * What the band can play. Each song is a file made together with its sound, {@code assets/es_examples_band/songs/}; both
 * sides read it from the mod itself, as neither may change it.
 */
public final class Songs {

    public static final List<String> IDS = List.of("swamp_shuffle", "crypt_disco", "thunder_parade");

    private static final Map<String, Song> READ = new HashMap<>();

    private Songs() {}

    public static synchronized Song of(int number) {
        return READ.computeIfAbsent(IDS.get(number), Songs::read);
    }

    private static Song read(String id) {
        String path = "/assets/" + BandExample.NS + "/songs/" + id + ".json";
        try (InputStream in = Songs.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("there is no song " + path);
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return read(id, JsonParser.parseReader(reader).getAsJsonObject());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Song read(String id, JsonObject json) {
        List<Section> parts = new ArrayList<>();
        for (JsonElement each : json.getAsJsonArray("sections")) {
            JsonObject part = each.getAsJsonObject();
            parts.add(new Section(
                    part.get("t").getAsFloat(), part.get("name").getAsString(), part(part.get("focus").getAsString()),
                    part.get("energy").getAsFloat()));
        }
        JsonObject events = json.getAsJsonObject("events");
        Map<String, float[]> strokes = new HashMap<>();
        for (String drum : List.of("kick", "snare", "crash", "tom", "hat", "stick")) {
            strokes.put(drum, times(events.getAsJsonArray(drum)));
        }
        Map<Part, List<Tone>> tunes = new EnumMap<>(Part.class);
        for (Part part : List.of(Part.GUITAR, Part.BASS, Part.VOICE)) {
            List<Tone> tones = new ArrayList<>();
            for (JsonElement each : events.getAsJsonArray(part.id())) {
                JsonArray tone = each.getAsJsonArray();
                tones.add(new Tone(
                        tone.get(0).getAsFloat(), tone.get(1).getAsFloat(), tone.get(2).getAsInt(),
                        tone.size() > 3 ? tone.get(3).getAsString() : ""));
            }
            tunes.put(part, List.copyOf(tones));
        }
        Map<Level, List<Note>> charts = new EnumMap<>(Level.class);
        for (Level level : Level.values()) {
            List<Note> notes = new ArrayList<>();
            for (JsonElement each : json.getAsJsonObject("charts").getAsJsonArray(level.id())) {
                JsonArray note = each.getAsJsonArray();
                Part part = part(note.get(3).getAsString());
                notes.add(new Note(
                        note.get(0).getAsFloat(), note.get(1).getAsInt(), note.get(2).getAsFloat(), part == null ? Part.DRUMS : part));
            }
            charts.put(level, List.copyOf(notes));
        }
        return new Song(
                id, json.get("bpm").getAsFloat(), json.get("beatsPerBar").getAsInt(), json.get("swing").getAsFloat(),
                json.get("length").getAsFloat(), List.copyOf(parts), strokes, tunes, times(events.getAsJsonArray("beats")), charts);
    }

    @Nullable
    private static Part part(String name) {
        return name.equals("all") ? null : Part.valueOf(name.toUpperCase(Locale.ROOT));
    }

    private static float[] times(JsonArray json) {
        float[] times = new float[json.size()];
        for (int i = 0; i < times.length; i++) {
            times[i] = json.get(i).getAsFloat();
        }
        return times;
    }
}
