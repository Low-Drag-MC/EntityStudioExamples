package com.lowdragmc.esexamples.ai_playground.chess.dev;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.runtime.body.BodyShapeComponent;
import com.lowdragmc.entitystudio.runtime.body.StanceShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.chess.ChessCourt;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.StatueLook;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** Makes the board's prefab: the court's model in its materials, what one walks on and into, its lights and its fires. */
final class CourtAssets {

    /** The model's slots that are not lit stone or metal: what burns in the lamps. */
    private static final String GLOW = "glow";
    /** Corners a round floor is made of for those who walk on it. */
    private static final int ROUND = 32;

    private CourtAssets() {}

    /** @param stone the shader the court is drawn with */
    static void build(String stone) {
        SourceModel source = Files.imported("court");
        ESObject root = PrefabBuilder.instantiate(new ESObject("made_under"), source);
        if (root == null) {
            throw new IllegalStateException("the import of the court is empty");
        }
        root.setParent(null, false);
        root.setName("board");
        Map<String, String> materials = materials(stone);
        for (MeshRendererBase mesh : PieceAssets.meshes(root)) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = materials.get(slotOf(slots[i], materials));
            }
            mesh.setMaterials(slots);
        }
        BodyShapeComponent shape = root.addComponent(new BodyShapeComponent());
        shape.shapes().clear();
        StanceShape standing = shape.standing();
        standing.width = 2 * ChessCourt.RADIUS;
        standing.height = 6f;
        standing.eyeHeight = 2f;
        root.addChild(ground());
        root.addChild(lights());
        root.addComponent(new ChessTableComponent());
        Files.prefab(ChessCourt.BOARD, root);
    }

    private static String slotOf(String imported, Map<String, String> materials) {
        // the longest name first: stone2 also has stone in it
        return materials.keySet().stream()
                .filter(imported::contains)
                .max((a, b) -> Integer.compare(a.length(), b.length()))
                .orElseThrow(() -> new IllegalStateException("no material for the court's " + imported));
    }

    private static Map<String, String> materials(String stone) {
        Map<String, String> made = new HashMap<>();
        for (Side side : Side.values()) {
            String court = PieceBody.court(side);
            for (String of : List.of("stone", "stone2", "metal", "cloth", GLOW)) {
                String name = court + "_" + of;
                String colour = "court/" + name;
                boolean glows = of.equals(GLOW);
                boolean veins = side == Side.BLACK && of.equals("stone");
                made.put(name, Files.material(PieceAssets.stone(
                        "court_" + name,
                        side,
                        stone,
                        colour,
                        glows ? "court/flat_normal" : "court/" + of + "_normal",
                        "court/" + of + "_orm",
                        glows ? colour : veins ? colour + "_glow" : "court/dark")));
            }
        }
        return made;
    }

    /** What stands in one's way, and what one stands on. */
    private static ESObject ground() {
        ESObject ground = new ESObject("Ground");
        disc(ground, ChessCourt.RADIUS, ChessCourt.FLOOR);
        block(ground, 0f, 0f, ChessCourt.STAIR, 0f, ChessCourt.STEP, ChessCourt.STAIR);
        block(ground, 0f, 0f, ChessCourt.RIM, 0f, ChessCourt.TOP, ChessCourt.RIM);
        for (int s : new int[] {1, -1}) {
            for (int t : new int[] {1, -1}) {
                block(ground, s * ChessCourt.BRAZIER, t * ChessCourt.BRAZIER, 0.5f, ChessCourt.TOP, 1.6f, 0.5f);
            }
            // three steps up to a throne, its seat and its back
            for (int i = 0; i < 3; i++) {
                float deep = 1.5f - 0.25f * i;
                block(ground, 0f, s * (13.4f + 0.12f * i), 1.8f - 0.3f * i, 0f, 0.24f + 0.2f * i, deep);
            }
            block(ground, 0f, s * 13.82f, 0.74f, 0.6f, 1.2f, 0.52f);
            block(ground, 0f, s * 14.38f, 0.7f, 0.6f, 3.3f, 0.12f);
            for (Vector3f at : ChessCourt.columns(s > 0 ? Side.WHITE : Side.BLACK)) {
                block(ground, at.x, at.z, 0.6f, 0f, 5f, 0.6f);
            }
        }
        return ground;
    }

    private static void block(ESObject on, float x, float z, float halfX, float from, float to, float halfZ) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(halfX, (to - from) / 2, halfZ));
        solid.offset().set(x, (from + to) / 2, z);
        on.addComponent(solid);
    }

    private static void disc(ESObject on, float radius, float top) {
        float[] points = new float[ROUND * 2 * 3];
        for (int i = 0; i < ROUND * 2; i++) {
            double angle = 2 * Math.PI * (i % ROUND) / ROUND;
            points[3 * i] = (float) (radius * Math.cos(angle));
            points[3 * i + 1] = i < ROUND ? 0f : top;
            points[3 * i + 2] = (float) (radius * Math.sin(angle));
        }
        int[] faces = new int[(2 * (ROUND - 2) + 2 * ROUND) * 3];
        int at = 0;
        for (int i = 1; i < ROUND - 1; i++) {
            at = face(faces, at, 0, i, i + 1);
            at = face(faces, at, ROUND, ROUND + i + 1, ROUND + i);
        }
        for (int i = 0; i < ROUND; i++) {
            int next = (i + 1) % ROUND;
            at = face(faces, at, i, ROUND + i, next);
            at = face(faces, at, next, ROUND + i, ROUND + next);
        }
        on.addComponent(ColliderComponent.solid(EsShape.convex(points, faces)));
    }

    private static int face(int[] faces, int at, int a, int b, int c) {
        faces[at] = a;
        faces[at + 1] = b;
        faces[at + 2] = c;
        return at + 3;
    }

    private static ESObject lights() {
        ESObject lights = new ESObject("Lights");
        for (Side side : Side.values()) {
            // each effect lies over its own half already
            lights.addChild(playing("Motes", ":motes_" + PieceBody.court(side)));
            int s = side == Side.WHITE ? 1 : -1;
            for (Vector3f at : ChessCourt.columns(side)) {
                lights.addChild(light("Lamp", side, at.x, side == Side.WHITE ? 5.6f : 5.1f, at.z, 7f, 11f));
            }
            for (int t : new int[] {1, -1}) {
                lights.addChild(light(
                        "Brazier", side, t * ChessCourt.BRAZIER, ChessCourt.TOP + 1.6f, s * ChessCourt.BRAZIER, 9f, 11f));
            }
        }
        // the board itself by a soft light from above, or a game at night is played in the dark
        for (int s : new int[] {1, -1}) {
            LightComponent above = new LightComponent();
            above.color = s > 0 ? 0xFFDCEBFF : 0xFFFFE4C8;
            above.intensity = 7f;
            above.range = 17f;
            above.castShadows = false;
            ESObject object = new ESObject("Above");
            object.transform().localPosition(0f, 9f, s * 4.5f);
            object.addComponent(above);
            lights.addChild(object);
        }
        return lights;
    }

    private static ESObject light(String name, Side side, float x, float y, float z, float intensity, float range) {
        float[] glow = StatueLook.glow(side);
        LightComponent light = new LightComponent();
        light.color = 0xFF000000 | Math.round(glow[0] * 255) << 16 | Math.round(glow[1] * 255) << 8 | Math.round(glow[2] * 255);
        light.intensity = intensity;
        light.range = range;
        light.castShadows = false;
        ESObject object = new ESObject(name);
        object.transform().localPosition(x, y, z);
        object.addComponent(light);
        ESObject fire = playing("Fire", (name.equals("Lamp") ? ":lamp_" : ":fire_") + PieceBody.court(side));
        // the light is over the coals, the fire in them
        fire.transform().localPosition(0f, name.equals("Lamp") ? 0f : -0.55f, 0f);
        object.addChild(fire);
        return object;
    }

    /** An object on which an effect goes on all the time. */
    private static ESObject playing(String name, String fx) {
        PhotonFxPlayerComponent plays = new PhotonFxPlayerComponent();
        plays.setFx(ChessExample.NS + fx);
        plays.setPlayOnEnable(true);
        plays.setAttached(true);
        ESObject object = new ESObject(name);
        object.addComponent(plays);
        return object;
    }
}
