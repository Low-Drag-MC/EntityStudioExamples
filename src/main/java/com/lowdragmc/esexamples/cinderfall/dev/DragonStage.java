package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.gui.editor.resource.SequenceResource;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.MountOverrides;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssets;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.scene.SceneAnchor;
import com.lowdragmc.entitystudio.runtime.scene.SceneBackground;
import com.lowdragmc.entitystudio.runtime.scene.SceneFile;
import com.lowdragmc.entitystudio.runtime.scene.SceneLoader;
import com.lowdragmc.entitystudio.runtime.scene.SceneObjects;
import com.lowdragmc.entitystudio.runtime.scene.SceneSettings;
import com.lowdragmc.entitystudio.runtime.scene.SceneTerrain;
import com.lowdragmc.entitystudio.runtime.sequence.Sequence;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceBinding;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceCodec;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePreviewScene;
import com.lowdragmc.entitystudio.runtime.sequence.track.AnimationTrack;
import com.lowdragmc.entitystudio.runtime.sequence.track.AttachTrack;
import com.lowdragmc.entitystudio.runtime.sequence.track.TransformTrack;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.DragonEntrance;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Puts the dragon and its arena together: the scene {@link CinderfallExample#SCENE}, the arena with the dragon asleep on
 * its perch, and the sequence of its entrance ({@link DragonEntrance}).
 *
 * <p>The scene's dragon is the prefab every other is, with its lair's values changed for this ground alone. The changes
 * are kept by the ids of the prefab's parts, which are new each time it is made, so the scene is made after it, every
 * time.
 *
 * <p>Places below are the art's own unless they say otherwise: the middle of the arena's floor is zero, +Z the way the
 * dragon faces, towards the gate, +X its left. The sequence is laid out so as well, from the middle of the ground.
 */
public final class DragonStage {

    // ---- the ground, in the art's space

    /** Where it sleeps, on the great head over the floor. */
    static final Vector3f PERCH = new Vector3f(0f, 23.55f, -23.4f);
    /** On the way in, before the gate, where the scene starts whoever comes. */
    private static final float WAY_IN = 48f;

    /** The floor and its lava end some 27 out: whoever is through the gate wakes it, whoever is back out is let go. */
    private static final float WAKES_AT = 24f;

    private static final float LETS_GO_AT = 31f;
    /** What stands round the floor is 20 and more out, and its body is five across. */
    private static final float ROAMS_TO = 18f;

    private static final float HIGH = 32f;

    // ---- the scene

    /** The floor's height in it. */
    private static final int FLOOR = 64;

    private static final BoundingBox BOUNDS = new BoundingBox(-82, FLOOR - 14, -86, 81, FLOOR + 60, 85);
    private static final long DUSK = 12_600;

    /** The names of its points. */
    public static final String MIDDLE = "middle";

    private static final String ENTRY = "entry";

    // the same from one build to the next: the sequence is previewed on them
    private static final UUID MIDDLE_ID = id(MIDDLE);
    private static final UUID ENTRY_ID = id(ENTRY);
    private static final UUID ARENA_ID = id("arena");
    private static final UUID DRAGON_ID = id("dragon");

    private DragonStage() {}

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes((CinderfallExample.SCENE + "#" + name).getBytes(StandardCharsets.UTF_8));
    }

    /** From the art's space to the scene's: turned half round, as the arena's prefab is, its front north. */
    private static Vec3 place(float x, float y, float z) {
        return new Vec3(-x, FLOOR + y, -z);
    }

    /** The scene's file, of the prefabs as they are now. On the server; nothing is left in {@code level}. */
    public static void buildScene(ServerLevel level) {
        StudioEntity arena = ESEntities.STUDIO_ENTITY.get().create(level);
        StudioLivingEntity dragon = ESEntities.STUDIO_LIVING.get().create(level);
        SceneAnchor middle = ESEntities.SCENE_ANCHOR.get().create(level);
        SceneAnchor entry = ESEntities.SCENE_ANCHOR.get().create(level);
        if (arena == null || dragon == null || middle == null || entry == null) {
            throw new IllegalStateException("the scene's objects could not be made");
        }
        put(arena, ARENA_ID, place(0, 0, 0), 180f);
        arena.setPrefabRef(CinderfallExample.ARENA);
        put(dragon, DRAGON_ID, place(PERCH.x, PERCH.y, PERCH.z), 180f);
        dragon.setPrefabRef(DragonMoves.DREADMAW);
        IESEntity mounts = IESEntity.of(dragon);
        mounts.updateESMount(mounts.esMount(ESMount.BODY).withOverrides(itsGround()));
        put(middle, MIDDLE_ID, place(0, 0, 0), 180f);
        middle.setCustomName(Component.literal(MIDDLE));
        put(entry, ENTRY_ID, place(0, 0, WAY_IN), 0f);
        entry.setCustomName(Component.literal(ENTRY));

        ListTag objects = new ListTag();
        for (Entity object : List.of(arena, dragon, middle, entry)) {
            objects.add(SceneObjects.save(object));
        }
        SceneSettings settings = new SceneSettings(new SceneBackground(SceneBackground.Kind.VOID), BOUNDS, DUSK,
                Optional.of(ENTRY_ID), Optional.empty());
        if (!SceneFile.write(SceneLoader.fileFor(CinderfallExample.SCENE),
                SceneFile.compose(settings, SceneTerrain.EMPTY.write(level.registryAccess()), objects))) {
            throw new IllegalStateException("could not write the scene " + CinderfallExample.SCENE);
        }
    }

    private static void put(Entity object, UUID id, Vec3 at, float yaw) {
        object.setUUID(id);
        object.moveTo(at.x, at.y, at.z, yaw, 0f);
        object.setYBodyRot(yaw);
        object.setYHeadRot(yaw);
    }

    /** What the scene changes of the dragon's lair. */
    private static MountOverrides itsGround() {
        ESObject prefab = ESAssets.installed(false).get(ESAssetKinds.PREFAB, DragonMoves.DREADMAW.toString());
        LairComponent lair = prefab == null ? null : prefab.getComponent(LairComponent.class);
        if (lair == null) {
            throw new IllegalStateException("the prefab " + DragonMoves.DREADMAW + " has no lair to change");
        }
        LairComponent here = new LairComponent();
        here.deserialize(lair.serialize());
        // from home, whose front is −Z
        here.setCentre(new Vector3f(PERCH.x, -PERCH.y, PERCH.z));
        here.setWakeRadius(WAKES_AT);
        here.setLeashRadius(LETS_GO_AT);
        here.setRoamRadius(ROAMS_TO);
        here.setHeight(HIGH);
        here.setEntrance(DragonEntrance.SEQUENCE);
        return MountOverrides.NONE.taking(
                prefab.uuid(), lair.id(), lair.serialize(), here.serialize(), List.of(List.of()));
    }

    // ---- the entrance

    /** It sleeps on for so long first, seconds, while the view comes to it. */
    private static final float SLEEPS = 3f;

    private static final float SECONDS = SLEEPS + DragonMoveAssets.ENTRANCE_SECONDS;

    private static final float LANDS = SLEEPS + DragonMoveAssets.ENTRANCE_LANDS;
    private static final float FIRE = SLEEPS + DragonMoveAssets.ENTRANCE_REARS + 0.95f;
    private static final float FIRE_OUT = SLEEPS + DragonMoveAssets.ENTRANCE_REARS + 2.8f;

    // when each of the cameras after the first has the view from

    private static final float WAKES = 2.1f;
    private static final float LEAVES = SLEEPS + 1.7f;
    private static final float ROUNDS = SLEEPS + 2.9f;
    private static final float PASSES = SLEEPS + 4.7f;
    private static final float CLIMBS = SLEEPS + 6.6f;
    private static final float DROPS = SLEEPS + 9.45f;
    private static final float REARS = SLEEPS + 11.9f;
    private static final float BREATHES = SLEEPS + 13.5f;

    /** The cameras' picture is wide: bars above and below in most windows. */
    private static final float FILM_WIDTH = 33.46f;

    static final CameraShake THUD = CameraShake.builder()
            .duration(0.9f)
            .blend(0.01f, 0.7f)
            .frequency(16f)
            .position(0.05f, 0.16f, 0f)
            .rotation(2.2f, 0.8f, 1.2f)
            .build();

    static final CameraShake ROAR = CameraShake.builder()
            .duration(2f)
            .blend(0.15f, 0.9f)
            .frequency(12f)
            .position(0.02f, 0.03f, 0f)
            .rotation(0.5f, 0.4f, 0.4f)
            .build();

    /** Its wings going by close to the camera. */
    private static final CameraShake GUST = CameraShake.builder()
            .duration(1.1f)
            .blend(0.25f, 0.6f)
            .frequency(9f)
            .position(0.03f, 0.05f, 0f)
            .rotation(0.6f, 0.4f, 0.8f)
            .build();

    static void buildEntrance() {
        DragonMoveAssets.expect(DragonEntrance.SEQUENCE, BladeAssets.write("sequence/dreadmaw_entrance.es_sequence.nbt",
                SequenceResource.INSTANCE.getName(), SequenceCodec.write(entrance())));
    }

    private static Sequence entrance() {
        Sequence.Builder s = Sequence.builder().duration(SECONDS);
        s.role(DragonEntrance.DRAGON, DragonMoves.DREADMAW.toString(), dragon -> dragon
                .standIn(PERCH.x, PERCH.y, PERCH.z, 0f)
                .animation("", sections -> sections.section(AnimationTrack.Section
                        .montage(DragonMoves.ENTRANCE_MONTAGE, SLEEPS, DragonMoveAssets.ENTRANCE_SECONDS)
                        .withMix(new RootMotionMix(MoveMixMode.OVERRIDE_ALL, RootMotionTurn.MOVER_SETTING)))));

        // over the shoulder of whoever comes in, up to it asleep on its perch
        shot(s, "gate", 38f, DragonEntrance.DRAGON, "Chest", -3f, keys -> keys
                .at(0f, 2.2f, 2.3f, 28.6f)
                .at(WAKES, 1.6f, 2.7f, 26.4f));
        // asleep, close by; then it lifts its head and looks down at them
        shot(s, "wakes", 40f, DragonEntrance.DRAGON, "Head", 0f, keys -> keys
                .at(WAKES, 5.2f, 25.6f, -10.4f)
                .at(LEAVES, 3.6f, 26f, -9.2f));
        // off the perch and over
        shot(s, "leaves", 68f, DragonEntrance.DRAGON, "Chest", 0f, keys -> keys
                .at(LEAVES, -10f, 20f, -6f)
                .at(ROUNDS, -9f, 22f, -4f));
        // round the arena, from its floor
        shot(s, "rounds", 48f, DragonEntrance.DRAGON, "Chest", 0f, keys -> keys
                .at(ROUNDS, -5f, 1.6f, 12f)
                .at(PASSES, -4f, 1.6f, 11f));
        // low over whoever stands there
        shot(s, "passes", 74f, DragonEntrance.DRAGON, "Chest", 0f, keys -> keys
                .at(PASSES, 1f, 2.2f, 26f)
                .at(CLIMBS, 1f, 2.2f, 25.2f));
        // up again, from over the arena
        shot(s, "climbs", 58f, DragonEntrance.DRAGON, "Chest", 0f, keys -> keys
                .at(CLIMBS, 12f, 40f, 20f)
                .at(DROPS, 9f, 42f, 17f));
        // down before the camera
        shot(s, "lands", 62f, DragonEntrance.DRAGON, "Chest", 0.5f, keys -> keys
                .at(DROPS, 5f, 1.1f, 17f)
                .at(REARS, 4.4f, 1.4f, 16f));
        // it rears up
        shot(s, "rears", 62f, DragonEntrance.DRAGON, "Chest", 3f, keys -> keys
                .at(REARS, -8f, 1f, 13f)
                .at(BREATHES, -9f, 1.4f, 11f));
        // its fire over the arena, from behind them: from here the view is their own again
        shot(s, "fire", 60f, DragonEntrance.DRAGON, "Chest", 4f, keys -> keys
                .at(BREATHES, 1.4f, 2.4f, 28.4f)
                .at(SECONDS, 1.2f, 2.2f, 27.2f));
        s.cameraCut(shots -> shots
                .shot("gate", 0f, WAKES).blendIn(1f)
                .shot("wakes", WAKES, LEAVES)
                .shot("leaves", LEAVES, ROUNDS)
                .shot("rounds", ROUNDS, PASSES)
                .shot("passes", PASSES, CLIMBS)
                .shot("climbs", CLIMBS, DROPS)
                .shot("lands", DROPS, REARS)
                .shot("rears", REARS, BREATHES)
                .shot("fire", BREATHES, SECONDS).blendOut(1.2f));

        s.shake(shakes -> shakes.shake(SLEEPS + DragonMoveAssets.ENTRANCE_LEAVES, GUST)
                .shake(SLEEPS + 5.3f, GUST)
                .shake(LANDS, THUD)
                .shake(FIRE, ROAR));
        s.postEffect("vignette", keys -> keys.weight(0f, 0f)
                .weight(1f, 1f)
                .weight(SECONDS - 1.2f, 1f)
                .weight(SECONDS, 0f)
                .param("Darkness", 1.2f));
        s.light("fire_light", light -> light.transform(keys -> keys.at(0f, 0f, 15f, 5f))
                .property("light", "range", keys -> keys.key(0f, 34f))
                .property("light", "intensity", keys -> keys.key(0f, 0f)
                        .key(FIRE - 0.05f, 0f)
                        .key(FIRE + 0.3f, 14f)
                        .key(FIRE_OUT, 14f)
                        .key(FIRE_OUT + 0.6f, 0f))
                .color("light", "color", keys -> keys.key(0f, 0xFF8A3C)));
        Sequence made = s.build();
        // its editor opens it in the scene, the scene's dragon playing the dragon
        List<SequenceBinding> bindings = made.bindings().stream()
                .map(binding -> binding.name().equals(DragonEntrance.DRAGON)
                        ? new SequenceBinding(binding.id(), binding.name(), binding.kind(), binding.prefab(),
                                binding.clientOnly(), binding.keep(), binding.disabled(),
                                SequenceBinding.withSceneObject(binding.settings(), DRAGON_ID), binding.tracks())
                        : binding)
                .toList();
        return new Sequence(made.duration(), made.frameRate(), bindings, made.tracks(), made.director(),
                SequencePreviewScene.of(CinderfallExample.SCENE.toString()).onAnchor(MIDDLE_ID));
    }

    /** A camera that keeps {@code height} over the {@code part} of {@code whom} in the middle of its picture. */
    static void shot(
            Sequence.Builder s,
            String name,
            float fieldOfView,
            String whom,
            String part,
            float height,
            Consumer<TransformTrack.Builder> keys) {
        shot(s, name, fieldOfView, whom, part, height, null, keys);
    }

    /** The same, {@code along} with another binding when that is given. */
    static void shot(
            Sequence.Builder s,
            String name,
            float fieldOfView,
            String whom,
            String part,
            float height,
            @Nullable AttachTrack.Section along,
            Consumer<TransformTrack.Builder> keys) {
        s.camera(name, camera -> {
            camera.transform(moves -> {
                        keys.accept(moves);
                        moves.smooth();
                    })
                    .lookAt(whom, part, height)
                    .property("camera", "fieldOfView", values -> values.key(0f, fieldOfView))
                    .property("camera", "sensorWidth", values -> values.key(0f, FILM_WIDTH))
                    .property("camera", "constrainAspectRatio", values -> values.key(0f, 1f));
            if (along != null) {
                camera.attach(along);
            }
        });
    }
}
