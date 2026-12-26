package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;

/** Makes the example's files out of the models, pictures and shapes {@code tools/ai_playground/gravity} has made. */
final class GravityAssets {

    private GravityAssets() {}

    static void build() {
        Materials materials = new Materials();
        ESObject props = Files.instance("props");
        RoomAssets.build(materials, Files.instance("room"), props);
        ThingAssets.build(materials, props);
        KitAssets.build(materials, Files.instance("guns"));
        PuppetAssets.build(materials);
        GravityFx.build();
    }
}
