package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.camera.VanillaHands;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.Keys;
import com.lowdragmc.esexamples.ai_playground.fishing.KitComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.SeaLook;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Makes the prefabs out of the models that {@code tools/ai_playground/fishing} makes, and out of the few shapes that are the rules' own: the
 * glass, the water and the light in the air. What the code looks for in them are the names in {@link Parts}.
 */
final class FishingAssets {

    /** What is drawn first of all that one sees through is what is farthest away: water comes before lamps' light wherever these are. */
    private static final float WATER_FIRST = 500f;

    private final Paint paint = new Paint();
    private final AssetRef ball = Files.mesh("ball", Shapes.ball(20, 14));
    private final Map<String, MeshRendererBase> tackle = Files.parts("tackle", paint);

    static void build() {
        FishingAssets assets = new FishingAssets();
        for (Kind kind : Kind.values()) {
            FishAssets.build(kind, assets.paint);
        }
        FishAssets.old(assets.paint);
        Files.prefab(FishingExample.BOTTLE, assets.bottle());
        Files.prefab(Parts.BOAT, assets.boat());
        Files.prefab(Parts.ROD, assets.rod());
        assets.small();
        Files.prefab(FishingExample.KIT, kit());
        FishingFx.build();
    }

    // ---- putting things together

    private static ESObject child(ESObject on, String name) {
        ESObject object = new ESObject(name);
        on.addChild(object);
        return object;
    }

    private static ESObject child(ESObject on, String name, float x, float y, float z) {
        ESObject object = child(on, name);
        object.transform().localPosition(x, y, z);
        return object;
    }

    private static MeshRendererComponent put(ESObject on, AssetRef mesh, String... materials) {
        MeshRendererComponent renderer = on.addComponent(new MeshRendererComponent());
        renderer.setMesh(mesh);
        renderer.setMaterials(materials);
        return renderer;
    }

    /** A model's part on an object of its own. */
    private static ESObject put(ESObject on, String name, MeshRendererBase part) {
        ESObject object = child(on, name);
        put(object, part.meshRef(), part.materials().clone());
        return object;
    }

    /** All of a model that has no parts. */
    private void put(ESObject on, String model) {
        Files.parts(model, paint).forEach((name, part) -> put(on, name, part));
    }

    /** One of the pier's lanterns, whose flame is at {@code x, y, z}, and its light in the air. */
    private void lantern(ESObject on, String name, float x, float y, float z, float glow) {
        ESObject lantern = child(on, name, x, y, z);
        put(lantern, "frame", tackle.get("tackle_lantern"));
        put(lantern, "light", tackle.get("tackle_light"));
        ESObject halo = child(lantern, "halo");
        halo.transform().localScale(glow, glow, glow);
        put(halo, ball, paint.halo);
    }

    // ---- the bottle

    private ESObject bottle() {
        ESObject root = new ESObject("bottle");
        root.addComponent(new BottleComponent());
        // all that is in it stands in the places of the rules
        ESObject in = child(root, "in");
        in.transform().localPosition(Place.local(new Vector3f()));

        put(child(in, Parts.DEPTH, 0f, 2f * WATER_FIRST, 0f), Files.mesh("depth", Shapes.glass(-0.10f, true, false).up(-2f * WATER_FIRST)), paint.depth);
        put(child(in, Parts.WATER, 0f, WATER_FIRST, 0f), Files.mesh("water", Shapes.water(0.5f).up(-WATER_FIRST)), paint.water);
        put(child(in, Parts.SKY), Files.mesh("sky", Shapes.glass(-0.12f, true, false)), paint.sky);
        put(child(in, Parts.GLASS), Files.mesh("glass", Shapes.glass(Bottle.GLASS, false, true)), paint.glass);
        put(child(in, "lip"), Files.mesh("lip", Shapes.lip()), paint.glass);
        put(child(in, Parts.BEAM), Files.mesh("beam", Shapes.beam(34f, 0.10f, 2.6f)), paint.beam);
        put(child(in, Parts.RAIN), Files.mesh("rain", Shapes.rain()), paint.rain);
        put(child(in, "land"), "land");
        put(child(in, "lost"), "sunk");
        ESObject pier = child(in, "pier");
        put(pier, "deck");
        put(pier, "hut");
        put(pier, "neck");
        for (int i = 0; i < SeaLook.LANTERNS.size(); i++) {
            Vector3f at = SeaLook.LANTERNS.get(i);
            lantern(pier, "lantern_" + i, at.x, at.y, at.z, 1.7f);
        }
        walls(root);
        return root;
    }

