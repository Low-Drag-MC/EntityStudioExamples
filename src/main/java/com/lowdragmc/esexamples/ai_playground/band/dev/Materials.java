package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** The stage's shaders as files, and materials on them. */
final class Materials {

    /** What the stage is made of, by the names the model has them under, each with pictures by the metre. */
    private static final List<String> STUFFS = List.of(
            "timber", "boards", "shell", "pearl", "mud", "moss", "leaf", "paint", "gloss", "cloth", "brass");

    private final String solid = Files.graph("solid", BandShader.solid());
    private final Map<String, String> stage = new HashMap<>();
    final String beam;
    final String strings;
    final String tail;
    final String night;

    Materials() {
        for (String stuff : STUFFS) {
            Map<String, MaterialValue> params = pictures("stage/" + stuff, "stage/" + stuff + "_normal", "stage/" + stuff + "_orm", "stage/dark");
            params.put(StageLook.BAKED, MaterialValue.scalar(1f));
            if (stuff.equals("pearl") || stuff.equals("shell")) {
                params.put(StageLook.PEARL, MaterialValue.scalar(stuff.equals("pearl") ? 1f : 0.18f));
            }
            stage.put(stuff, write("stage_" + stuff, solid, params));
        }
        stage.put("bulb", glowing("bulb", 0.30f, 0.62f, 1f, 0, MaterialValue.color(1f, 0.78f, 0.44f, 1f)));
        stage.put("glow", glowing("glow", 0.75f, 0.85f, 0f, 0, MaterialValue.color(0.96f, 1f, 0.62f, 1f)));
        stage.put("rib", light("rib", BandShader.rib()));
        stage.put("water", light("water", BandShader.water()));
        beam = light("beam", BandShader.beam());
        strings = light("strings", BandShader.strings());
        tail = light("tail", BandShader.tail());
        night = light("night", BandShader.night());
        for (int pair = 1; pair <= 3; pair++) {
            stage.put("beam" + pair, glowing("lamp_" + pair, 0.4f, 1.3f, 0f, pair, MaterialValue.color(1f, 1f, 1f, 1f)));
        }
    }

    /** The stage's material for a slot of the model, whose name may have a number behind it. */
    String stage(String slot) {
        return stage(slot, 1);
    }

    /** @param pair which pair of lamps a glowing mouth belongs to */
    String stage(String slot, int pair) {
        String name = slot.replaceAll(".*/", "").replaceAll("\\..*", "");
        String made = stage.get(name.equals("beam") ? "beam" + pair : name);
        if (made == null) {
            throw new IllegalStateException("no material for the stage's " + slot);
        }
        return made;
    }

    /** With pictures of its own baked upon it. */
    String baked(String name) {
        return baked(name, name, 0f);
    }

    /** @param shines how much it shows its own colours in a show, whatever light falls on it */
    String baked(String name, String as, float shines) {
        String own = name + "/" + name;
        Map<String, MaterialValue> params = pictures(own, own + "_normal", own + "_orm", own + "_glow");
        params.put(StageLook.LIT, MaterialValue.color(0.7f, 1.1f, 0f, 1f));
        params.put(StageLook.SHINES, MaterialValue.scalar(shines));
        return write(as, solid, params);
    }

    private String glowing(String name, float day, float show, float beats, int pair, MaterialValue dye) {
        Map<String, MaterialValue> params = pictures("stage/white", "stage/flat_normal", "stage/plain_orm", "stage/white");
        params.put(StageLook.LIT, MaterialValue.color(day, show, beats, 1f));
        params.put(StageLook.LAMP, MaterialValue.scalar(pair));
        params.put(StageLook.DYE, dye);
        return write("stage_" + name, solid, params);
    }

    private static String light(String name, com.lowdragmc.entitystudio.client.material.shadergraph.ESShaderGraph graph) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(StageLook.BOARD, picture("stage/board"));
        return write(name, Files.graph(name, graph), params);
    }

    private static Map<String, MaterialValue> pictures(String base, String normal, String surface, String glow) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, picture(base));
        params.put(BuiltinShaders.NORMAL, picture(normal));
        params.put(StageLook.SURFACE, picture(surface));
        params.put(BuiltinShaders.EMISSION, picture(glow));
        params.put(StageLook.BOARD, picture("stage/board"));
        return params;
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(
                TextureBinding.of(new GameTextureSource(BandExample.id("textures/" + path + ".png"), !path.endsWith("board"))));
    }

    private static String write(String name, String shader, Map<String, MaterialValue> params) {
        return Files.material(new MaterialData(name, shader, params, RenderStateOverrides.NONE));
    }

    // ---- onto a model

    static List<MeshRendererBase> meshes(ESObject root) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        root.getComponentsInChildren(MeshRendererBase.class, meshes);
        return meshes;
    }

    /** Every slot of {@code root}'s meshes, by the name it was imported with. */
    static void dress(ESObject root, UnaryOperator<String> bySlot) {
        for (MeshRendererBase mesh : meshes(root)) {
            String[] slots = mesh.materials().clone();
            for (int i = 0; i < slots.length; i++) {
                slots[i] = bySlot.apply(slots[i]);
            }
            mesh.setMaterials(slots);
        }
    }
}
