package com.lowdragmc.esexamples.ai_playground.colossus.body;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/**
 * The giant as data, read from {@value #FILE}, which the Blender script reads too: its bones, the pieces its outside is
 * made of, the seals, and the moments of its clips. A new model changes that file and no code.
 *
 * <p>Places are in blocks in the body's own space as it stands in its rest pose: feet at zero, up +Y, front −Z, its left
 * at −X.
 */
public final class Body {

    public static final String FILE = "/assets/es_examples_colossus/colossus/body.json";

    public record Bone(String name, String parent, Vector3f at) {}

    /**
     * A box with rounded edges.
     *
     * @param half its half sizes, the rounding within them
     * @param turn degrees about X, then Y, then Z
     */
    public record Piece(String name, String bone, Vector3f at, Vector3f half, Vector3f turn, float round, Surface kind) {}

    /** @param out which way it looks out of the body */
    public record Seal(String name, String bone, Vector3f at, Vector3f out) {}

    /**
     * When a clip shakes who is on the bones from {@code bones} outwards, seconds, and how hard: 1 so that nobody stays on
     * without hanging on.
     */
    public record Shaken(List<String> bones, float from, float to, float hard) {}

    /**
     * @param length  seconds
     * @param moments what happens in it, seconds from its start: when a fist lands, from when to when it sweeps
     * @param bone    what strikes in it, or null
     * @param at      which place of that bone does, in the resting body's space
     */
    public record Clip(
            String name,
            float length,
            boolean loop,
            Map<String, Float> moments,
            String bone,
            Vector3f at,
            List<Shaken> shaken) {

        /** A moment of it, seconds; a clip the file gives none of that name is a mistake in the file. */
        public float moment(String moment) {
            Float at = moments.get(moment);
            if (at == null) {
                throw new IllegalArgumentException("the clip " + name + " has no moment " + moment);
            }
            return at;
        }

        public int ticks() {
            return Math.round(length * 20f);
        }

        public int tick(String moment) {
            return Math.round(moment(moment) * 20f);
        }
    }

    public final List<Bone> bones = new ArrayList<>();
    public final List<Piece> pieces = new ArrayList<>();
    public final List<Seal> seals = new ArrayList<>();
    public final Map<String, Clip> clips = new LinkedHashMap<>();

    private Body() {}

    private static final class Shipped {
        static final Body BODY = load();
    }

    /** The one of the mod's own files. */
    public static Body shipped() {
        return Shipped.BODY;
    }

    private static Body load() {
        try (InputStream in = Body.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing");
            }
            return read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + FILE, e);
        }
    }

    @SuppressWarnings("unchecked")
    public static Body read(String text) {
        Map<String, Object> json = (Map<String, Object>) Json.read(text);
        Body body = new Body();
        for (Map<String, Object> bone : (List<Map<String, Object>>) json.get("bones")) {
            String name = (String) bone.get("name");
            String parent = (String) bone.get("parent");
            Vector3f at = vector(bone, "at");
            if (both(bone)) {
                body.bones.add(new Bone(name + ".R", paired(parent, ".R"), at));
                body.bones.add(new Bone(name + ".L", paired(parent, ".L"), mirrored(at)));
            } else {
                body.bones.add(new Bone(name, parent, at));
            }
        }
        for (Map<String, Object> piece : (List<Map<String, Object>>) json.get("pieces")) {
            String name = (String) piece.get("name");
            String bone = (String) piece.get("bone");
            Vector3f at = vector(piece, "at");
            Vector3f half = vector(piece, "half");
            Vector3f turn = piece.containsKey("turn") ? vector(piece, "turn") : new Vector3f();
            float round = piece.containsKey("round") ? number(piece, "round") : 0.1f;
            Surface kind = Surface.valueOf(((String) piece.get("kind")).toUpperCase(Locale.ROOT));
            if (both(piece)) {
                body.pieces.add(new Piece(name + ".R", bone + ".R", at, half, turn, round, kind));
                Vector3f other = new Vector3f(turn.x, -turn.y, -turn.z);
                body.pieces.add(new Piece(name + ".L", bone + ".L", mirrored(at), half, other, round, kind));
            } else {
                body.pieces.add(new Piece(name, bone, at, half, turn, round, kind));
            }
        }
        for (Map<String, Object> seal : (List<Map<String, Object>>) json.get("seals")) {
            body.seals.add(new Seal(
                    (String) seal.get("name"),
                    (String) seal.get("bone"),
                    vector(seal, "at"),
                    vector(seal, "out").normalize()));
        }
        ((Map<String, Map<String, Object>>) json.get("clips")).forEach((name, clip) -> {
            Map<String, Float> moments = new LinkedHashMap<>();
            for (String moment : clip.keySet()) {
                if (clip.get(moment) instanceof Double && !moment.equals("length")) {
                    moments.put(moment, number(clip, moment));
                }
            }
            boolean loop = Boolean.TRUE.equals(clip.get("loop"));
            List<Shaken> shaken = new ArrayList<>();
            for (Map<String, Object> part :
                    (List<Map<String, Object>>) clip.getOrDefault("shaken", List.of())) {
                shaken.add(new Shaken(
                        (List<String>) part.get("bones"),
                        number(part, "from"),
                        number(part, "to"),
                        number(part, "hard")));
            }
            Vector3f at = clip.containsKey("at") ? vector(clip, "at") : new Vector3f();
            String bone = (String) clip.get("bone");
            body.clips.put(name, new Clip(name, number(clip, "length"), loop, moments, bone, at, shaken));
        });
        return body;
    }

    public Clip clip(String name) {
        Clip clip = clips.get(name);
        if (clip == null) {
            throw new IllegalArgumentException("no clip " + name);
        }
        return clip;
    }

    private static boolean both(Map<String, Object> of) {
        return Boolean.TRUE.equals(of.get("both"));
    }

    private static float number(Map<String, Object> of, String name) {
        return ((Double) of.get(name)).floatValue();
    }

    /** A parent named with a trailing star is the one on the same side. */
    private static String paired(String parent, String side) {
        return parent != null && parent.endsWith("*") ? parent.substring(0, parent.length() - 1) + side : parent;
    }

    private static Vector3f mirrored(Vector3f of) {
        return new Vector3f(-of.x, of.y, of.z);
    }

    private static Vector3f vector(Map<String, Object> of, String name) {
        List<?> array = (List<?>) of.get(name);
        return new Vector3f(
                ((Double) array.get(0)).floatValue(),
                ((Double) array.get(1)).floatValue(),
                ((Double) array.get(2)).floatValue());
    }
}