    /** What one stands on within, and what one runs into from outside. */
    private void walls(ESObject root) {
        ESObject solid = child(root, "solid");
        float top = Bottle.DECK;
        wall(solid, 0f, top - 0.25f, (Bottle.DECK_TO - 1.6f) / 2f, Bottle.DECK_HALF, 0.25f, (Bottle.DECK_TO + 1.6f) / 2f, 0f);
        wall(solid, 0f, top - 0.25f, (Bottle.NECK_FROM - 1.6f) / 2f, 3.1f, 0.25f, (-1.6f - Bottle.NECK_FROM) / 2f, 0f);
        wall(solid, 0f, top - 0.25f, (Bottle.DECK_TO + Bottle.JETTY_TO) / 2f, Bottle.JETTY_HALF, 0.25f, (Bottle.JETTY_TO - Bottle.DECK_TO) / 2f, 0f);
        // the hut: its counter, its back, its two sides
        stands(solid, 2.24f, 3.36f, 2.80f, 5.84f, 1.05f);
        stands(solid, 3.90f, 3.36f, 4.10f, 5.84f, 3.0f);
        stands(solid, 2.80f, 3.36f, 4.10f, 3.46f, 1.05f);
        stands(solid, 2.80f, 5.74f, 4.10f, 5.84f, 1.05f);
        stands(solid, Bottle.ALBUM.x - 0.25f, Bottle.ALBUM.z - 0.35f, Bottle.ALBUM.x + 0.25f, Bottle.ALBUM.z + 0.35f, 1.0f);
        // the rail, and what stands along it
        for (int side = -1; side <= 1; side += 2) {
            wall(solid, side * 4.14f, top + 0.5f, 4.4f, 0.06f, 0.5f, 2.5f, 0f);
            wall(solid, side * 2.76f, top + 0.5f, 6.92f, 1.34f, 0.5f, 0.06f, 0f);
        }
        stands(solid, -4.05f, 2.2f, -3.26f, 3.85f, 0.75f);
        stands(solid, -4.05f, 3.92f, -3.50f, 5.48f, 0.47f);
        stands(solid, -3.85f, 5.95f, -2.70f, 6.85f, 0.60f);
        stands(solid, 3.02f, 2.12f, 3.62f, 2.72f, 0.84f);
        // the neck, from within: its lockers, its sides over them and the door
        for (int side = -1; side <= 1; side += 2) {
            wall(solid, side * 2.45f, top + 0.23f, -4.85f, 0.49f, 0.23f, 2.87f, 0f);
            wall(solid, side * 3.0f, top + 1.5f, -4.6f, 0.2f, 1.7f, 3.6f, 0f);
        }
        wall(solid, 0f, 0.6f, -8.06f, 3.2f, 3.2f, 0.2f, 0f);

        // the glass from outside, flat pieces round: none reaches in to where one walks
        int sides = 12;
        for (int i = 0; i < sides; i++) {
            float turn = 360f * (i + 0.5f) / sides;
            float half = (Bottle.RADIUS + Bottle.GLASS) * (float) Math.tan(Math.PI / sides);
            for (int k = 0; k < 4; k++) {
                float z = Bottle.SHOULDER_TO + 1f + 12f * (k + 0.5f);
                around(solid, turn, Bottle.RADIUS + Bottle.GLASS - 0.2f, z, half, 0.2f, 6f);
            }
            around(solid, turn, Bottle.NECK + Bottle.GLASS, -5f, (Bottle.NECK + Bottle.GLASS) * (float) Math.tan(Math.PI / sides), 0.2f, 3.5f);
        }
        // the bottom
        for (int x = -1; x <= 1; x += 2) {
            for (int y = -1; y <= 1; y += 2) {
                wall(solid, x * 5.5f, y * 5.5f, Bottle.END + Bottle.GLASS, 5.5f, 5.5f, 0.3f, 0f);
            }
        }
    }

    /** On the deck, from one corner to the other. */
    private static void stands(ESObject on, float x0, float z0, float x1, float z1, float high) {
        wall(on, (x0 + x1) / 2f, Bottle.DECK + high / 2f, (z0 + z1) / 2f, (x1 - x0) / 2f, high / 2f, (z1 - z0) / 2f, 0f);
    }

