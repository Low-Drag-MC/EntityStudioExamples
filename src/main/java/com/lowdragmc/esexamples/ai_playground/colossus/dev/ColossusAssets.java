package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.material.MaterialData;
import com.lowdragmc.entitystudio.core.material.MaterialValue;
import com.lowdragmc.entitystudio.core.material.TextureBinding;
import com.lowdragmc.entitystudio.core.movement.settings.CharacterMovementSettings;
import com.lowdragmc.entitystudio.core.movement.settings.FallingSettings;
import com.lowdragmc.entitystudio.gui.editor.importer.ImportSettings;
import com.lowdragmc.entitystudio.runtime.camera.CameraComponent;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.control.ControllerComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.input.PerspectiveFilter;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.HUDComponent;
import com.lowdragmc.entitystudio.runtime.prefab.HUDLayer;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.GiantModel;
import com.lowdragmc.esexamples.ai_playground.colossus.Keys;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitInput;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.GiantArm;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Ground;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Makes the prefabs out of the models that {@code tools/ai_playground/colossus} builds, dressed in the materials of their names. */
final class ColossusAssets {

    private static final ImportSettings AS_MADE = new ImportSettings(1f, true, true, false, 0f);
    /** How many cracks a mirror has, and splinters it bursts into. */
    private static final int CRACKS = 5;

    private static Materials materials;
    private static ESObject things;

    private ColossusAssets() {}

    static void build() {
        materials = new Materials();
        things = Files.instance(Files.imported("things.glb", AS_MADE), "things");
        Materials.dress(things, materials::of);
        PlayerClips.build();
        ColossusFx.build();
        Files.prefab(ColossusExample.ARENA, arena());
        Files.prefab(ColossusExample.KIT, kit());
    }

    /** One of the loose things, as it was made, under {@code on}. */
    private static ESObject put(ESObject on, String thing, String name) {
        ESObject from = things.findByName(thing);
        MeshRendererBase was = from == null ? null : from.getComponentInChildren(MeshRendererBase.class);
        if (was == null) {
            throw new IllegalStateException("nothing is made that is called " + thing);
        }
        ESObject object = child(on, name);
        MeshRendererComponent renderer = object.addComponent(new MeshRendererComponent());
        renderer.setMesh(was.meshRef());
        renderer.setMaterials(was.materials().clone());
        return object;
    }

    private static ESObject child(ESObject on, String name) {
        ESObject object = new ESObject(name);
        on.addChild(object);
        return object;
    }

    // ---- the arena ----

    private static ESObject arena() {
        ESObject root = new ESObject("arena");
        root.addComponent(new ArenaComponent());
        ESObject solid = child(root, "solid");
        solid(solid, 0f, -0.5f, 0f, Ground.RADIUS + 4f, 0.5f, Ground.RADIUS + 4f);
        for (Ground.Stone stone : Ground.STONES) {
            solid(solid, stone.x(), stone.high() / 2, stone.z(), stone.halfX(), stone.high() / 2, stone.halfZ());
        }
        for (Vector3fc lamp : ValleyLook.LAMPS) {
            solid(solid, lamp.x(), 1.1f, lamp.z(), 0.36f, 1.1f, 0.36f);
        }
        for (Ground.Hill hill : Ground.HILLS) {
            ESObject part = child(solid, "hill");
            part.transform().localPosition(hill.x(), hill.high() / 2, hill.z());
            part.transform().localRotation(new Quaternionf().rotationY(hill.turn()));
            solid(part, 0f, 0f, 0f, hill.halfX(), hill.high() / 2, hill.halfZ());
        }
        ESObject valley = Files.instance(Files.imported("valley.glb", AS_MADE), "valley");
        Materials.dress(valley, materials::of);
        root.addChild(valley);
        ESObject horizon = Files.instance(Files.imported("horizon.glb", AS_MADE), Parts.HORIZON);
        Materials.dress(horizon, materials::of);
        horizon.setEnabled(false);
        root.addChild(horizon);
        root.addChild(giant());
        put(root, "warning", Parts.SHADOW).setEnabled(false);
        put(root, "ring", Parts.RING).setEnabled(false);
        put(root, "boulder", Parts.BOULDER).setEnabled(false);
        return root;
    }

