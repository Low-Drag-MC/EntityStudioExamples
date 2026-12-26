package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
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
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;

import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.LavaComponent;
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
import com.lowdragmc.kilagraph.rendertype.nodes.texture.OverlayTextureNode;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Makes the arena's files: the art's scene imported, a solid collider on everything one would stand on or bump into,
 * its lava running and its plants in the wind.
 *
 * <p>The model, {@value #SOURCE_FILE} in {@code es/sources}, is the art's {@code Cinderfall_Grand.glb}, the one with
 * the dragon's perch on the great head, without its lava falls ({@code tools/cinderfall/strip_falls.py}), the sparks that
 * hung still in its air ({@code strip_sparks.py}) and its flames ({@code strip_flames.py}): the battle floor's centre at
 * the origin, a mesh per material. The import is at its defaults, the art's own materials and all.
 *
 * <p>Colliders are what the collider generator tool makes, on its usual settings, for every mesh but the ones
 * {@link #NOT_SOLID} names, which are what one walks through: plants, banners, the leaves strewn about, flames and the
 * glowing bits. Most come out as the mesh's own triangles, as scenery that never moves can afford.
 * They are Solid and Buildable: they stop what a block stops, and blocks are placed against them. The lava lake is
 * solid, so that someone who leaves the floor lands rather than falling out of the world; it burns them there ({@link
 * LavaComponent}).
 *
 * <p>The lava falls are Photon effects ({@link LavaFx}), one where each of the art's was ({@link #FALLS}), and so are
 * the flames ({@link FlameFx}, {@link #FLAMES}) and the embers, ash and sparks in the air ({@link AmbientFx}). What the
 * arena does in the dragon's fight {@link CourtAssets} adds.
 *
 * <p>Two shader graphs replace the art's materials where something moves:
 *
 * <ul>
 *   <li>{@link #LAVA_LAKE} on the lava lake and pools ({@value #MAGMA}),
 *   <li>{@link #WIND} on the plants and leaves {@link #WINDS} names, a material a kind with how far it sways.
 * </ul>
 *
 * <p>The lake's graph reads the art's own texture for where it is hotter and draws that heat in one palette, dark crust
 * to white-hot, a few steps of it so it stays pixel art; the glowing lava lights itself and the crust is lit as rock.
 * It is worked out once a texel of the art's, so nothing moves by less than a pixel.
 */
public final class ArenaAssets {

    static final String NS = CinderfallExample.NS;
    public static final String SOURCE_FILE = "cinderfall_grand.glb";
    /** Fixed, so the import's cache folder keeps its name from one build to the next. */
    public static final String SOURCE_UUID = "8fe43ae8-d745-4b12-9417-4c89246bdda6";

    /** The material of the lava lake round the floor, the lava beyond the cliffs and the small pools. */
    public static final String MAGMA = "magma";

    /**
     * The meshes given no collider, by their material: plants, the hanging banners ({@code standard}), the leaves
     * strewn on the trees and the floor ({@code red}, {@code maroon}: cubes a fifth of a block across), flames and
     * the small glowing pieces ({@code hot}).
     */
    public static final Set<String> NOT_SOLID = Set.of(
            "ivy", "bracken", "maple", "garnet", "shrub", "moss", "standard", "red", "maroon", "fire", "hot");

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

    /**
     * A lava fall in place of one of the art's: lands at {@code x, y, z}, pours towards {@code outX, outZ}.
     */
    public record Fall(String name, LavaFx.Kind kind, float x, float y, float z, float outX, float outZ) {}

    /** The lava lake's surface. */
    private static final float LAKE = -8.99f;

    /** Where the art has its falls, in its own space. */
    public static final List<Fall> FALLS = List.of(
            new Fall("Mouth Fall", LavaFx.MOUTH, 0f, 0.05f, -21.4f, 0f, 1f),
            new Fall("Terrace Fall West", LavaFx.TERRACE, -14.6f, LAKE, -30f, 0f, 1f),
            new Fall("Terrace Fall East", LavaFx.TERRACE, 14.6f, LAKE, -30f, 0f, 1f),
            cliff(1, LavaFx.HIGH_CLIFF, 19.2f, -39.6f, 29.5f, -38.3f, 28.5f),
            cliff(2, LavaFx.LOW_CLIFF, 10f, -46.8f, 15.1f, -45.2f, 14.6f),
            cliff(3, LavaFx.LOW_CLIFF, 9.4f, -44.9f, -9.6f, -43.3f, -9.2f),
            cliff(4, LavaFx.HIGH_CLIFF, 17.1f, -40.5f, -20.5f, -39f, -19.8f),
            cliff(5, LavaFx.HIGH_CLIFF, 18f, -28.5f, -38.2f, -27.5f, -36.9f),
            cliff(6, LavaFx.LOW_CLIFF, 7.5f, 36.7f, 27.3f, 35.4f, 26.4f),
            cliff(7, LavaFx.LOW_CLIFF, 7.4f, 45.6f, 14.6f, 44f, 14.1f),
            cliff(8, LavaFx.HIGH_CLIFF, 20.4f, 46.6f, -9.9f, 45f, -9.6f),
            cliff(9, LavaFx.LOW_CLIFF, 6.4f, 42f, -21.3f, 40.5f, -20.6f),
            cliff(10, LavaFx.LOW_CLIFF, 8.9f, 27.3f, -36.6f, 26.3f, -35.3f));

    /** Off a cliff: over its lip at {@code lipX, lipY, lipZ} and into the lake at {@code x, z}. */
    private static Fall cliff(
            int number, List<LavaFx.Step> shape, float lipY, float lipX, float lipZ, float x, float z) {
        LavaFx.Kind kind = LavaFx.cliff("cliff_fall_" + number, shape, lipY - LAKE);
        return new Fall("Cliff Fall " + number, kind, x, LAKE, z, x - lipX, z - lipZ);
    }

    private ArenaAssets() {}

    /** What {@link #build} made: the prefab's graphs, the materials put on it by the art's, the colliders by mesh. */
    public record Built(
            List<String> graphs,
            Map<String, String> materials,
            Map<String, Integer> colliders,
            List<String> leftOut,
            int meshColliders) {}

    /** The object that holds what floats in the air. */
    public static final String AMBIENCE = "Ambience";

    /** The middle of each great fire: two in the bowls beside the dragon's mouth, two on the towers across from it. */
    private static final List<Vector3f> FIRES = List.of(
            new Vector3f(8.4f, 7.8f, -23.4f), new Vector3f(-8.8f, 7f, -23.4f), new Vector3f(-20.9f, 7.2f, 46.3f),
            new Vector3f(20.9f, 10.7f, 46.3f));

    /** A flame in place of a heap of the art's cubes, the middle of its foot at {@code x, y, z}. */
    public record Flame(FlameFx.Kind kind, float x, float y, float z) {}

    /** Where the art had its flames, in its own space: what {@code tools/cinderfall/strip_flames.py} printed. */
    public static final List<Flame> FLAMES = List.of(
            // the bowls beside the dragon's mouth
            new Flame(FlameFx.MIDDLE, -10.93f, 4.34f, -23.99f), new Flame(FlameFx.MIDDLE, -8.33f, 3.73f, -23.13f),
            new Flame(FlameFx.SMALL, -6.26f, 3.11f, -22.49f), new Flame(FlameFx.SMALL, 6.07f, 3.11f, -22.63f),
            new Flame(FlameFx.MIDDLE, 8.6f, 3.73f, -22.85f), new Flame(FlameFx.MIDDLE, 10.88f, 4.34f, -23.83f),
            // the braziers before the gate
            new Flame(FlameFx.SMALL, -6.44f, 2.84f, 65.72f), new Flame(FlameFx.SMALL, 6.49f, 2.84f, 65.51f),
            // on the lake
            burning(FlameFx.GREAT, -43.01f, -45.66f), burning(FlameFx.MIDDLE, -42.58f, 1.87f),
            burning(FlameFx.MIDDLE, -40.2f, -36.84f), burning(FlameFx.SMALL, -37.28f, -6.62f),
            burning(FlameFx.GREAT, -31.77f, 32.95f), burning(FlameFx.SMALL, -27.9f, 42.41f),
            burning(FlameFx.MIDDLE, -25.07f, -51.2f), burning(FlameFx.MIDDLE, -20.07f, -51.05f),
            burning(FlameFx.SMALL, -15.2f, -34.65f), burning(FlameFx.MIDDLE, 17.18f, -42.93f),
            burning(FlameFx.SMALL, 19.31f, -49.59f), burning(FlameFx.SMALL, 26.89f, 32.39f),
            burning(FlameFx.SMALL, 29.7f, 44.72f), burning(FlameFx.MIDDLE, 43.64f, 1.17f),
            burning(FlameFx.GREAT, 43.87f, 8.14f), burning(FlameFx.SMALL, 50.86f, -1.45f));

    /** The braziers of {@link #FLAMES}, heard by themselves: the bowls' are one great fire each. */
    private static final Set<Integer> BRAZIERS = Set.of(6, 7);

    /** Where the lake is heard, on its surface: round the floor, and either side of the way to it. */
    private static final List<Vector3f> LAPPING = List.of(
            new Vector3f(33f, LAKE, 0f), new Vector3f(17f, LAKE, 29f), new Vector3f(-17f, LAKE, 29f),
            new Vector3f(-33f, LAKE, 0f), new Vector3f(-17f, LAKE, -29f), new Vector3f(17f, LAKE, -29f),
            new Vector3f(20f, LAKE, 48f), new Vector3f(-20f, LAKE, 48f));

    /** The wind over all of it. */
    private static final Vector3f WIND_FROM = new Vector3f(0f, 26f, 8f);

    private static Flame burning(FlameFx.Kind kind, float x, float z) {
        return new Flame(kind, x, LAKE, z);
    }

    /** Builds every file. On the client thread. */
    public static Built build() {
        SourceModel source = BladeAssets.importModel(SOURCE_FILE, SOURCE_UUID, sourceEntry());
        ESObject root = new ESObject(CinderfallExample.ARENA.getPath());
        ESObject model = PrefabBuilder.instantiate(root, source);
        if (model == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        LavaFx.build(FALLS.stream().map(Fall::kind).distinct().toList());
        String lake = graph(LAVA_LAKE, lavaLake());
        String wind = graph(WIND, wind());
        Map<String, String> materials = new LinkedHashMap<>();
        for (ESObject part : model.childObjects()) {
            String kind = material(part);
            String made = materials.get(kind);
            if (made == null) {
                if (MAGMA.equals(kind)) {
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
        if (!materials.containsKey(MAGMA)) {
            throw new IllegalStateException(SOURCE_FILE + " has no mesh of the material " + MAGMA);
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
            if (MAGMA.equals(kind)) {
                part.addComponent(new LavaComponent());
            }
        }
        // the import turns the art half round
        ESObject falls = new ESObject("Lava Falls");
        falls.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        FALLS.forEach(fall -> falls.addChild(fall(fall)));
        root.addChild(falls);
        FlameFx.build();
        ESObject flames = new ESObject("Flames");
        flames.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        for (int i = 0; i < FLAMES.size(); i++) {
            Flame flame = FLAMES.get(i);
            ESObject burns = effect(flameName(i), flame.kind.id(), flame.kind.reach(),
                    new Vector3f(flame.x, flame.y, flame.z));
            if (BRAZIERS.contains(i)) {
                burns.addComponent(sound(CinderfallSounds.ARENA_BRAZIER_LOOP));
            }
            flames.addChild(burns);
        }
        root.addChild(flames);
        AmbientFx.build();
        ESObject ambience = new ESObject(AMBIENCE);
        ambience.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        ambience.addChild(ambient("Air", AmbientFx.AIR, new Vector3f()));
        for (int i = 0; i < FIRES.size(); i++) {
            ESObject fire = ambient("Fire Sparks " + (i + 1), AmbientFx.FIRE_SPARKS, FIRES.get(i));
            fire.addComponent(sound(CinderfallSounds.ARENA_CROWN_LOOP));
            ambience.addChild(fire);
        }
        for (int i = 0; i < LAPPING.size(); i++) {
            ambience.addChild(heardAt("Lake " + (i + 1), CinderfallSounds.ARENA_LAVA_LOOP, LAPPING.get(i)));
        }
        ambience.addChild(heardAt("Wind", CinderfallSounds.ARENA_WIND_LOOP, WIND_FROM));
        root.addChild(ambience);
        // its pictures are the lava's and the dragon's too
        DragonFx.build();
        CourtAssets.build(root, model.childObjects().stream()
                .filter(part -> MAGMA.equals(material(part)))
                .findFirst()
                .orElseThrow());
        BladeAssets.writePrefab(CinderfallExample.ARENA, root);
        return new Built(List.of(lake, wind), materials, colliders, leftOut, meshColliders);
    }

    /** The object that plays a fall: where it lands, facing the way it pours. */
    private static ESObject fall(Fall fall) {
        ESObject object = new ESObject(fall.name);
        object.transform().setLocalPosition(new Vector3f(fall.x, fall.y, fall.z), false);
        object.transform().localRotation(new Quaternionf().rotationY((float) Math.atan2(fall.outX, fall.outZ)));
        object.addComponent(playing(fall.kind.id(), fall.kind.boundsCenter(), fall.kind.boundsSize()));
        object.addComponent(sound(CinderfallSounds.ARENA_LAVAFALL_LOOP));
        return object;
    }

    private static ESObject heardAt(String name, String sound, Vector3f at) {
        ESObject object = new ESObject(name);
        object.transform().setLocalPosition(new Vector3f(at), false);
        object.addComponent(sound(sound));
        return object;
    }

    /** A sound of the place, over and over. */
    static AudioComponent sound(String sound) {
        AudioComponent audio = new AudioComponent();
        audio.sound = sound;
        audio.category = SoundSource.AMBIENT;
        return audio;
    }

    /** The object that plays the flame {@code index} of {@link #FLAMES}. */
    static String flameName(int index) {
        return "Flame " + (index + 1);
    }

    private static ESObject ambient(String name, AmbientFx.Effect effect, Vector3f at) {
        return effect(name, effect.id(), effect.reach(), at);
    }

    /** The object that plays an effect that keeps within {@code reach}, at its place in the art. */
    private static ESObject effect(String name, String fx, AABB reach, Vector3f at) {
        ESObject object = new ESObject(name);
        object.transform().setLocalPosition(at, false);
        object.addComponent(playing(fx, reach.getCenter().toVector3f(),
                new Vector3f((float) reach.getXsize(), (float) reach.getYsize(), (float) reach.getZsize())));
        return object;
    }

    static PhotonFxPlayerComponent playing(String fx, Vector3f boundsCenter, Vector3f boundsSize) {
        PhotonFxPlayerComponent player = new PhotonFxPlayerComponent();
        player.setFx(fx);
        player.setLoop(true);
        player.boundsSettings().useCustomBounds = true;
        player.boundsSettings().customCenter.set(boundsCenter);
        player.boundsSettings().customSize.set(boundsSize);
        return player;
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
        String[] slots = part.getComponent(MeshRendererBase.class).materials();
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

    static String write(MaterialData material) {
        return BladeAssets.write(
                "material/" + material.name() + ".es_material.nbt",
                MaterialResource.INSTANCE.getName(),
                MaterialCodec.write(material));
    }

    // ---- the lava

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

    static ExpressionNode.PortSpec port(String name, String type) {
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
    static final class Graph {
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

        /** What a blow colours a body with, on the output {@code color}; its alpha is how much of the body's own is left. */
        NodeModel overlay(float x, float y) {
            NodeModel channel = node(UVNode.class, x - 400, y + 120);
            ShaderGraphBuilder.option(channel, "channel", "uv1");
            // whole numbers, the squares of a texture of 16 by 16
            NodeModel at = expression(
                    List.of(port("square", "VEC2")), List.of(port("uv", "VEC2")), "uv = (square + 0.5) / 16.0;",
                    x - 200, y + 120);
            wire(at, "square", out(channel));
            NodeModel texel = node(SamplerTexture2DNode.class, x, y);
            wire(texel, "sampler", out(node(OverlayTextureNode.class, x - 200, y), "sampler"));
            wire(texel, "uv", out(at, "uv"));
            return texel;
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
