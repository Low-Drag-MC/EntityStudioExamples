package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.montage.Montage;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.StatueLook;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Piece;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** A piece as it stands on the board of this client: where it is, which way it looks, what it does and how it glows. */
final class Statue {

    /** Radians a second it turns by at most, and how much of what is left it turns in one. */
    private static final float TURNS = 12f;
    private static final float EASES = 14f;

    final PieceBody body;
    final Side side;
    /** On the board, from its middle. */
    final Vector3f at = new Vector3f();
    /** Tilted about its own middle, for one that is held in the air. */
    final Vector3f tilt = new Vector3f();

    /** In the air or held: it goes without its legs. */
    boolean carried;

    private final Place place;
    private final Effects effects;
    private final PrefabInstance tree;
    private final AnimationBlueprintComponent graph;
    private final List<MeshRendererBase> meshes = new ArrayList<>();
    private final Vector3f last = new Vector3f();
    private float yaw;
    private float wanted;
    private float speed;
    private float walked;
    private float risen = 1f;
    private float cracks;
    private float rim;
    private float rimWanted;
    private float glow = 1f;

    Statue(Level level, Place place, Effects effects, Piece piece, Vector3f at) {
        this.place = place;
        this.effects = effects;
        body = PieceBody.of(piece.type());
        side = piece.side();
        this.at.set(at);
        last.set(at);
        yaw = home();
        wanted = yaw;
        tree = LocalPrefabs.spawn(level, body.prefab(side), place.world(at), place.facing(yaw), null);
        graph = tree.root().getComponentInChildren(AnimationBlueprintComponent.class);
        graph.setUpdateRateOptimization(true);
        tree.root().getComponentsInChildren(MeshRendererBase.class, meshes);
        // they do not breathe in step
        graph.animContext().setFloat(PieceBody.SPEED, 0f);
    }

    /** The way it looks when it has nothing to do: at the other side. */
    float home() {
        return side == Side.WHITE ? 0f : (float) Math.PI;
    }

    float yaw() {
        return yaw;
    }

    void face(float yaw) {
        wanted = yaw;
    }

    void faceHome() {
        wanted = home();
    }

    /** Looks there at once. */
    void turnTo(float yaw) {
        this.yaw = yaw;
        wanted = yaw;
    }

    Vec3 world() {
        return place.world(at);
    }

    /** {@code high} blocks over its feet. */
    Vec3 world(float high) {
        return place.world(at.x, at.y + high, at.z);
    }

    /** {@code scale} times its size: a taken one at the board's side. */
    void scale(float scale) {
        tree.root().transform().localScale(scale, scale, scale);
    }

    // ---- what it does

    void play(String clip) {
        play(clip, 1f);
    }

    void play(String clip, float rate) {
        String ref = body.montage(clip);
        Montage montage = graph.owner().tree().assets().get(ESAssetKinds.MONTAGE, ref);
        if (montage != null) {
            graph.montages().play(montage, ref, rate, 0f, true);
        }
    }

    /** Lets go of whatever it does or holds. */
    void rest() {
        graph.montages().stop(0.3f, null);
    }

    // ---- how it looks

    /** How much of it is out of the ground: 1 is all. */
    void risen(float part) {
        if (part != risen) {
            risen = part;
            meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(StatueLook.RISEN, part));
        }
    }

    void cracks(float part) {
        if (part != cracks) {
            cracks = part;
            meshes.forEach(mesh -> mesh.setScalarParameterValueOnMaterials(StatueLook.CRACKS, part));
        }
    }

    /** How brightly its outline is lit, eased to over a moment. */
    void rim(float strength) {
        rimWanted = strength;
    }

    /** How brightly its own lights burn: 1 is as made. */
    void glow(float strength) {
        if (strength != glow) {
            glow = strength;
            float[] c = StatueLook.glow(side);
            Vector4f value = new Vector4f(c[0], c[1], c[2], strength);
            meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(BuiltinShaders.EMISSION_COLOR, value));
        }
    }

    // ---- every frame

    void frame(float seconds) {
        if (seconds > 0f) {
            float left = (float) Math.IEEEremainder(wanted - yaw, 2 * Math.PI);
            float most = Math.min(TURNS, Math.abs(left) * EASES + 0.5f) * seconds;
            yaw = Place.turn(yaw, wanted, most);
            float gone = (float) Math.hypot(at.x - last.x, at.z - last.z);
            float now = carried ? 0f : Math.min(gone / seconds, 2 * body.runSpeed());
            speed += (now - speed) * Math.min(1f, 18f * seconds);
            if (!carried) {
                steps(gone);
            }
            if (rim != rimWanted) {
                rim += Math.clamp(rimWanted - rim, -4f * seconds, 6f * seconds);
                float[] c = StatueLook.glow(side);
                Vector4f value = new Vector4f(c[0], c[1], c[2], rim);
                meshes.forEach(mesh -> mesh.setColorParameterValueOnMaterials(StatueLook.RIM, value));
            }
        }
        last.set(at);
        graph.animContext().setFloat(PieceBody.SPEED, speed);
        Quaternionf turned = place.facing(yaw).rotateXYZ(tilt.x, tilt.y, tilt.z);
        tree.place(world(), turned);
    }

    /** Heard and seen as each foot comes down: every half of the way a walk covers in one round. */
    private void steps(float gone) {
        if (gone <= 0f) {
            return;
        }
        boolean runs = speed > (body.walkSpeed() + body.runSpeed()) / 2;
        float stride = switch (body.type()) {
            case PAWN -> runs ? 1.25f : 0.86f;
            case ROOK -> runs ? 1.35f : 0.95f;
            case BISHOP -> 2.6f;
            case KNIGHT -> runs ? 0.85f : 0.5f;
            case QUEEN -> runs ? 1.5f : 0.95f;
            case KING -> runs ? 1.3f : 0.95f;
        };
        float before = walked;
        walked += gone;
        if ((int) (before / stride) == (int) (walked / stride)) {
            return;
        }
        switch (body.type()) {
            case PAWN, QUEEN -> effects.sound("step_light", world(), 0.55f);
            case KING, ROOK -> {
                effects.sound("step_heavy", world(), body.type() == PieceType.ROOK ? 1f : 0.7f);
                effects.play(body.type() == PieceType.ROOK ? "heavy_step" : "step", world());
                if (body.type() == PieceType.ROOK) {
                    effects.shake(world(), 0.14f);
                }
            }
            case BISHOP -> effects.sound("glide", world(), 0.6f);
            case KNIGHT -> effects.sound("hoof", world(), 0.7f);
        }
        if (body.type() == PieceType.PAWN && runs) {
            effects.sound("armour", world(), 0.3f);
        }
    }

    void remove() {
        LocalPrefabs.destroy(tree);
    }
}