    private static ESObject giant() {
        ESObject giant = Files.instance(Files.imported(GiantModel.MODEL + ".glb", AS_MADE), Parts.GIANT);
        // the game moves the bones, not a clip
        AnimationComponent clips = giant.getComponentInChildren(AnimationComponent.class);
        if (clips != null) {
            clips.owner().removeComponent(clips);
        }
        Materials.dress(giant, slot -> materials.of(slot.endsWith("bloom") ? "tree" : slot));
        for (Body.Seal seal : Body.shipped().seals) {
            ESObject bone = giant.findByName(seal.bone());
            ESObject on = child(bone, Parts.SEAL + seal.name());
            // where the resting body has it, seen from the bone
            var into = bone.transform().localToWorld().invertAffine(new org.joml.Matrix4f());
            Vector3f at = into.transformPosition(new Vector3f(seal.at()));
            Quaternionf out = into.getNormalizedRotation(new Quaternionf())
                    .mul(new Quaternionf().rotationTo(new Vector3f(0f, 1f, 0f), new Vector3f(seal.out())));
            on.transform().localPosition(at);
            on.transform().localRotation(out);
            put(on, "mirror_rim", "rim");
            put(on, "mirror_face", Parts.GLOW);
            put(on, "mirror_shut", Parts.SHUT).setEnabled(false);
            put(on, "mirror_broken", Parts.BROKEN).setEnabled(false);
            for (int i = 0; i < CRACKS; i++) {
                put(on, "mirror_crack_" + i, Parts.CRACK + i).setEnabled(false);
            }
        }
        return giant;
    }

    private static void solid(ESObject on, float x, float y, float z, float halfX, float halfY, float halfZ) {
        ColliderComponent solid = on.addComponent(ColliderComponent.solid(EsShape.box(halfX, halfY, halfZ)));
        solid.offset().set(x, y, z);
    }

    // ---- what a player wears ----

    private static ESObject kit() {
        ESObject root = new ESObject("kit");
        root.addComponent(new KitComponent());
        ClimberMovement mover = root.addComponent(new ClimberMovement());
        CharacterMovementSettings walk = mover.settings().get(CharacterMovementSettings.TYPE);
        walk.maxSpeed = 5.6f;
        walk.acceleration = 60f;
        walk.deceleration = 50f;
        mover.settings().get(FallingSettings.TYPE).airControl = 0.35f;
        root.addComponent(new KitInput());
        root.addComponent(new ControllerComponent());
        InputContextComponent keys = root.addComponent(new InputContextComponent());
        keys.setContextRef(Keys.CONTEXT);

        GiantArm arm = child(root, Parts.ARM).addComponent(new GiantArm());
        arm.targetArmLength = 5f;
        arm.targetOffset.set(0f, 0.15f, 0f);
        arm.positionLagSpeed = 14f;
        arm.lagMaxDistance = 1.2f;
        CameraComponent camera = child(arm.owner(), "camera").addComponent(new CameraComponent());
        camera.perspective = PerspectiveFilter.THIRD_PERSON;
        camera.blendTime = 0.6f;

        HUDComponent hud = child(root, "hud").addComponent(new HUDComponent());
        hud.setTemplate(AssetRef.of(Parts.HUD.toString()));
        hud.setZOrder(10);
        hud.setLayer(HUDLayer.ABOVE_VANILLA);
        hud.setHiddenGuiLayers(List.of(
                "minecraft:hotbar", "minecraft:player_health", "minecraft:food_level", "minecraft:armor_level",
                "minecraft:experience_bar", "minecraft:experience_level", "minecraft:crosshair",
                "minecraft:selected_item_name", "minecraft:air_level"));

        put(root, "sword", Parts.SWORD).setAttachment(ESMount.BODY, "grip_r");
        return root;
    }
}
