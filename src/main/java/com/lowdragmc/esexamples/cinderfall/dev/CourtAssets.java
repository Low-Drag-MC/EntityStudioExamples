package com.lowdragmc.esexamples.cinderfall.dev;

import com.lowdragmc.entitystudio.client.fx.PhotonFxPlayerComponent;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.gui.editor.importer.PrefabBuilder;
import com.lowdragmc.entitystudio.gui.editor.importer.SourceModel;
import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.cinderfall.CinderfallSounds;
import com.lowdragmc.esexamples.cinderfall.CourtComponent;
import java.util.List;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Puts on the arena what it does in the dragon's fight ({@link CourtComponent}): a stone under seven of the eight
 * lozenges of the floor's gilded ring (the eighth lies under the lava out of the great head's mouth), that mouth as the
 * place fire comes from, the lake's heat, and the fire round the floor while the dragon is ablaze.
 *
 * <p>The stone, {@value #SOURCE_FILE} in {@code es/sources}, is {@code tools/cinderfall/build_stone.py}'s.
 */
public final class CourtAssets {

    public static final String SOURCE_FILE = "court_stone.glb";
    private static final String SOURCE_UUID = "5d0e3f0a-6a0b-4ec5-8d56-0c1b6f6d2a47";

    /** The objects it adds to the arena, on its root. */
    public static final String COURT = "Court";

    public static final String STONES = "Stones";
    public static final String GREAT_HEAD = "Great Head";
    public static final String BLAZE = "Blaze";

    /** The lozenges' middles from the floor's, blocks, one every eighth of the way round. */
    public static final float RING = 21.125f;

    static final int LOZENGES = 8;
    /** The one under the mouth's fall, counted from +x by +z in the art's space. */
    private static final int UNDER_THE_FALL = 6;

    /** How far under the floor a stone's foot is when it is down, and as high it stands. */
    public static final float DEPTH = 5.3f;
    /** What of it stops a body reaches so far over the floor, and as far under it as the floor may be uneven. */
    static final float TALL = 5f;

    /** The mouth, in the art's space. */
    private static final Vector3f MOUTH = new Vector3f(0f, 7f, -21.4f);

    /** What the lake warms by while the dragon is ablaze, of all the heat its lava can have. */
    private static final float WARMS_BY = 0.22f;

    /** What the fire round the floor throws on it: so many lights, so far from the middle and so high. */
    static final int FIRELIGHTS = 6;

    private static final float FIRELIGHT_RING = 23f;
    private static final float FIRELIGHT_HEIGHT = 3.5f;

    private CourtAssets() {}

    /** Writes its files and puts it on {@code root}, the lake's mesh being {@code lake}. On the client thread. */
    static void build(ESObject root, ESObject lake) {
        CourtFx.build();
        SourceModel source = BladeAssets.importModel(
                SOURCE_FILE, SOURCE_UUID, AssetFolders.fileAt(ArenaAssets.NS + "/court_stone.es_source.nbt"));
        // the import turns the art half round
        ESObject court = new ESObject(COURT);
        court.transform().localRotation(new Quaternionf().rotationY((float) Math.PI));
        root.addChild(court);
        ESObject stones = new ESObject(STONES);
        court.addChild(stones);
        for (int i = 0; i < LOZENGES; i++) {
            if (i != UNDER_THE_FALL) {
                stones.addChild(stone(source, i));
            }
        }
        ESObject head = new ESObject(GREAT_HEAD);
        head.transform().setLocalPosition(new Vector3f(MOUTH), false);
        court.addChild(head);
        ESObject blaze = new ESObject(BLAZE);
        blaze.addComponent(playing(CourtFx.RIM, CourtFx.RIM_REACH, true));
        blaze.addComponent(playing(CourtFx.AIR, CourtFx.AIR_REACH, true));
        for (int i = 0; i < FIRELIGHTS; i++) {
            double round = 2 * Math.PI * i / FIRELIGHTS;
            blaze.addChild(firelight("Firelight " + (i + 1), new Vector3f(FIRELIGHT_RING * (float) Math.cos(round),
                    FIRELIGHT_HEIGHT, FIRELIGHT_RING * (float) Math.sin(round)), 11f, 26f));
        }
        court.addChild(blaze);

        CourtComponent does = new CourtComponent();
        does.setStones(stones);
        does.setDepth(DEPTH);
        does.setFireFrom(head);
        does.setHeated(lake, ArenaAssets.HEAT, WARMS_BY);
        does.setBlaze(blaze);
        root.addComponent(does);
    }

    private static ESObject stone(SourceModel source, int lozenge) {
        double round = 2 * Math.PI * lozenge / LOZENGES;
        ESObject place = new ESObject("Stone " + (lozenge + 1));
        place.transform().setLocalPosition(
                new Vector3f(RING * (float) Math.cos(round), 0f, RING * (float) Math.sin(round)), false);
        // a corner of it to the middle of the floor
        place.transform().localRotation(new Quaternionf().rotationY((float) -round));

        ESObject pillar = new ESObject(CourtComponent.PILLAR);
        pillar.transform().setLocalPosition(new Vector3f(0f, -DEPTH, 0f), false);
        if (PrefabBuilder.instantiate(pillar, source) == null) {
            throw new IllegalStateException("the import of " + SOURCE_FILE + " is empty");
        }
        float half = (TALL + 0.4f) / 2;
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(1.05f, half, 1.05f));
        solid.offset().set(0f, TALL - half, 0f);
        solid.rotationDegrees().set(0f, 45f, 0f);
        pillar.addComponent(solid);
        place.addChild(pillar);

        place.addChild(effect(CourtComponent.CALLS, CourtFx.STONE_CALLS, true));
        place.addChild(heard(effect(CourtComponent.RISES, CourtFx.STONE_RISES, false),
                CinderfallSounds.ARENA_COURT_STONE));
        place.addChild(heard(effect(CourtComponent.BREAKS, CourtFx.STONE_BREAKS, false),
                CinderfallSounds.ARENA_COURT_BREAKS));
        return place;
    }

    /** The light of a fire, without shadows: there are too many of them for that. */
    static ESObject firelight(String name, Vector3f at, float intensity, float range) {
        LightComponent light = new LightComponent();
        light.color = 0xFFFF7A2E;
        light.intensity = intensity;
        light.range = range;
        light.castShadows = false;
        ESObject object = new ESObject(name);
        object.transform().setLocalPosition(at, false);
        object.addComponent(light);
        return object;
    }

    private static ESObject effect(String name, String fx, boolean loops) {
        ESObject object = new ESObject(name);
        object.addComponent(playing(fx, CourtFx.STONE_REACH, loops));
        return object;
    }

    /** {@code object} with a sound, played once each time it is asked to be. */
    private static ESObject heard(ESObject object, String sound) {
        AudioComponent audio = ArenaAssets.sound(sound);
        audio.category = SoundSource.HOSTILE;
        audio.looping = false;
        audio.autoPlay = false;
        object.addComponent(audio);
        return object;
    }

    /** Played when it is asked to be. */
    private static PhotonFxPlayerComponent playing(String fx, AABB reach, boolean loops) {
        PhotonFxPlayerComponent player = ArenaAssets.playing(CourtFx.id(fx), reach.getCenter().toVector3f(),
                new Vector3f((float) reach.getXsize(), (float) reach.getYsize(), (float) reach.getZsize()));
        player.setPlayOnEnable(false);
        player.setLoop(loops);
        return player;
    }

    /** Every effect it plays, by its id. */
    static List<String> effects() {
        return List.of(CourtFx.STONE_CALLS, CourtFx.STONE_RISES, CourtFx.STONE_BREAKS, CourtFx.RIM, CourtFx.AIR).stream()
                .map(CourtFx::id)
                .toList();
    }
}
