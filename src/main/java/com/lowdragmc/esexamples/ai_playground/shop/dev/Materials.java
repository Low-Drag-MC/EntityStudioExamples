package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.core.material.BuiltinShaders;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.RenderStateOverrides;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.runtime.material.GameTextureSource;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopLook;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** The shop's shaders as files, and materials on them. */
final class Materials {

    private final String solid;
    private final String sheet;
    private final String glass;
    private final String water;

    Materials() {
        solid = Files.graph("solid", ShopShader.solid(false));
        sheet = Files.graph("sheet", ShopShader.solid(true));
        glass = Files.graph("glass", ShopShader.clear(false));
        water = Files.graph("water", ShopShader.clear(true));
    }

    /** Of the pictures {@code own}, {@code own_normal} and {@code own_orm}, lit by its corners' colours. */
    String house(String name) {
        Map<String, MaterialValue> params = pictures("shop/" + name, "shop/" + name + "_normal", "shop/" + name + "_orm", "shop/dark");
        params.put(ShopLook.BAKED, MaterialValue.scalar(1f));
        return write("house_" + name, solid, params);
    }

    /** What burns in the lanterns and behind the stove's bars. */
    String lamp() {
        Map<String, MaterialValue> params = pictures("shop/lamp", "shop/flat_normal", "shop/plain_orm", "shop/lamp");
        params.put(BuiltinShaders.EMISSION_COLOR, MaterialValue.color(1f, 0.74f, 0.42f, 1.0f));
        return write("house_lamp", solid, params);
    }

    /** With pictures of its own baked upon it: the owl, and the goods, that share one set. */
    String baked(String name, String folder) {
        String own = folder + "/" + folder;
        return write(name, solid, pictures(own, own + "_normal", own + "_orm", own + "_glow"));
    }

    /** What may be wrong with a good, laid upon it. */
    String flaw(String kind) {
        return write("flaw_" + kind, sheet, pictures("shop/flaw_" + kind, "shop/flat_normal", "shop/plain_orm", "shop/dark"));
    }

    /** @param tint its colour, and how thick it is */
    String glass(String name, float r, float g, float b, float a) {
        return write(name, glass, clear(r, g, b, a));
    }

    /** The house's windows: there is light behind them, and at night one sees it. */
    String pane() {
        Map<String, MaterialValue> params = clear(0.60f, 0.66f, 0.62f, 0.16f);
        params.put(ShopLook.SHINE, MaterialValue.color(1f, 0.66f, 0.30f, 0.85f));
        return write("pane", glass, params);
    }

    String water() {
        return write("water", water, clear(0.10f, 0.24f, 0.25f, 0.72f));
    }

    private static Map<String, MaterialValue> clear(float r, float g, float b, float a) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(ShopLook.TINT, MaterialValue.color(r, g, b, a));
        params.put(ShopLook.SHINE, MaterialValue.color(1f, 0.72f, 0.38f, 0f));
        params.put(ShopLook.SPLASH, MaterialValue.scalar(1f));
        return params;
    }

    private static Map<String, MaterialValue> pictures(String base, String normal, String surface, String glow) {
        Map<String, MaterialValue> params = new LinkedHashMap<>();
        params.put(BuiltinShaders.BASE_COLOR, picture(base));
        params.put(BuiltinShaders.NORMAL, picture(normal));
        params.put(ShopLook.SURFACE, picture(surface));
        params.put(BuiltinShaders.EMISSION, picture(glow));
        return params;
    }

    private static MaterialValue picture(String path) {
        return MaterialValue.texture(
                TextureBinding.of(new GameTextureSource(ShopExample.id("textures/" + path + ".png"), true)));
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
