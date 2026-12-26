package com.lowdragmc.esexamples.ai_playground.chess;

import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * The statue a kind of piece is: how tall it is, how it goes, and how it takes another. Lengths are blocks, times seconds.
 *
 * @param walkSpeed the ground its walk covers a second, at which its feet do not slide; {@code runSpeed} likewise
 * @param reach how far from its victim's middle it strikes
 * @param strike how long its strike takes; a knight's is its leap
 * @param contact when in its strike the victim breaks
 * @param breaks the way its victims go to pieces: a clip of their broken selves
 */
public record PieceBody(
        PieceType type,
        float height,
        float walkSpeed,
        float runSpeed,
        float reach,
        float strike,
        float contact,
        String breaks) {

    /** The blueprint's variable: how fast it goes, blocks a second. */
    public static final String SPEED = "Speed";
    /** The clip of its strike, and of a knight's way to any square. */
    public static final String STRIKE = "strike";
    public static final String LEAP = "leap";

    /** How long one lies in pieces before nothing of it moves any more. */
    public static final float IN_PIECES = 2.8f;

    private static final String ASSETS = "file(./ldlib2/assets/" + ChessExample.NS + "/";

    private static final Map<PieceType, PieceBody> BODIES = new EnumMap<>(PieceType.class);

    static {
        body(PieceType.PAWN, 2.06f, 1.72f / 0.96f, 2.5f / 0.66f, 1.55f, 2.1f, 0.97f, "thrust");
        body(PieceType.ROOK, 2.44f, 1.9f / 1.3f, 2.7f / 0.92f, 1.75f, 2.5f, 1.0f, "crush");
        body(PieceType.BISHOP, 2.40f, 1.9f, 4f, 3.2f, 2.7f, 1.80f, "burst");
        body(PieceType.QUEEN, 2.34f, 1.9f / 1.04f, 3.0f / 0.60f, 1.9f, 2.3f, 1.44f, "slice");
        body(PieceType.KING, 2.65f, 1.9f / 1.14f, 2.6f / 0.80f, 1.85f, 2.8f, 1.20f, "cleave");
        body(PieceType.KNIGHT, 2.22f, 1.7f / 0.80f, 3.4f / 0.56f, 0f, 1.9f, 1.16f, "crush");
    }

    private static void body(PieceType type, float height, float walkSpeed, float runSpeed, float reach, float strike,
            float contact, String breaks) {
        BODIES.put(type, new PieceBody(type, height, walkSpeed, runSpeed, reach, strike, contact, breaks));
    }

    public static PieceBody of(PieceType type) {
        return BODIES.get(type);
    }

    public String name() {
        return type.name().toLowerCase(Locale.ROOT);
    }

    /** The name of its model in pieces. */
    public String brokenName() {
        return name() + "_broken";
    }

    /** The name of {@code side}'s court: White's is ivory, Black's ember. */
    public static String court(Side side) {
        return side == Side.WHITE ? "ivory" : "ember";
    }

    public ResourceLocation prefab(Side side) {
        return ChessExample.id("piece/" + name() + "_" + court(side));
    }

    /** It in pieces, as they lie together the moment it breaks. */
    public ResourceLocation broken(Side side) {
        return ChessExample.id("piece/" + brokenName() + "_" + court(side));
    }

    /** What the statue is made to do, by the clip's name: a montage's reference. */
    public String montage(String clip) {
        return ASSETS + "anim/" + name() + "_" + clip + ".es_montage.nbt)";
    }

    /** How its pieces fly, by the clip's name: that clip's reference. */
    public String flight(String way) {
        return ASSETS + "es/cache/" + importId(brokenName()) + "/animation/" + way + ".es_animation.nbt)";
    }

    /** The folder an import keeps its files in: the same for the same model from build to build. */
    public static String importId(String model) {
        return UUID.nameUUIDFromBytes((ChessExample.NS + ":" + model).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