    /** In the places of the rules. */
    private static void wall(ESObject on, float x, float y, float z, float half, float high, float deep, float turn) {
        ColliderComponent made = on.addComponent(ColliderComponent.solid(EsShape.box(half, high, deep)));
        made.offset().set(Place.local(new Vector3f(x, y, z)));
        made.rotationDegrees().set(0f, 0f, turn);
    }

    private static void around(ESObject on, float turn, float out, float z, float half, float thick, float deep) {
        double a = Math.toRadians(turn);
        wall(on, out * (float) Math.cos(a), out * (float) Math.sin(a), z, thick, half, deep, turn);
    }

    // ---- the boat

    /** Looks along −z; its origin is where calm water would stand, in its middle. */
    private ESObject boat() {
        ESObject root = new ESObject("boat");
        Map<String, MeshRendererBase> parts = Files.parts("boat", paint);
        put(root, "hull", parts.get("boat_hull"));
        for (int i = 0; i < Voyage.PLANKS; i++) {
            put(root, Parts.PLANK + i, parts.get("boat_plank_" + i));
        }
        lantern(root, "lantern", 0f, SeaLook.LAMP_HIGH, -SeaLook.LAMP_AHEAD, 1.0f);
        for (int side = -1; side <= 1; side += 2) {
            ESObject oar = child(root, Parts.OAR + (side > 0 ? "R" : "L"), side * 0.72f, 0.52f, -0.10f);
            // the model lies along the side of −x; out there it goes down to the water
            put(oar, "wood", parts.get("boat_oar")).transform()
                    .localRotation(new Quaternionf().rotateZ((float) Math.toRadians(-10 * side)).rotateY(side > 0 ? (float) Math.PI : 0f));
        }
        return root;
    }

    // ---- the rod and what hangs from it

    /** Held at its origin, along −z; every piece ends where the next one begins. */
    private ESObject rod() {
        ESObject root = new ESObject("rod");
        ESObject on = root;
        for (int i = 0; i < Parts.ROD_PIECES; i++) {
            ESObject piece = child(on, Parts.ROD_PIECE + i, 0f, 0f, i > 0 ? -0.18f : 0f);
            put(piece, "cane", tackle.get("tackle_rod_" + i));
            on = piece;
        }
        child(on, Parts.TIP, 0f, 0f, -0.18f);
        put(root, "handle", tackle.get("tackle_handle"));
        put(root, Parts.REEL, tackle.get("tackle_reel")).transform().localPosition(0f, -0.055f, -0.02f);
        return root;
    }

    private void small() {
        single(Parts.LINE, "thread");
        single(Parts.CORK, "cork");
        single(Parts.MESSAGE, "message");
        for (LureKind kind : LureKind.values()) {
            single(Parts.lure(kind), kind.name().toLowerCase(Locale.ROOT));
        }
    }

    private void single(ResourceLocation prefab, String part) {
        ESObject root = new ESObject(part);
        put(root, "model", tackle.get("tackle_" + part));
        Files.prefab(prefab, root);
    }

    // ---- what a player wears in there

    private static ESObject kit() {
        ESObject root = new ESObject("kit");
        root.addComponent(new KitComponent());
        InputContextComponent keys = root.addComponent(new InputContextComponent());
        keys.setContextRef(Keys.CONTEXT);
        CameraComponent camera = child(root, "eyes").addComponent(new CameraComponent());
        camera.perspective = PerspectiveFilter.FIRST_PERSON;
        camera.vanillaHands = VanillaHands.NONE;
        HUDComponent hud = child(root, "hud").addComponent(new HUDComponent());
        hud.setTemplate(AssetRef.of(Parts.HUD));
        hud.setLayer(HUDLayer.ABOVE_VANILLA);
        hud.setPerspective(PerspectiveFilter.ANY);
        hud.setHiddenGuiLayers(List.of(
                "minecraft:hotbar",
                "minecraft:player_health",
                "minecraft:vehicle_health",
                "minecraft:armor_level",
                "minecraft:food_level",
                "minecraft:air_level",
                "minecraft:experience_bar",
                "minecraft:experience_level",
                "minecraft:selected_item_name",
                "minecraft:crosshair"));
        return root;
    }
}
