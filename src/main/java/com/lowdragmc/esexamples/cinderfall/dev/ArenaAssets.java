package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.client.material.shadergraph.ShaderGraphBuilder;
import com.lowdragmc.entitystudio.core.collision.CollisionMesh;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.collision.gen.CollisionGenerator;
import com.lowdragmc.entitystudio.core.collision.gen.Fit;
import com.lowdragmc.entitystudio.core.collision.gen.TriangleSoup;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.Material;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.gui.editor.resource.AssetLookup;
import com.lowdragmc.entitystudio.gui.editor.resource.ESShaderGraphResource;
import com.lowdragmc.entitystudio.gui.editor.resource.MaterialResource;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.asset.MaterialCodec;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabLoader;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.BlendMode;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraph.Settings.DepthTest;
import com.lowdragmc.kilagraph.rendertype.RenderTypeGraphTypes;
import com.lowdragmc.kilagraph.rendertype.nodes.constant.TimeNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.ApplyFogNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fog.FogUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentAlphaDiscardBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.fragment.FragmentBaseColorBlock;
import com.lowdragmc.kilagraph.rendertype.nodes.input.NormalNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.PositionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.UVNode;
import com.lowdragmc.kilagraph.rendertype.nodes.input.VertexColorNode;
import com.lowdragmc.kilagraph.rendertype.nodes.lighting.LightUboNode;
import com.lowdragmc.kilagraph.rendertype.nodes.logic.ExpressionNode;
import com.lowdragmc.kilagraph.rendertype.nodes.texture.SamplerTexture2DNode;
import com.lowdragmc.kilagraph.rendertype.nodes.vertex.VertexModelPositionBlock;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.BlockNode;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandles;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.PortModel;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Makes the arena's files: the art's scene imported, a solid collider on everything one would stand on or bump into,
 * its lava running and its plants in the wind.
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is the art's {@code Cinderfall_Grand.glb} as it is, the
 * one with the dragon's perch on the great head: the battle floor's centre at the origin, a mesh per material. The
 * import is at its defaults, the art's own materials and all.
 *
 * <p>Colliders are what the collider generator tool makes, on its usual settings, for every mesh but the ones
 * {@link #NOT_SOLID} names, which are what one walks through: plants, banners, the leaves strewn about, flames, the
 * glowing bits and the falling lava. Most come out as the mesh's own triangles, as scenery that never moves can afford.
 * They are Solid and Buildable: they stop what a block stops, and blocks are placed against them. The lava lake is
 * solid, so that someone who leaves the floor lands rather than falling out of the world.
 *
 * <p>Three shader graphs replace the art's materials where something moves:
 *
 * <ul>
 *   <li>{@link #LAVA_FALL} on the lava falls ({@value #FLOW}),
 *   <li>{@link #LAVA_LAKE} on the lava lake and pools ({@value #MAGMA}),
 *   <li>{@link #WIND} on the plants and leaves {@link #WINDS} names, a material a kind with how far it sways.
 * </ul>
 *
 * <p>Both lava graphs read the art's own texture for where it is hotter and draw that heat in one palette, dark crust
 * to white-hot, a few steps of it so it stays pixel art; the glowing lava lights itself and the crust is lit as rock.
 * Everything but a fall's glow where it meets the lake is worked out once a texel of the art's, so nothing moves by less
 * than a pixel.
 */
public final class ArenaAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "cinderfall_grand.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "8fe43ae8-d745-4b12-9417-4c89246bdda6";

    /** The material of the lava falls, and the end of their mesh's name. */
    public static final String FLOW = "flow";
    /** The material of the lava lake round the floor, the lava beyond the cliffs and the small pools. */
    public static final String MAGMA = "magma";

    /**
     * The meshes given no collider, by their material: plants, the hanging banners ({@code standard}), the leaves
     * strewn on the trees and the floor ({@code red}, {@code maroon}: cubes a fifth of a block across), flames,
     * the small glowing pieces ({@code hot}) and the falling lava.
     */
    public static final Set<String> NOT_SOLID = Set.of(
            "ivy", "bracken", "maple", "garnet", "shrub", "moss", "standard", "red", "maroon", "fire", "hot", FLOW);

    /** The shader graph of the lava falls: the art's streaks running down in bands, surges, clots of crust, sparks. */
    public static final String LAVA_FALL = "lava_fall";
    /** The shader graph of the lava lake: carried round the arena, plates of crust riding on it with glowing seams. */
    public static final String LAVA_LAKE = "lava_lake";
    /** The shader graph of the plants: the art's cut-out texture, the vertices moved by a wind that comes in gusts. */
    public static final String WIND = "wind";

    /** Parameters of the graphs, which are also their lang keys ({@code es.material.param.<name>}). */
    public static final String SPEED = "Speed";

    public static final String CRUST = "Crust";
    public static final String HEAT = "Heat";
    public static final String SWAY = "Sway";
    public static final String ANCHOR = "Anchor";
    public static final String STILL_BELOW = "StillBelow";

    /** Texture lengths a second the falls run down: about four blocks a second down the dragon's mouth's fall. */
    static final float FALL_SPEED = 0.3f;
    /** How many of the places a clot of crust may run down the falls have one. */
    static final float FALL_CRUST = 0.22f;
    /** Blocks a second the lake is carried round the arena, forty blocks out, before it is rounded to whole turns. */
    static final float LAKE_SPEED = 0.35f;
    /** How many of the lake's plates are crust. */
    static final float LAKE_CRUST = 0.38f;

    /**
     * How a kind of plant moves in the wind: {@code sway} blocks at most; {@code anchor} how much of a card is held at
     * its foot (1 its foot does not move, 0 it moves whole, as a leaf in a canopy may); nothing below {@code stillBelow}
     * in the model moves, for the leaves that lie on the floor as well as hang in the trees.
     */
    public record Wind(float sway, float anchor, float stillBelow) {}

    /** No height below which a kind keeps still. */
    static final float ANYWHERE = -1000f;

    /**
     * The kinds that move in the wind. Grass most, shrubs less, the cards in the canopies a little and half held at the
     * foot, ivy on the walls hardly. The leaves ({@code red}, {@code maroon}) are cubes strewn both on the floor and in
     * the trees: the ones up in the trees move, whole. Moss lies flat and does not.
     */
    public static final Map<String, Wind> WINDS = Map.of(
            "bracken", new Wind(0.2f, 1f, ANYWHERE),
            "shrub", new Wind(0.11f, 1f, ANYWHERE),
            "maple", new Wind(0.1f, 0.5f, ANYWHERE),
            "garnet", new Wind(0.1f, 0.5f, ANYWHERE),
            "ivy", new Wind(0.05f, 0.3f, ANYWHERE),
            "red", new Wind(0.055f, 0f, 1.5f),
            "maroon", new Wind(0.055f, 0f, 1.5f));

    private ArenaAssets() {}

    /** What {@link #build} made: the prefab's graphs, the materials put on it by the art's, the colliders by mesh. */
    public record Built(
            List<String> graphs,
            Map<String, String> materials,
            Map<String, Integer> colliders,
            List<String> leftOut,
            int meshColliders) {}

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = BladeAssets.importModel(SOURCE_FILE, SOURCE_UUID, sourceEntry());
        ESObject root = new ESObject(CinderfallExample.ARENA.getPath());
        ESObject model = PrefabBuilder.instantiate(root, source);
        if (model == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        String fall = graph(LAVA_FALL, lavaFall());
        String lake = graph(LAVA_LAKE, lavaLake());
        String wind = graph(WIND, wind());
        Map<String, String> materials = new LinkedHashMap<>();
        for (ESObject part : model.childObjects()) {
            String kind = material(part);
            String made = materials.get(kind);
            if (made == null) {
                if (FLOW.equals(kind)) {
                    made = lava(part, LAVA_FALL, fall, FALL_SPEED, FALL_CRUST);
                } else if (MAGMA.equals(kind)) {
                    made = lava(part, LAVA_LAKE, lake, LAKE_SPEED, LAKE_CRUST);
                } else if (WINDS.containsKey(kind)) {
                    made = windy(part, kind, wind, WINDS.get(kind));
                } else {
                    continue;
                }
                materials.put(kind, made);
            }
            MeshRendererComponent renderer = part.getComponent(MeshRendererComponent.class);
            String[] slots = renderer.materials();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = made;
            }
            renderer.setMaterials(slots);
        }
        for (String kind : List.of(FLOW, MAGMA)) {
            if (!materials.containsKey(kind)) {
                throw new IllegalStateException(SOURCE_FILE + " has no mesh of the material " + kind);
            }
        }

        Map<String, Integer> colliders = new LinkedHashMap<>();
        List<String> leftOut = new ArrayList<>();
        int meshColliders = 0;
        for (ESObject part : model.childObjects()) {
            String kind = material(part);
            if (NOT_SOLID.contains(kind)) {
                leftOut.add(part.name());
                continue;
            }
            int[] made = solid(part);
            colliders.put(part.name(), made[0]);
            meshColliders += made[1];
        }
        if (!PrefabLoader.write(CinderfallExample.ARENA, root)) {
            throw new IllegalStateException("could not write the prefab " + CinderfallExample.ARENA);
        }
        return new Built(List.of(fall, lake, wind), materials, colliders, leftOut, meshColliders);
    }

    /** The library's entry for the model, in the namespace's folder. */
    public static File sourceEntry() {
        return AssetFolders.fileAt(NS + "/cinderfall_grand.es_source.nbt");
    }

    /** The material a part of the scene is drawn with, as its name says: {@code Cinderfall - <material>}. */
    public static String material(ESObject part) {
        String name = part.name();
        int dash = name.lastIndexOf(" - ");
        return dash < 0 ? name : name.substring(dash + 3);
    }

    // ---- colliders

    /**
     * Puts on {@code part} the colliders the collider generator tool makes for its mesh on its usual settings, Solid
     * and Buildable.
     *
     * @return how many, and how many of them are the mesh itself
     */
    static int[] solid(ESObject part) {
        MeshRendererComponent renderer = part.getComponent(MeshRendererComponent.class);
        if (renderer == null || renderer.meshRef().isEmpty()) {
            return new int[] {0, 0};
        }
        CollisionMesh triangles = ESAssets.client().get(ESAssetKinds.COLLISION_MESH, renderer.meshRef().ref());
        if (triangles == null) {
            throw new IllegalStateException("no triangles for " + part.name() + " (" + renderer.meshRef() + ")");
        }
        CollisionGenerator.Result result = CollisionGenerator.generate(
                TriangleSoup.of(triangles.positions(), triangles.indices()),
                new CollisionGenerator.Options(CollisionGenerator.Mode.AUTO, 0.5, false, 8, 1),
                () -> false);
        if (result.mesh()) {
            EsShape mesh = EsShape.mesh(renderer.meshRef());
            mesh.meshTwoSided = result.twoSided();
            add(part, mesh, null);
            return new int[] {1, 1};
        }
        for (Fit fit : result.fits()) {
            add(part, fit.shape(), fit);
        }
        return new int[] {result.fits().size(), 0};
    }

    private static void add(ESObject part, EsShape shape, Fit fit) {
        ColliderComponent collider = ColliderComponent.solid(shape);
        if (fit != null) {
            collider.offset().set(fit.offset());
            collider.rotationDegrees().set(fit.rotationDegrees());
        }
        collider.setBuildable(true);
        part.addComponent(collider);
    }

    // ---- materials

    /** Writes {@code graph} as {@code material/<name>}; the library reads shader graphs by their own extension. */
    static String graph(String name, ESShaderGraph graph) {
        return BladeAssets.write(
                "material/" + name + ESShaderGraphResource.INSTANCE.getFileExtension(),
                ESShaderGraphResource.INSTANCE.getName(),
                ESShaderGraphResource.INSTANCE.serializeGraph(graph));
    }

    /** The art's material on {@code part}, the first one: one with a base colour texture. */
    static MaterialData art(ESObject part) {
        String[] slots = part.getComponent(MeshRendererComponent.class).materials();
        Material imported = slots.length == 0 ? null : AssetLookup.findByRef(MaterialResource.INSTANCE, slots[0]);
        if (!(imported instanceof MaterialData art) || art.param(BuiltinShaders.BASE_COLOR) == null) {
            throw new IllegalStateException(
                    part.name() + "'s material " + (slots.length == 0 ? "" : slots[0]) + " has no base colour texture");
        }
        return art;
    }

    /** A lava material: {@code graph} on the art's texture of {@code part}. */
    static String lava(ESObject part, String name, String graph, float speed, float crust) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, art(part).param(BuiltinShaders.BASE_COLOR));
        params.put(SPEED, MaterialValue.scalar(speed));
        params.put(CRUST, MaterialValue.scalar(crust));
        params.put(HEAT, MaterialValue.scalar(0f));
        return write(new MaterialData(name, graph, params, RenderStateOverrides.NONE));
    }

    /**
     * A plant's material: {@link #WIND} on the art's texture of {@code part}, as {@code wind} says it moves. The leaf
     * cubes are closed, so they are drawn one side only, as the art's were.
     */
    static String windy(ESObject part, String kind, String graph, Wind wind) {
        MaterialData art = art(part);
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, art.param(BuiltinShaders.BASE_COLOR));
        params.put(SWAY, MaterialValue.scalar(wind.sway()));
        params.put(ANCHOR, MaterialValue.scalar(wind.anchor()));
        params.put(STILL_BELOW, MaterialValue.scalar(wind.stillBelow()));
        params.put(SPEED, MaterialValue.scalar(1f));
        // the graph draws both sides
        RenderStateOverrides state =
                art.twoSided() ? RenderStateOverrides.NONE : new RenderStateOverrides(null, false, null, null);
        return write(new MaterialData("wind_" + kind, graph, params, state));
    }

    private static String write(MaterialData material) {
        return BladeAssets.write(
                "material/" + material.name() + ".es_material.nbt",
                MaterialResource.INSTANCE.getName(),
                MaterialCodec.write(material));
    }

    // ---- the lava

    /**
     * The lava falls' graph.
     *
     * <ul>
     *   <li>The art's texture runs down the fall ({@code Speed} texture lengths a second; down the art's falls is the
     *       way the texture's v grows), each band of four texel columns at a pace of its own, so the fall streams
     *       rather than sliding down whole; a second sheet, stretched longer, runs over it nearly three times as fast;
     *   <li>surges of hotter lava run down it, and clots of crust a little slower than the lava round them, in
     *       {@code Crust} of the places one may run down;
     *   <li>where it meets the lake it glows, and now and then a spark runs down it, a texel across.
     * </ul>
     *
     * <p>When a graph's time starts over, once a Minecraft day, the pattern is a different one from the next frame on:
     * too busy a pattern to see it.
     */
    static ESShaderGraph lavaFall() {
        Graph g = new Graph();
        String body = String.join(
                "\n",
                "const float TEXELS = 64.0;",
                "vec2 cell = floor(uv * TEXELS);",
                "vec2 p = (cell + 0.5) / TEXELS;",
                "float run = t * speed;",
                // a band's pace, eased into its neighbour's
                "float band = cell.x / 4.0;",
                "float bi = floor(band);",
                "float pace = mix(" + hash("vec2(bi, 3.0)") + ", " + hash("vec2(bi + 1.0, 3.0)")
                        + ", smoothstep(0.0, 1.0, fract(band)));",
                "float a = texture(art, vec2(p.x, p.y - run * (0.8 + 0.45 * pace))).g;",
                "float b = texture(art, vec2(p.x + 0.5, p.y * 0.55 - run * 1.5)).g;",
                "float h = 0.3 + 0.75 * clamp((max(a, b * 0.95) - 0.1) / 0.75, 0.0, 1.0);",
                "float surge = 0.5 + 0.5 * sin((p.y - run * 1.2) * 12.566 + " + hash("vec2(bi, 9.0)") + " * 6.283);",
                "h += 0.18 * surge * surge * surge;",
                // a clot in some of the cells of a grid running down slower, an upright blob in the middle of its cell
                "vec2 cg = vec2(p.x * 16.0, (p.y - run * 0.7) * 5.0);",
                "vec2 ci = floor(cg);",
                "vec2 cf = fract(cg) - 0.5;",
                "float clot = step(1.0 - crust, " + hash("ci") + ") * step(length(cf * vec2(1.0, 1.4)), 0.2 + 0.12 * "
                        + hash("ci + 7.0") + ");",
                "h = mix(h, 0.2 + 0.12 * a, clot * 0.8);",
                "h += 0.12 * (1.0 - smoothstep(-8.9, -7.4, pos.y));",
                "h = max(h, step(0.996, " + hash("vec2(cell.x, floor((p.y - run * 2.2) * TEXELS))") + "));",
                "h = clamp(h + warmth, 0.0, 1.0);",
                PALETTE,
                "color = vec4(col * mix(light.rgb, vec3(1.0), smoothstep(0.2, 0.5, h)), 1.0);");
        NodeModel lava = g.expression(
                List.of(
                        port("uv", "VEC2"),
                        port("pos", "VEC3"),
                        port("t", "FLOAT"),
                        port("art", "SAMPLER2D"),
                        port("speed", "FLOAT"),
                        port("crust", "FLOAT"),
                        port("warmth", "FLOAT"),
                        port("light", "VEC4")),
                List.of(port("color", "VEC4")),
                body,
                -600,
                -300);
        g.wire(lava, "uv", g.out(g.node(UVNode.class, -1000, -420)));
        g.wire(lava, "pos", g.out(g.objectPosition(-1000, -300)));
        g.wire(lava, "t", g.out(g.node(TimeNode.class, -1000, -180), "time"));
        g.wire(lava, "art", g.var(BuiltinShaders.BASE_COLOR, RenderTypeGraphTypes.SAMPLER2D, g.sampler(true), -1000, -60));
        g.wire(lava, "speed", g.var(SPEED, TypeHandles.FLOAT, FALL_SPEED, -1000, 60));
        g.wire(lava, "crust", g.var(CRUST, TypeHandles.FLOAT, FALL_CRUST, -1000, 180));
        g.wire(lava, "warmth", g.var(HEAT, TypeHandles.FLOAT, 0f, -1000, 300));
        g.wire(lava, "light", g.out(g.light(false, -1800, 500), "light"));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(g.fogged(g.out(lava, "color"), 400, -300)));
        return g.done(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /**
     * The lava lake's graph.
     *
     * <ul>
     *   <li>The lake turns round the arena's centre, {@code Speed} blocks a second forty blocks out rounded to a whole
     *       number of turns a Minecraft day, the time a graph's time takes to start over, so it does not jump when it
     *       does: by about 0.2 blocks a second, the default twice a day, 0.42 blocks a second. A second sheet of it under
     *       the first turns half as often, rounded down, and both are bent by a slow churn, so it changes as it goes
     *       rather than turning whole. Turning, it never has to start over, so nothing fades in or out but the crust.
     *       Below a {@code Speed} of about 0.1 neither it nor the churn moves;
     *   <li>plates of crust a few blocks across ride on the first sheet, {@code Crust} of them, the seams round them
     *       glowing; each crusts over and melts again by itself, slowly;
     *   <li>the lake breathes, a patch at a time.
     * </ul>
     *
     * <p>The art's texture is laid as its own uv lays it, ten blocks to a texture, but by the position: the flow goes
     * by it.
     */
    static ESShaderGraph lavaLake() {
        Graph g = new Graph();
        String body = String.join(
                "\n",
                "const float TEXELS = 6.4;",
                DAY_SECONDS,
                "vec2 q = (floor(pos.xz * TEXELS) + 0.5) / TEXELS;",
                // the two sheets, turned back by how far each has gone round: whole turns in a day
                "float day = t / DAY;",
                "float turns = floor(speed * DAY / 40.0 / 6.2831853 + 0.5);",
                "float a1 = fract(day * turns) * 6.2831853;",
                "float a2 = fract(day * floor(turns * 0.5)) * 6.2831853;",
                "vec2 s1 = vec2(q.x * cos(a1) - q.y * sin(a1), q.x * sin(a1) + q.y * cos(a1));",
                "vec2 s2 = vec2(q.x * cos(a2) - q.y * sin(a2), q.x * sin(a2) + q.y * cos(a2)) + vec2(23.7, 41.3);",
                // the churn: a noise drifting round a circle, seven and a half times as often as the lake goes round
                "float churns = fract(day * floor(turns * 7.5 + 0.5)) * 6.2831853;",
                "vec2 drift = 0.6 * vec2(cos(churns), sin(churns));",
                noise("cx", "s1 * 0.15 + drift"),
                noise("cy", "s1 * 0.15 + vec2(7.0, 7.0) - drift"),
                "vec2 churn = (vec2(cx, cy) - 0.5) * 1.6;",
                "float g = max(texture(art, (s1 + churn) / 10.0).g, texture(art, (s2 - churn) / 10.0).g * 0.95);",
                "float h = 0.3 + 0.7 * clamp((g - 0.08) / 0.68, 0.0, 1.0);",
                // the plates: the nearest and the next nearest of points jittered in cells, and the nearest one's mark
                "vec2 v = (s1 + churn * 0.5) / 2.6;",
                "vec2 vi = floor(v);",
                "vec2 vf = fract(v);",
                "float f1 = 8.0;",
                "float f2 = 8.0;",
                "float mark = 0.0;",
                "for (int j = -1; j <= 1; j++) {",
                "  for (int i = -1; i <= 1; i++) {",
                "    vec2 o = vec2(float(i), float(j));",
                "    vec2 c = vi + o;",
                "    vec2 at = o + 0.5 + 0.8 * (vec2(" + hash("c") + ", " + hash("c + 19.1") + ") - 0.5);",
                "    float d = length(at - vf);",
                "    if (d < f1) { f2 = f1; f1 = d; mark = " + hash("c + 47.3") + "; } else if (d < f2) { f2 = d; }",
                "  }",
                "}",
                "float seam = f2 - f1;",
                // a plate crusts over and melts again by itself, slowly
                // stretched past both ends by the 0.08 a plate's crust comes and goes by, so 0 is none ever, 1 all
                "float crusted = smoothstep(0.0, 0.1, mix(-0.08, 1.18, crust) - mark"
                        + " + 0.08 * sin(day * 6.2831853 * 10.0 + mark * 40.0));",
                "h = mix(h, 0.1 + 0.18 * g, crusted * smoothstep(0.05, 0.2, seam));",
                "h = max(h, crusted * (1.0 - smoothstep(0.02, 0.11, seam)) * 0.9);",
                noise("region", "q * 0.13 + 5.0"),
                "h += 0.06 * sin(day * 6.2831853 * 248.0 + region * 18.0);",
                "h = clamp(h + warmth, 0.0, 1.0);",
                PALETTE,
                "color = vec4(col * mix(light.rgb, vec3(1.0), smoothstep(0.2, 0.5, h)), 1.0);");
        NodeModel lava = g.expression(
                List.of(
                        port("pos", "VEC3"),
                        port("t", "FLOAT"),
                        port("art", "SAMPLER2D"),
                        port("speed", "FLOAT"),
                        port("crust", "FLOAT"),
                        port("warmth", "FLOAT"),
                        port("light", "VEC4")),
                List.of(port("color", "VEC4")),
                body,
                -600,
                -300);
        g.wire(lava, "pos", g.out(g.objectPosition(-1000, -420)));
        g.wire(lava, "t", g.out(g.node(TimeNode.class, -1000, -300), "time"));
        g.wire(lava, "art", g.var(BuiltinShaders.BASE_COLOR, RenderTypeGraphTypes.SAMPLER2D, g.sampler(true), -1000, -180));
        g.wire(lava, "speed", g.var(SPEED, TypeHandles.FLOAT, LAKE_SPEED, -1000, -60));
        g.wire(lava, "crust", g.var(CRUST, TypeHandles.FLOAT, LAKE_CRUST, -1000, 60));
        g.wire(lava, "warmth", g.var(HEAT, TypeHandles.FLOAT, 0f, -1000, 180));
        g.wire(lava, "light", g.out(g.light(false, -1800, 400), "light"));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(g.fogged(g.out(lava, "color"), 400, -300)));
        return g.done(BlendMode.OPAQUE, DepthTest.LEQUAL, true, true);
    }

    /**
     * {@code DAY}: the seconds a graph's time takes to start over, a Minecraft day of the level's game time. What
     * repeats goes round a whole number of times in it, so nothing jumps when it does.
     */
    private static final String DAY_SECONDS = "const float DAY = 1200.0;";

    /**
     * Heat {@code h} (0 to 1) to the colour {@code col}, in ten steps: crust, dark red, red, orange, yellow, white-hot.
     */
    private static final String PALETTE = String.join(
            "\n",
            "float hq = floor(h * 10.0 + 0.5) / 10.0;",
            "vec3 col = mix(vec3(0.10, 0.03, 0.03), vec3(0.38, 0.06, 0.03), smoothstep(0.0, 0.25, hq));",
            "col = mix(col, vec3(0.85, 0.22, 0.04), smoothstep(0.25, 0.5, hq));",
            "col = mix(col, vec3(1.0, 0.5, 0.08), smoothstep(0.5, 0.72, hq));",
            "col = mix(col, vec3(1.0, 0.78, 0.25), smoothstep(0.72, 0.88, hq));",
            "col = mix(col, vec3(1.0, 0.95, 0.7), smoothstep(0.88, 1.0, hq));");

    // ---- the plants

    /**
     * The plants' graph: the art's cut-out texture lit as {@code es:lit} lights it, both sides, and the vertices
     * moved by the wind.
     *
     * <p>The wind blows one way across the scene, in gusts that roll across it. Each plant swings with it, harder in a
     * gust, and quivers across it, the quiver's phase going by where the vertex is, so the cards of one bush do not
     * move as one. How far a vertex moves is {@code Sway} blocks times how free it is: a card's foot is held by
     * {@code Anchor} (the art's cards have their foot at the bottom of the texture), and nothing moves below
     * {@code StillBelow} in the model. What it moves by depends only on where the vertex is, the time and its uv, so
     * the corners two faces share stay together. At a {@code Speed} of 1 each rhythm goes round a whole number of
     * times a Minecraft day, so nothing jerks when a graph's time starts over.
     */
    static ESShaderGraph wind() {
        Graph g = new Graph();
        String body = String.join(
                "\n",
                DAY_SECONDS,
                "float free = mix(1.0, 1.0 - clamp(uv.y, 0.0, 1.0), anchor);",
                "free *= free * smoothstep(stillBelow, stillBelow + 1.5, pos.y);",
                // whole turns a day: about 0.9, 2.1 and 6.3 radians a second
                "float s = t / DAY * speed * 6.2831853;",
                "float across = dot(pos.xz, vec2(0.12, 0.05));",
                "float gust = 0.5 + 0.5 * sin(s * 172.0 - across * 1.7);",
                "gust *= gust;",
                "float swing = sin(s * 401.0 - across * 2.6) * (0.3 + 0.7 * gust);",
                "float quiver = sin(s * 1203.0 + dot(pos, vec3(2.7, 1.9, 3.3))) * 0.3 * (0.4 + 0.6 * gust);",
                "vec3 push = vec3(0.92, 0.0, 0.39) * (swing + 0.35 * gust) + vec3(-0.39, 0.0, 0.92) * quiver;",
                "push.y -= 0.25 * abs(swing);",
                // push is at most 1.41 long (1.35 along the wind, 0.3 across, 0.25 down), so sway is how far at most
                "moved = pos + push * (sway / 1.41) * free;");
        NodeModel wind = g.expression(
                List.of(
                        port("pos", "VEC3"),
                        port("uv", "VEC2"),
                        port("t", "FLOAT"),
                        port("sway", "FLOAT"),
                        port("speed", "FLOAT"),
                        port("anchor", "FLOAT"),
                        port("stillBelow", "FLOAT")),
                List.of(port("moved", "VEC3")),
                body,
                400,
                -900);
        g.wire(wind, "pos", g.out(g.objectPosition(0, -1100)));
        g.wire(wind, "uv", g.out(g.node(UVNode.class, 0, -1000)));
        g.wire(wind, "t", g.out(g.node(TimeNode.class, 0, -900), "time"));
        g.wire(wind, "sway", g.var(SWAY, TypeHandles.FLOAT, 0.1f, 0, -800));
        g.wire(wind, "speed", g.var(SPEED, TypeHandles.FLOAT, 1f, 0, -700));
        g.wire(wind, "anchor", g.var(ANCHOR, TypeHandles.FLOAT, 1f, 0, -600));
        g.wire(wind, "stillBelow", g.var(STILL_BELOW, TypeHandles.FLOAT, ANYWHERE, 0, -500));
        g.moveVertices(g.out(wind, "moved"));

        NodeModel texel = g.node(SamplerTexture2DNode.class, -600, -300);
        g.wire(texel, "sampler", g.var(BuiltinShaders.BASE_COLOR, RenderTypeGraphTypes.SAMPLER2D, g.sampler(false), -1000, -300));
        g.wire(texel, "uv", g.out(g.node(UVNode.class, -1000, -180)));
        NodeModel lit = g.expression(
                List.of(port("texel", "VEC4"), port("light", "VEC4")),
                List.of(port("color", "VEC4")),
                "color = vec4(texel.rgb * light.rgb, 1.0);",
                -300,
                -300);
        g.wire(lit, "texel", g.out(texel, "color"));
        g.wire(lit, "light", g.out(g.light(true, -1800, 200), "light"));
        g.fragment(FragmentBaseColorBlock.class, "color", g.out(g.fogged(g.out(lit, "color"), 400, -300)));
        NodeModel alpha = g.expression(
                List.of(port("texel", "VEC4")), List.of(port("a", "FLOAT")), "a = texel.a;", -300, -100);
        g.wire(alpha, "texel", g.out(texel, "color"));
        g.fragment(FragmentAlphaBlock.class, "alpha", g.out(alpha, "a"));
        g.clip();
        return g.done(BlendMode.OPAQUE, DepthTest.LEQUAL, true, false);
    }

    // ---- GLSL pieces

    private static ExpressionNode.PortSpec port(String name, String type) {
        return new ExpressionNode.PortSpec(name, type);
    }

    /** A number from 0 to 1 for the point {@code at}, the same for the same point. */
    private static String hash(String at) {
        return "fract(sin(mod(dot(" + at + ", vec2(12.9898, 78.233)), 6.2831853)) * 43758.5453)";
    }

    /** Declares {@code name}: value noise, 0 to 1, at {@code at}, smooth between whole numbers. */
    private static String noise(String name, String at) {
        String p = name + "_p";
        String i = name + "_i";
        String u = name + "_u";
        return String.join(
                "\n",
                "vec2 " + p + " = " + at + ";",
                "vec2 " + i + " = floor(" + p + ");",
                "vec2 " + u + " = smoothstep(0.0, 1.0, fract(" + p + "));",
                "float " + name + " = mix(mix(" + hash(i) + ", " + hash(i + " + vec2(1.0, 0.0)") + ", " + u + ".x), mix("
                        + hash(i + " + vec2(0.0, 1.0)") + ", " + hash(i + " + vec2(1.0, 1.0)") + ", " + u + ".x), "
                        + u + ".y);");
    }

    /** {@link ShaderGraphBuilder} over one graph, the stages on the right and the nodes where they are placed. */
    private static final class Graph {
        private static final float STAGE_X = 820;

        private final ESShaderGraph graph = ShaderGraphBuilder.empty();
        /** The vertex stage's Position block, first on it as on a new graph: unwired, it moves nothing. */
        private final NodeModel position;

        Graph() {
            ShaderGraphBuilder.placeStages(graph, STAGE_X, -420, 0);
            position = ShaderGraphBuilder.block(
                    graph, ShaderGraphBuilder.vertexStage(graph), VertexModelPositionBlock.class);
        }

        NodeModel node(Class<? extends Node> type, float x, float y) {
            return ShaderGraphBuilder.node(graph, type, x, y);
        }

        PortModel var(String name, TypeHandle type, Object defaultValue, float x, float y) {
            return ShaderGraphBuilder.read(graph, ShaderGraphBuilder.exposed(graph, name, type, defaultValue), x, y);
        }

        /**
         * A texture's sampler, nearest as the art is drawn. A graph's sampler wraps as its variable's default says,
         * whatever texture a material puts in it: one moved along must {@code repeat}, or it smears its edge.
         */
        Object sampler(boolean repeat) {
            return new RenderTypeGraphTypes.Sampler2DValue(
                    "minecraft:textures/misc/white.png",
                    RenderTypeGraphTypes.SamplerMode.CUSTOM,
                    RenderTypeGraphTypes.SamplerFilter.NEAREST,
                    repeat ? RenderTypeGraphTypes.SamplerAddress.REPEAT : RenderTypeGraphTypes.SamplerAddress.CLAMP,
                    false);
        }

        void wire(NodeModel to, String input, PortModel from) {
            ShaderGraphBuilder.wire(graph, to, input, from);
        }

        PortModel out(NodeModel node) {
            return ShaderGraphBuilder.out(node, "out");
        }

        PortModel out(NodeModel node, String id) {
            return ShaderGraphBuilder.out(node, id);
        }

        /** An expression node of {@code inputs}, {@code outputs} and the GLSL {@code body} writing them. */
        NodeModel expression(
                List<ExpressionNode.PortSpec> inputs,
                List<ExpressionNode.PortSpec> outputs,
                String body,
                float x,
                float y) {
            NodeModel node = node(ExpressionNode.class, x, y);
            ShaderGraphBuilder.option(
                    node,
                    ExpressionNode.OPTION,
                    ExpressionNode.toJson(new ExpressionNode.ExpressionSpec(inputs, outputs, body)));
            return node;
        }

        NodeModel objectPosition(float x, float y) {
            NodeModel node = node(PositionNode.class, x, y);
            ShaderGraphBuilder.option(node, "space", "object");
            return node;
        }

        /**
         * The light {@code es:lit} lights a surface with, as ES's built-in graphs write it, on the output
         * {@code light}: the vertex colour and the level's light at the vertex (Vertex Color's Block mode), times
         * vanilla's two directional lights (each light's facing, times 0.6, plus 0.4 ambient, at most 1).
         * {@code bothSides}: a back face is lit as facing the other way, as {@code es:lit} lights a two-sided one.
         */
        NodeModel light(boolean bothSides, float x, float y) {
            NodeModel level = node(VertexColorNode.class, x, y - 120);
            ShaderGraphBuilder.option(level, "mode", VertexColorNode.MODE_BLOCK);
            NodeModel lights = node(LightUboNode.class, x, y);
            NodeModel normal = node(NormalNode.class, x, y + 240);
            NodeModel light = expression(
                    List.of(port("level", "VEC4"), port("normal", "VEC3"), port("l0", "VEC3"), port("l1", "VEC3")),
                    List.of(port("light", "VEC4")),
                    String.join(
                            "\n",
                            bothSides ? "vec3 n = gl_FrontFacing ? normal : -normal;" : "vec3 n = normal;",
                            "light = level * clamp(0.6 * (max(dot(l0, n), 0.0) + max(dot(l1, n), 0.0)) + 0.4, 0.0, 1.0);"),
                    x + 400,
                    y);
            wire(light, "level", out(level));
            wire(light, "normal", out(normal));
            wire(light, "l0", out(lights, "Light0_Direction"));
            wire(light, "l1", out(lights, "Light1_Direction"));
            return light;
        }

        /** {@code color} in the level's fog. */
        NodeModel fogged(PortModel color, float x, float y) {
            NodeModel fog = node(FogUboNode.class, x - 200, y + 180);
            NodeModel fogged = node(ApplyFogNode.class, x, y);
            wire(fogged, "inColor", color);
            wire(fogged, "environmentalStart", out(fog, "FogEnvironmentalStart"));
            wire(fogged, "environmentalEnd", out(fog, "FogEnvironmentalEnd"));
            wire(fogged, "renderDistanceStart", out(fog, "FogRenderDistanceStart"));
            wire(fogged, "renderDistanceEnd", out(fog, "FogRenderDistanceEnd"));
            wire(fogged, "fogColor", out(fog, "FogColor"));
            return fogged;
        }

        /** Where the vertex is drawn, in object space. */
        void moveVertices(PortModel to) {
            wire(position, "position", to);
        }

        void fragment(Class<? extends BlockNode> block, String input, PortModel from) {
            wire(ShaderGraphBuilder.block(graph, ShaderGraphBuilder.fragmentStage(graph), block), input, from);
        }

        /** What is drawn below half alpha is discarded: a graph's blend cannot be Cutout. */
        void clip() {
            NodeModel block = ShaderGraphBuilder.block(
                    graph, ShaderGraphBuilder.fragmentStage(graph), FragmentAlphaDiscardBlock.class);
            ShaderGraphBuilder.constant(block, "cutoff", 0.5f);
        }

        ESShaderGraph done(BlendMode blend, DepthTest depthTest, boolean depthWrite, boolean cull) {
            graph.setSettings(ShaderGraphBuilder.settings(blend, depthTest, depthWrite, cull));
            return graph;
        }
    }
}
