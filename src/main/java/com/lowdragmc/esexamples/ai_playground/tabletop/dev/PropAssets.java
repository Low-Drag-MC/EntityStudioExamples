package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.Graph.port;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.runtime.body.BodyShapeComponent;
import com.lowdragmc.entitystudio.runtime.body.StanceShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.NurseryLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Layout;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Makes what does not move by itself: buildings, piles, what is thrown, marks, and the board in its room. */
final class PropAssets {

    private PropAssets() {}

    static void build(String name, Paints paints) {
        Files.prefab(PropLook.prefab(name), Files.instance(Files.imported(name), name, paints.thing(name, high(name))));
    }

    /** How high a building is; what is not built has no need of it. */
    private static float high(String name) {
        for (Side side : Side.values()) {
            for (BuildingType type : BuildingType.values()) {
                if (PropLook.of(side, type).equals(name)) {
                    return PropLook.height(type);
                }
            }
        }
        return 1f;
    }

    // ---- marks and bars

    static void marks() {
        square(PropLook.MARK, mark());
        square(PropLook.BAR, bar());
    }

    private static void square(String name, ESShaderGraph graph) {
        String material = Files.material(MaterialData.defaultMaterial(name).withShader(Files.graph(name, graph)));
        ESObject root = Files.instance(Files.imported(name), name, material);
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        meshes.forEach(mesh -> mesh.setCastShadow(false));
        Files.prefab(PropLook.prefab(name), root);
    }

