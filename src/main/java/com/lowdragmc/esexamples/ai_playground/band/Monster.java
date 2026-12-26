package com.lowdragmc.esexamples.ai_playground.band;

import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** The four of the band: where each stands, and what its model, its clips and its rig are called. */
public enum Monster {
    /** Madame Croak, a small frog with a great voice. */
    CROAK("frog", Part.VOICE, StageRoom.at(0f, 4.10f, StageRoom.SOAP_BOX), 0f,
            List.of(), List.of("jaw", "head", "tongue", "lidU.L", "lidU.R", "lidD.L", "lidD.R", "pupil.L", "pupil.R")),
    /** Jack Twang, a scarecrow with a lantern for a head and a gourd for a guitar. */
    JACK("jack", Part.GUITAR, StageRoom.at(-2.55f, 5.0f, StageRoom.DECK), 12f,
            List.of(new Hand(".L", "guitar"), new Hand(".R", "guitar")), List.of("head", "flame", "crowhead")),
    /** Old Snap, a crocodile with a rowing boat for a bass. */
    SNAP("snap", Part.BASS, StageRoom.at(2.5f, 5.2f, StageRoom.DECK), -10f,
            List.of(new Hand(".L", "bass"), new Hand(".R", "bass")), List.of("head", "jaw", "hat")),
    /** Boom, a shaggy thing with four arms and a drum for each. */
    BOOM("boom", Part.DRUMS, StageRoom.at(0f, 8.05f, StageRoom.RISER), 0f,
            List.of(new Hand(".L", ""), new Hand(".R", ""), new Hand("2.L", ""), new Hand("2.R", "")),
            List.of("head", "jaw", "foot.R", "hat", "crash", "ride", "lidU.L", "lidU.R", "pupil.L", "pupil.R"));

    /**
     * One hand the game moves to what it plays.
     *
     * @param side what its bones' names end with: {@code uarm}, {@code farm} and {@code hand}
     * @param on the bone with which its places move, or nothing for the model's own space
     */
    public record Hand(String side, String on) {

        public String upper() {
            // the lower arms are numbered before their side: uarm2.L
            return "uarm" + side;
        }

        public String lower() {
            return "farm" + side;
        }

        public String hand() {
            return "hand" + side;
        }
    }

    /** What each does over and over: eight beats, four seconds long. */
    public enum Loop {
        IDLE,
        GROOVE,
        DRIVE,
        WILD,
        SAD;

        public static final float SECONDS = 4f;
        public static final int BEATS = 8;
    }

    /** What each does once. */
    public enum Move {
        BOW(2.6f),
        FUMBLE(1.0f),
        CHEER(2.0f);

        public final float seconds;

        Move(float seconds) {
            this.seconds = seconds;
        }
    }

    /** The slots of its blueprint its loops and its moves are played in. */
    public static final String LOOPS = "Loops";
    public static final String MOVES = "Moves";
    /** How the frog's throat is called that blows up. */
    public static final String THROAT = "throat";

    private static final String ASSETS = "file(./ldlib2/assets/" + BandExample.NS + "/";

    /** What its files are called. */
    public final String id;
    public final Part part;
    public final Vector3f at;
    /** How far it is turned to the middle, in degrees. */
    public final float yaw;
    public final List<Hand> hands;
    /** The bones the game turns by numbers of its own. */
    public final List<String> turns;

    Monster(String id, Part part, Vector3f at, float yaw, List<Hand> hands, List<String> turns) {
        this.id = id;
        this.part = part;
        this.at = at;
        this.yaw = yaw;
        this.hands = hands;
        this.turns = turns;
    }

    public static Monster of(Part part) {
        for (Monster monster : values()) {
            if (monster.part == part) {
                return monster;
            }
        }
        throw new IllegalArgumentException("nobody plays " + part);
    }

    public ResourceLocation prefab() {
        return BandExample.id(id);
    }

    /** The Control Rig that lays its hands on what it plays. */
    public ResourceLocation rig() {
        return BandExample.id(id + "_plays");
    }

    public String montage(Enum<?> clip) {
        return ASSETS + "anim/" + montageName(clip) + ".es_montage.nbt)";
    }

    public String montageName(Enum<?> clip) {
        return id + "_" + clipName(clip);
    }

    public static String clipName(Enum<?> clip) {
        return clip.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The folder an import keeps its files in: the same for the same model from build to build. */
    public static String importId(String model) {
        return UUID.nameUUIDFromBytes((BandExample.NS + ":" + model).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
