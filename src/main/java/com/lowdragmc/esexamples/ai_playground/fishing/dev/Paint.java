package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph;
import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.SeaLook;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The bottle's shaders as files, and the materials on them, by the names that the parts of the models have in Blender. */
final class Paint {

    private final Map<String, String> bySlot = new HashMap<>();
    final String water = Files.material(skies(lit("water", SeaShader.water())));
    final String sky = Files.material(skies(lit("sky", SeaShader.sky())).withParam(SeaLook.MOON, picture("sea/moon")));
    final String glass = Files.material(material("glass", SeaShader.glass()));
    final String depth = Files.material(material("depth", SeaShader.depth()));
    final String beam = Files.material(material("beam", SeaShader.beam()).withParam(SeaLook.CLOUDS, picture("sea/clouds")));
    final String halo = Files.material(material("halo", SeaShader.halo()));
    final String rain = Files.material(material("rain", SeaShader.rain()));

    Paint() {
        MaterialData things = lit("things", SeaShader.things());
        for (Kind kind : Kind.values()) {
            put(model(things, "fish/" + kind.id()), kind.id());
        }
        SeaLook.OLD_ONE.forEach(name -> put(model(things, "fish/" + name), name));
        SeaLook.SETS.forEach(name -> put(model(things, "sea/" + name), name));
        MaterialData still = lit("still", SeaShader.still());
        SeaLook.PIER.forEach(name -> put(model(still, "sea/" + name).withParam(SeaLook.FALLS, picture("sea/" + name + "_falls")), name));

        MaterialData ground = lit("ground", SeaShader.ground());
        ground(ground, "sand", 0.25f);
        ground(ground, "rock", 0.20f);
        ground(ground, "cork", 0.50f);
        MaterialData tiled = lit("tiled", SeaShader.tiled()).withParam(SeaLook.LEAN, picture("sea/flat"));
        put(tiled(tiled, "plank", 0.62f, 0f).withParam(SeaLook.LEAN, picture("sea/plank_normal")), "plank");
        put(tiled(tiled, "strakes", 0.80f, 0f).withParam(SeaLook.LEAN, picture("sea/strakes_normal")), "strakes");
        put(tiled(tiled, "canvas", 0.90f, 0f), "canvas");
        put(tiled(tiled, "plaque", 0.45f, 0f), "plaque");
        put(tiled(tiled, "white", 0.95f, 0f), "felt");
        put(tiled(tiled, "white", 0.30f, 1f), "gilt");
        put(lit("weed", SeaShader.weed()), "weed");
    }

    private static MaterialData material(String name, ESShaderGraph graph) {
        return MaterialData.defaultMaterial(name).withShader(Files.graph(name, graph));
    }

    /** One of those that light under water falls on. */
    private static MaterialData lit(String name, ESShaderGraph graph) {
        return material(name, graph).withParam(SeaLook.SEA_LIGHT, picture("sea/light"));
    }

    private static MaterialData skies(MaterialData material) {
        return material.withParam(SeaLook.NIGHT, picture("sea/sky_night"))
                .withParam(SeaLook.MORNING, picture("sea/sky_dawn"))
                .withParam(SeaLook.CLOUDS, picture("sea/clouds"))
                .withParam(SeaLook.RIPPLES, picture("sea/ripples"));
    }

    private static MaterialData model(MaterialData on, String pictures) {
        return on.withParam(BuiltinShaders.BASE_COLOR, picture(pictures))
                .withParam(SeaLook.LEAN, picture(pictures + "_normal"))
                .withParam(SeaLook.STUFF, picture(pictures + "_orm"));
    }

    private void ground(MaterialData on, String name, float times) {
        put(on.withParam(BuiltinShaders.BASE_COLOR, picture("sea/" + name))
                .withParam(SeaLook.LEAN, picture("sea/" + name + "_normal"))
                .withParam(SeaLook.TIMES, MaterialValue.scalar(times)), name);
    }

    private static MaterialData tiled(MaterialData on, String picture, float rough, float metal) {
        return on.withParam(BuiltinShaders.BASE_COLOR, picture("sea/" + picture))
                .withParam(SeaLook.ROUGH, MaterialValue.scalar(rough))
                .withParam(SeaLook.METAL, MaterialValue.scalar(metal));
    }

    private void put(MaterialData material, String slot) {
        bySlot.put(slot, Files.material(new MaterialData(slot, material.shaderRef(), material.params(), material.state())));
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(TextureBinding.of(new GameTextureSource(FishingExample.id("textures/" + path + ".png"), true)));
    }

    /** Every slot of {@code root}'s meshes, by the name it was imported with. */
    ESObject dress(ESObject root) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                String own = bySlot.get(slots[i].replaceAll(".*[/\\\\]", "").replaceAll("\\..*", ""));
                if (own == null) {
                    throw new IllegalStateException("no material for " + slots[i] + " of " + root.name());
                }
                slots[i] = own;
            }
            mesh.setMaterials(slots);
        }
        return root;
    }
}