    private static ESShaderGraph mark() {
        Graph g = new Graph();
        NodeModel figure = g.expression(
                List.of(port("uv", "VEC2"), port("t", "FLOAT"), port("tint", "VEC4"), port("kind", "FLOAT"), port("part", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                MARK, -200, -300);
        g.wire(figure, "uv", g.out(g.node(UVNode.class, -700, -400)));
        g.wire(figure, "t", g.out(g.node(TimeNode.class, -700, -300), "time"));
        g.wire(figure, "tint", g.own("Colour", TypeHandles.COLOR, 0xFFFFFFFF, PropLook.MARK_COLOUR, -700, -200));
        g.wire(figure, "kind", g.own("Figure", TypeHandles.FLOAT, 0f, PropLook.MARK_FIGURE, -700, -120));
        g.wire(figure, "part", g.own("Part", TypeHandles.FLOAT, 1f, PropLook.MARK_PART, -700, -40));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(figure, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(figure, "a"));
        return g.done(com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, false);
    }

    private static ESShaderGraph bar() {
        Graph g = new Graph();
        NodeModel figure = g.expression(
                List.of(port("uv", "VEC2"), port("tint", "VEC4"), port("part", "FLOAT")),
                List.of(port("color", "VEC4"), port("a", "FLOAT")),
                BAR, -200, -300);
        g.wire(figure, "uv", g.out(g.node(UVNode.class, -700, -400)));
        g.wire(figure, "tint", g.own("Colour", TypeHandles.COLOR, 0xFFFFFFFF, PropLook.BAR_COLOUR, -700, -200));
        g.wire(figure, "part", g.own("Part", TypeHandles.FLOAT, 1f, PropLook.BAR_PART, -700, -40));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(figure, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(figure, "a"));
        return g.done(com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode.TRANSLUCENT, DepthTest.LEQUAL, false, false);
    }

    /**
     * As if a child had drawn it on the floor with a piece of chalk. {@code p} is 0 in the square's middle and 1 at its edges;
     * the cases are {@link PropLook.Figure}, in its order.
     */
    private static final String MARK = """
            vec2 p = uv * 2.0 - 1.0;
            float px = max(fwidth(p.x), fwidth(p.y)) + 0.0001;
            float r = length(p);
            float turn = atan(p.x, p.y);
            float edge = max(abs(p.x), abs(p.y));
            int which = int(kind + 0.5);
            float line = 0.0;
            float fill = 0.0;
            #define BAND(d, w) (1.0 - smoothstep((w) - px, (w) + px, abs(d)))
            #define DICE(q) fract(sin(dot(q, vec2(127.1, 311.7))) * 43758.5453)
            // the floor's grain, which chalk leaves out
            vec2 fine = uv * vec2(46.0, 19.0);
            vec2 cell = floor(fine);
            vec2 in_ = fract(fine);
            float grain = mix(mix(DICE(cell), DICE(cell + vec2(1.0, 0.0)), in_.x), mix(DICE(cell + vec2(0.0, 1.0)), DICE(cell + vec2(1.0, 1.0)), in_.x), in_.y);
            float chalk = mix(smoothstep(0.12, 0.55, grain), 0.75, clamp(px * 9.0, 0.0, 1.0));
            float shaky = 0.014 * sin(turn * 3.0 + 1.0) + 0.009 * sin(turn * 7.0 + 2.0);
            if (which == 0) {
                line = 0.95 * BAND(r - 0.80, 0.075);
                fill = 0.30 * smoothstep(0.25, 0.86, r) * (1.0 - smoothstep(0.86 - px, 0.86 + px, r));
            } else if (which == 1) {
                float again = 0.014 * sin(turn * 2.0 + 4.0) + 0.012 * sin(turn * 5.0);
                line = max(BAND(r - 0.86 - shaky, 0.055), 0.8 * BAND(r - 0.90 - again, 0.030)) * chalk;
                fill = 0.10 * (1.0 - smoothstep(0.80, 0.86, r));
            } else if (which == 2) {
                float along = min(abs(p.x), abs(p.y));
                line = (BAND(edge - 0.92 - shaky, 0.030) * step(0.42, along) + 0.5 * BAND(edge - 0.92, 0.012)) * chalk;
                fill = 0.06 * step(edge, 0.92);
            } else if (which == 3) {
                float far = 0.12 + 0.76 * sqrt(part);
                line = BAND(r - far - shaky, 0.075 * (1.0 - 0.6 * part)) * (1.0 - part) * mix(1.0, chalk, 0.6);
                vec2 q = abs(p) * 3.4;
                line = max(line, (1.0 - smoothstep(0.10 - 3.4 * px, 0.10 + 3.4 * px, abs(q.x - q.y))) * step(max(q.x, q.y), 0.62) * (1.0 - part * part) * mix(1.0, chalk, 0.5));
            } else if (which == 4) {
                line = max(BAND(edge - 0.955 - 0.4 * shaky, 0.026), 0.0) * chalk;
                vec2 square = abs(fract(uv * part) - 0.5);
                float hatched = 1.0 - smoothstep(0.10, 0.16, abs(fract((p.x + p.y) * 2.4 * part * 0.5) - 0.5));
                fill = (0.12 + 0.30 * hatched * chalk + 0.22 * step(0.465, max(square.x, square.y)) * chalk) * step(edge, 0.95);
            } else if (which == 5) {
                float around = fract(turn / 6.2831853 + 1.0);
                float won = step(around, part);
                line = max(BAND(r - 0.93 - 0.5 * shaky, 0.020) * 0.45, BAND(r - 0.955, 0.028) * won) * chalk;
                fill = 0.07 * won * (1.0 - smoothstep(0.90, 0.95, r)) * smoothstep(0.3, 0.95, r);
            } else {
                float dash = smoothstep(0.30, 0.36, abs(fract(turn * 40.0 / 6.2831853 + t * 0.4) - 0.5));
                line = BAND(r - 0.985, 0.009) * dash;
            }
            #undef BAND
            #undef DICE
            line = clamp(line, 0.0, 1.0);
            color = vec4(mix(tint.rgb, vec3(1.0, 0.98, 0.94), which == 0 ? 0.0 : 0.22 * line), 1.0);
            a = clamp(max(line, fill), 0.0, 1.0) * tint.a;
            """;

    /** A strip of tin, filled from the left: its corners are round, and the light lies on it. */
    private static final String BAR = """
            vec2 fine = vec2(fwidth(uv.x), fwidth(uv.y)) + 0.0001;
            float ratio = fine.y / fine.x;
            vec2 at = (uv - 0.5) * vec2(ratio, 1.0);
            vec2 half_ = vec2(0.5 * ratio, 0.5);
            float off = length(max(abs(at) - half_ + 0.42, 0.0)) - 0.42;
            float shape = 1.0 - smoothstep(-fine.y, 0.0, off);
            float inner = 1.0 - smoothstep(-0.22 - fine.y, -0.22, off);
            float full = inner * step(uv.x, part);
            vec3 lit = tint.rgb * (0.78 + 0.45 * smoothstep(0.35, 0.75, uv.y));
            color = vec4(mix(vec3(0.045, 0.035, 0.050), lit, full), 1.0);
            a = tint.a * shape * mix(0.72, 1.0, full);
            """;

    // ---- the board

    /** The room, the field in it with what lies about, what one bumps into, and the game. */
    static void board(Paints paints) {
        ESObject root = new ESObject("board");
        BodyShapeComponent shape = root.addComponent(new BodyShapeComponent());
        shape.shapes().clear();
        StanceShape standing = shape.standing();
        standing.width = FloorPlan.WIDE;
        standing.height = 2f;
        standing.eyeHeight = 1f;

        ESObject ground = new ESObject("Ground");
        block(ground, 0f, 0f, NurseryLook.FLOOR_X, 0f, FloorPlan.TOP, NurseryLook.FLOOR_Z);
        block(ground, 0f, NurseryLook.WALL_Z - 0.42f, NurseryLook.FLOOR_X, FloorPlan.TOP, FloorPlan.TOP + NurseryLook.WALL_HIGH, 0.42f);
        block(ground, -11.1f, -1.4f, 1.3f, FloorPlan.TOP, 2.4f, 2.3f);
        block(ground, -11.2f, 3f, 0.9f, FloorPlan.TOP, 2.05f, 0.9f);
        block(ground, -10.9f, -5.4f, 1f, FloorPlan.TOP, 3.4f, 1f);
        block(ground, 11.1f, 1.9f, 1.7f, FloorPlan.TOP, 1.6f, 1.5f);
        block(ground, 10.6f, -4.7f, 0.6f, FloorPlan.TOP, 6f, 0.6f);
        block(ground, 11.2f, -2.3f, 1.3f, FloorPlan.TOP, 1.3f, 0.7f);
        root.addChild(ground);

        ESObject room = new ESObject("Room");
        lay(room, "floorboards", paints.floor(), 0f, 0f, 0f, 0f, 1f);
        lay(room, "floorboards", paints.beyond(), 0f, 0f, 0f, 0f, 1f).transform().localScale(3f, 1f, 3f);
        lay(room, "rug", paints.thing("rug", 1f), 0f, 0f, 0f, 180f, 1f);
        Map<String, String> painted = new HashMap<>();
        for (NurseryLook.Place place : NurseryLook.ROOM) {
            String material = painted.computeIfAbsent(place.what(), paints::room);
            lay(room, place.what(), material, place.x(), place.y(), place.z(), place.turn(), place.size());
        }
        track(room, paints);
        root.addChild(room);

        ESObject lying = new ESObject("Lying");
        for (Layout.Obstacle obstacle : FloorPlan.LAYOUT.obstacles()) {
            String name = obstacle.what().name().toLowerCase(Locale.ROOT);
            Vector3f at = FloorPlan.at(
                    (obstacle.column() + obstacle.what().across / 2f) * Ground.CELL, (obstacle.row() + obstacle.what().down / 2f) * Ground.CELL, 0f);
            lay(lying, name, paints.thing(name, 1f), at.x, 0f, at.z, 180f, 1f);
        }
        for (Layout.Spot camp : FloorPlan.LAYOUT.camps()) {
            Vector3f at = FloorPlan.at(camp.column() * Ground.CELL, camp.row() * Ground.CELL, 0f);
            lay(lying, "camp", paints.thing("camp", 1f), at.x, 0f, at.z, 180f, 1f);
        }
        root.addChild(lying);
        root.addComponent(new BoardComponent());
        Files.prefab(FloorPlan.BOARD, root);
    }

    /** The rails round the field. */
    private static void track(ESObject room, Paints paints) {
        String rails = paints.thing("rails", 1f);
        String bend = paints.thing("bend", 1f);
        float x = NurseryLook.TRACK_X;
        float z = NurseryLook.TRACK_Z;
        for (int s : new int[] {1, -1}) {
            straight(room, rails, new Vector3f(-x + 1, 0f, s * z), new Vector3f(x - 1, 0f, s * z), 90f);
            straight(room, rails, new Vector3f(s * x, 0f, -z + 1), new Vector3f(s * x, 0f, z - 1), 0f);
        }
        // a bend goes from its left to its back, about its middle
        lay(room, "bend", bend, -x + 1, 0f, z - 1, 0f, 1f);
        lay(room, "bend", bend, x - 1, 0f, z - 1, 90f, 1f);
        lay(room, "bend", bend, x - 1, 0f, -z + 1, 180f, 1f);
        lay(room, "bend", bend, -x + 1, 0f, -z + 1, 270f, 1f);
    }

    private static void straight(ESObject room, String material, Vector3f from, Vector3f to, float turn) {
        int count = Math.round(from.distance(to));
        float each = from.distance(to) / count;
        for (int i = 0; i < count; i++) {
            Vector3f at = new Vector3f(from).lerp(to, (i + 0.5f) / count);
            lay(room, "rails", material, at.x, 0f, at.z, turn, 1f).transform().localScale(1f, 1f, each);
        }
    }

    private static ESObject lay(ESObject under, String name, String material, float x, float y, float z, float turn, float size) {
        ESObject object = Files.instance(Files.imported(name), name, material);
        object.transform().localPosition(x, FloorPlan.TOP + y, z);
        object.transform().localRotation(new Quaternionf().rotationY((float) Math.toRadians(turn)));
        object.transform().localScale(size, size, size);
        under.addChild(object);
        return object;
    }

    private static void block(ESObject on, float x, float z, float halfX, float from, float to, float halfZ) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(halfX, (to - from) / 2, halfZ));
        solid.offset().set(x, (from + to) / 2, z);
        on.addComponent(solid);
    }
}
