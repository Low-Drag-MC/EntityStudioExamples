package com.lowdragmc.esexamples.ai_playground.shop;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The owl as its model is made by {@code tools/ai_playground/shop/owl.py} and {@code owl_moves.py}: what it can do, and how long it takes. */
public final class KeeperBody {

    /** What it does over and over while nothing else is played. */
    public enum Gait {
        STAND("idle"),
        WALK("walk"),
        HURRY("stomp"),
        FLY("fly"),
        GLIDE("glide"),
        HOVER("hover"),
        /** Beating hard, somebody in its talons. */
        HAUL("haul"),
        DOZE("doze");

        private final String clip;

        Gait(String clip) {
            this.clip = clip;
        }

        public String clip() {
            return clip;
        }

        public boolean isInAir() {
            return this == FLY || this == GLIDE || this == HOVER || this == HAUL;
        }
    }

    /** What its face says. */
    public enum Mood {
        CALM,
        PLEASED,
        /** An offer it would take. */
        GREEDY,
        THINKING,
        OFFENDED,
        LAUGHING,
        /** Puffed up to twice its size. */
        ANGRY,
        /** Thin as a stick. */
        SHOCKED,
        SLEEPY,
        SAD
    }

    /** Blocks a second its feet cover without sliding, walking and hurrying. */
    public static final float WALKS = 0.62f / 0.86f;
    public static final float HURRIES = 0.78f / 0.62f;

    /** Where its eyes are over its feet, and how high it is. */
    public static final float EYES = 1.85f;
    public static final float HIGH = 2.3f;
    /** The bone what it carries hangs from. */
    public static final String HELD = "held";
    /** And in the air. */
    public static final List<String> TOES = List.of("toes.L", "toes.R");

    // ---- what its blueprint is told each frame: angles in degrees, lengths in blocks

    /** The {@link Gait}, by its number, and how fast it is played. */
    public static final String GAIT = "Gait";
    public static final String RATE = "Rate";
    /** How far its wings hold something before its breast: 0 to 1. */
    public static final String CARRIES = "Carries";
    /** Half of how far its head is turned from its body, to its left; its neck and its head share it. */
    public static final String LOOK_YAW = "LookYaw";
    /** Down. */
    public static final String LOOK_PITCH = "LookPitch";
    /** Its head laid on one side, as owls do. */
    public static final String LOOK_TILT = "LookTilt";
    /** How far each upper lid is down, and both lower ones up. */
    public static final String LID_LEFT = "LidLeft";
    public static final String LID_RIGHT = "LidRight";
    public static final String LID_LOW = "LidLow";
    /** How far its pupils are rolled in its eyes, to its left and down. */
    public static final String PUPIL_YAW = "PupilYaw";
    public static final String PUPIL_PITCH = "PupilPitch";
    /** Brows drawn together: the left one's angle and the right one's, its mirror. */
    public static final String BROW_LEFT = "BrowLeft";
    public static final String BROW_RIGHT = "BrowRight";
    /** Tufts laid back, and spread apart. */
    public static final String TUFT_BACK = "TuftBack";
    public static final String TUFT_LEFT = "TuftLeft";
    public static final String TUFT_RIGHT = "TuftRight";
    public static final String BEAK = "Beak";

    /** Blown up, and thin as a stick: the model's morphs. */
    public static final String PUFF = "puff";
    public static final String SLIM = "slim";
    /** Its pupils as wide as {@link #PUPILS} say, in degrees of the eye's ball; without either, as the first. */
    public static final String PUPIL_1 = "pupil1";
    public static final String PUPIL_2 = "pupil2";
    public static final float[] PUPILS = {12f, 30f, 52f};

    /** The clips it holds the end of until something else is played. */
    public static final Set<String> HOLDS = Set.of("shock");
    /** The clip over its walk while it carries something before its breast. */
    public static final String CARRY = "carry";

    private static final Map<String, Float> SECONDS = Map.ofEntries(
            Map.entry("greet", 2.4f), Map.entry("farewell", 1.9f), Map.entry("present", 1.7f), Map.entry("think", 2.8f),
            Map.entry("nod", 1.0f), Map.entry("shake", 1.2f), Map.entry("laugh", 2.3f), Map.entry("offended", 2.6f),
            Map.entry("shrug", 1.4f), Map.entry("beckon", 1.7f), Map.entry("door", 1.9f), Map.entry("scold", 2.0f),
            Map.entry("coins", 1.9f), Map.entry("shock", 1.2f), Map.entry("threat", 1.9f), Map.entry("take", 1.6f),
            Map.entry("take_low", 1.9f), Map.entry("take_high", 1.8f), Map.entry("put", 1.5f), Map.entry("take_off", 0.95f),
            Map.entry("land", 1.0f), Map.entry("grab", 0.7f), Map.entry("drop", 0.8f), Map.entry("preen", 3.0f),
            Map.entry("note", 2.8f), Map.entry("wake", 1.0f), Map.entry("ruffle", 1.3f));

    private static final List<String> MOVES = SECONDS.keySet().stream().sorted().toList();
    private static final String ASSETS = "file(./ldlib2/assets/" + ShopExample.NS + "/";

    private KeeperBody() {}

    /** The clips that are played over what it does by itself, always in the same order. */
    public static List<String> moves() {
        return MOVES;
    }

    public static float seconds(String clip) {
        return SECONDS.get(clip);
    }

    /** A clip as something it is made to do: a montage's reference. */
    public static String montage(String clip) {
        return ASSETS + "anim/owl_" + clip + ".es_montage.nbt)";
    }

    /** The folder an import keeps its files in: the same for the same model from build to build. */
    public static String importId(String model) {
        return UUID.nameUUIDFromBytes((ShopExample.NS + ":" + model).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
