package com.lowdragmc.esexamples.ai_playground.claw.sim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The toys there are, read once from {@code toys.json} of this mod's jar: the same on both sides. The script that makes
 * the models reads the same file.
 */
public final class ToyTable {
    public static final String FILE = "assets/es_examples_claw/claw/toys.json";
    /** How many kinds the shelf has a place for; they are the first of the table. */
    public static final int ON_SHELF = 8;

    private static final ToyTable TABLE = read();

    private final List<ToyKind> kinds;
    private final Map<String, ToyKind> byId = new HashMap<>();

    private ToyTable(List<ToyKind> kinds) {
        this.kinds = List.copyOf(kinds);
        kinds.forEach(kind -> byId.put(kind.id(), kind));
    }

    public static List<ToyKind> kinds() {
        return TABLE.kinds;
    }

    public static ToyKind kind(int index) {
        return TABLE.kinds.get(index);
    }

    public static ToyKind kind(String id) {
        ToyKind kind = TABLE.byId.get(id);
        if (kind == null) {
            throw new IllegalArgumentException("no toy " + id);
        }
        return kind;
    }

    /** The last to be won. */
    public static ToyKind big() {
        return TABLE.kinds.stream().filter(ToyKind::big).findFirst().orElseThrow();
    }

    private static ToyTable read() {
        // the class loader, not the class: a mod is a module, whose files a class does not see
        try (InputStream in = ToyTable.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("no " + FILE);
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<ToyKind> kinds = new ArrayList<>();
            for (JsonElement each : json.getAsJsonArray("kinds")) {
                kinds.add(kind(kinds.size(), each.getAsJsonObject()));
            }
            return new ToyTable(kinds);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ToyKind kind(int index, JsonObject json) {
        float friction = json.get("friction").getAsFloat();
        List<ToyKind.Part> parts = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (JsonElement each : json.getAsJsonArray("parts")) {
            JsonObject part = each.getAsJsonObject();
            List<ToyKind.Form> forms = new ArrayList<>();
            part.getAsJsonArray("shapes").forEach(shape -> forms.add(form(shape.getAsJsonObject())));
            names.add(part.get("name").getAsString());
            parts.add(new ToyKind.Part(names.getLast(),
                    part.has("to") ? names.indexOf(part.get("to").getAsString()) : -1,
                    part.get("mass").getAsFloat(), number(part, "friction", friction), vector(part, "at"),
                    part.has("joint") ? vector(part, "joint") : null, part.has("hinge") ? axis(part, "hinge") : null,
                    number(part, "cone", 30f), number(part, "twist", 30f), number(part, "hertz", 3f),
                    number(part, "damping", 0.5f), List.copyOf(forms)));
        }
        return new ToyKind(index, json.get("id").getAsString(), json.get("value").getAsInt(), friction,
                flag(json, "hard"), flag(json, "metal"), flag(json, "big"), flag(json, "special"), vector(json, "grip"),
                List.copyOf(parts));
    }

    private static ToyKind.Form form(JsonObject json) {
        float heavy = number(json, "heavy", 1f);
        if (json.has("sphere")) {
            return new ToyKind.Form.Ball(vector(json, "at"), json.get("sphere").getAsFloat(), heavy);
        }
        if (json.has("capsule")) {
            return new ToyKind.Form.Rod(vector(json, "from"), vector(json, "to"), json.get("capsule").getAsFloat(), heavy);
        }
        if (json.has("box")) {
            return new ToyKind.Form.Box(vector(json, "at"), vector(json, "box"), heavy);
        }
        JsonArray sizes = json.getAsJsonArray(json.has("cylinder") ? "cylinder" : "ring");
        float radius = sizes.get(0).getAsFloat();
        float other = sizes.get(1).getAsFloat();
        return json.has("cylinder") ? new ToyKind.Form.Disc(vector(json, "at"), axis(json, "axis"), radius, other, heavy)
                : new ToyKind.Form.Ring(vector(json, "at"), axis(json, "axis"), radius, other, heavy);
    }

    private static Vector3fc axis(JsonObject json, String key) {
        String name = json.has(key) ? json.get(key).getAsString() : "y";
        return new Vector3f(name.equals("x") ? 1f : 0f, name.equals("y") ? 1f : 0f, name.equals("z") ? 1f : 0f);
    }

    private static Vector3fc vector(JsonObject json, String key) {
        JsonArray three = json.getAsJsonArray(key);
        return new Vector3f(three.get(0).getAsFloat(), three.get(1).getAsFloat(), three.get(2).getAsFloat());
    }

    private static float number(JsonObject json, String key, float otherwise) {
        return json.has(key) ? json.get(key).getAsFloat() : otherwise;
    }

    private static boolean flag(JsonObject json, @Nullable String key) {
        return json.has(key) && json.get(key).getAsBoolean();
    }
}
