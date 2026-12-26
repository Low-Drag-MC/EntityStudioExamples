package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Flaw;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/** Makes the goods' prefabs: each its model, its glass, and the four places it may be flawed at, none of them shown yet. */
final class GoodsAssets {

    private GoodsAssets() {}

    static void build(Materials materials) {
        String skin = materials.baked("goods", "goods");
        Map<Flaw, String> flaws = new EnumMap<>(Flaw.class);
        for (Flaw flaw : Flaw.values()) {
            flaws.put(flaw, materials.flaw(flaw.name().toLowerCase(Locale.ROOT)));
        }
        for (Good good : Good.values()) {
            String glass = switch (good) {
                case POTION -> materials.glass("glass_potion", 0.52f, 0.30f, 0.62f, 0.34f);
                case FIREFLIES -> materials.glass("glass_fireflies", 0.72f, 0.82f, 0.62f, 0.20f);
                default -> materials.glass("glass_" + good.id(), 0.80f, 0.84f, 0.80f, 0.18f);
            };
            ESObject root = Files.instance(good.id());
            Materials.dress(root, slot -> slot.contains("flaw") ? flaws.get(good.flaw()) : slot.contains("glass") ? glass : skin);
            for (int i = 0; i < Good.SPOTS; i++) {
                ESObject spot = root.findByName(ShopRoom.flaw(i));
                if (spot == null) {
                    throw new IllegalStateException(good + " has no " + ShopRoom.flaw(i));
                }
                spot.setVisible(false);
                ESObject middle = new ESObject(ShopRoom.flawMiddle(i));
                middle.transform().localPosition(middleOf(spot));
                spot.addChild(middle);
            }
            if (good == Good.FIREFLIES || good == Good.CRYSTAL) {
                root.addChild(HouseAssets.playing("Glow", good.id(), new Vector3f(0f, good == Good.CRYSTAL ? 0.27f : 0f, 0f)));
            }
            Files.prefab(ShopRoom.good(good), root);
        }
    }

    private static Vector3f middleOf(ESObject part) {
        MeshRendererComponent renderer = part.getComponent(MeshRendererComponent.class);
        float[] points = ESAssets.client().get(ESAssetKinds.COLLISION_MESH, renderer.meshRef().ref()).positions();
        Vector3f least = new Vector3f(Float.MAX_VALUE);
        Vector3f most = new Vector3f(-Float.MAX_VALUE);
        for (int i = 0; i < points.length; i += 3) {
            Vector3f point = new Vector3f(points[i], points[i + 1], points[i + 2]);
            least.min(point);
            most.max(point);
        }
        return least.add(most).mul(0.5f);
    }
}
