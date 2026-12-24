package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What an arena does in the fight on it, which its creature asks of it ({@link LairComponent#court}): stones sunk round
 * its floor that come up for the creature to run into, a place over it that fire can sweep it from, and how it looks
 * while the creature is ablaze. The server decides; every client moves, shows and heats the same by what it is told.
 *
 * <p>The stones are the objects under {@link #stones}, each standing where its stone comes up, with the stone itself
 * under it ({@value #PILLAR}, which is what moves) and the effects of its coming up ({@value #RISES}) and breaking
 * ({@value #BREAKS}) and the one that shows while it waits ({@value #CALLS}), any of which may be missing.
 */
public class CourtComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":court";

    public static final String PILLAR = "Pillar";
    public static final String RISES = "Rises";
    public static final String BREAKS = "Breaks";
    public static final String CALLS = "Calls";

    /** Two bits each in {@link #states}. */
    public enum Stone {
        /** Under the floor. */
        SUNK,
        /** Its top out of the floor: one of these will come up. */
        STIRRED,
        /** All the way up. */
        RAISED,
        /** Gone until the floor is as it was again ({@link #restore}). */
        BROKEN
    }

    private static final Stone[] STONES = Stone.values();
    private static final int MOST_STONES = 16;

    /** How much of a stirred stone is out of the floor, blocks. */
    private static final float PEEKS = 1.1f;
    /** Blocks a second. */
    private static final float COMES_UP = 11f;

    private static final float GOES_DOWN = 3f;
    /** Seconds the heat takes to come and to go. */
    private static final float WARMS_IN = 4f;

    @Configurable(name = "es_examples_cinderfall.court.stones", tips = "es_examples_cinderfall.court.stones.tips")
    private ESObjectRef stones = new ESObjectRef();

    @Configurable(name = "es_examples_cinderfall.court.depth", tips = "es_examples_cinderfall.court.depth.tips")
    @ConfigNumber(range = {0, 64}, wheel = 0.1)
    private float depth = 5f;

    @Configurable(name = "es_examples_cinderfall.court.fire_from", tips = "es_examples_cinderfall.court.fire_from.tips")
    private ESObjectRef fireFrom = new ESObjectRef();

    @Configurable(name = "es_examples_cinderfall.court.heated", tips = "es_examples_cinderfall.court.heated.tips")
    private ESObjectRef heated = new ESObjectRef();

    @Configurable(name = "es_examples_cinderfall.court.parameter", tips = "es_examples_cinderfall.court.parameter.tips")
    private String parameter = "Heat";

    @Configurable(name = "es_examples_cinderfall.court.heat", tips = "es_examples_cinderfall.court.heat.tips")
    @ConfigNumber(range = {-10, 10}, wheel = 0.05)
    private float heat = 0.2f;

    @Configurable(name = "es_examples_cinderfall.court.blaze", tips = "es_examples_cinderfall.court.blaze.tips")
    private ESObjectRef blaze = new ESObjectRef();

    private transient int states;
    private transient boolean ablaze;

    /** One stone's parts, and how it is here: what it was last seen as, and how high it stands over being sunk. */
    private static final class Place {
        final ESObject at;

        @Nullable
        final ESObject pillar;

        @Nullable
        Stone shown;

        float up;

        Place(ESObject at) {
            this.at = at;
            this.pillar = at.findByName(PILLAR);
        }

        @Nullable
        <T> T part(String name, Class<T> type) {
            ESObject object = at.findByName(name);
            return object == null ? null : object.getComponent(type);
        }

        void sounds(String name, float volume, float pitch) {
            AudioComponent audio = part(name, AudioComponent.class);
            if (audio != null) {
                audio.volume = volume;
                audio.pitch = pitch;
                audio.play();
            }
        }
    }

    private final transient List<Place> places = new ArrayList<>();
    private final transient List<MeshRendererBase> heatedMeshes = new ArrayList<>();
    private final transient List<FxPlayer> blazes = new ArrayList<>();
    private final transient DimmedLights lights = new DimmedLights();
    /** How far the heat has come, of 1. */
    private transient float warmth;

    private transient boolean blazing;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(CourtComponent.class)
                .varInt("stones", ESStateField.NET, court -> court.states, (court, states) -> court.states = states)
                .bool("ablaze", ESStateField.NET, court -> court.ablaze, (court, ablaze) -> court.ablaze = ablaze);
    }

    public void setStones(ESObject stones) {
        this.stones = new ESObjectRef(stones);
    }

    public void setDepth(float depth) {
        this.depth = Math.max(0f, depth);
    }

    public void setFireFrom(ESObject from) {
        fireFrom = new ESObjectRef(from);
    }

    public void setHeated(ESObject heated, String parameter, float heat) {
        this.heated = new ESObjectRef(heated);
        this.parameter = parameter;
        this.heat = heat;
    }

    public void setBlaze(ESObject blaze) {
        this.blaze = new ESObjectRef(blaze);
    }

    @Override
    public void onBeginPlay() {
        places.clear();
        heatedMeshes.clear();
        blazes.clear();
        ESObject root = owner().root();
        ESObject ring = stones.resolve(root);
        if (ring != null) {
            for (ESObject child : ring.childObjects()) {
                if (places.size() < MOST_STONES) {
                    places.add(new Place(child));
                }
            }
        }
        ESObject hot = heated.resolve(root);
        if (hot != null) {
            hot.getComponentsInChildren(MeshRendererBase.class, heatedMeshes);
        }
        ESObject burning = blaze.resolve(root);
        if (burning != null) {
            burning.getComponentsInChildren(FxPlayer.class, blazes);
        }
        lights.take(burning);
        lights.set(warmth);
        for (Place place : places) {
            put(place, 0f, true);
        }
    }

    // ---- what its creature has it do, on the server

    public int stoneCount() {
        return places.size();
    }

    public Stone stone(int index) {
        return STONES[states >> 2 * index & 3];
    }

    /** Where that stone stands: the middle of its foot, on the floor. */
    public Vec3 stoneAt(int index) {
        Vector3d at = places.get(index).at.transform().levelPosition();
        return new Vec3(at.x, at.y, at.z);
    }

    private void set(int index, Stone to) {
        int now = states & ~(3 << 2 * index) | to.ordinal() << 2 * index;
        if (now != states) {
            states = now;
            markStateDirty();
        }
    }

    /** Every stone that is left shows itself. */
    public void stir() {
        for (int i = 0; i < places.size(); i++) {
            if (stone(i) == Stone.SUNK) {
                set(i, Stone.STIRRED);
            }
        }
    }

    /** That one all the way up, and the others back down; −1 for all of them down. */
    public void raise(int index) {
        for (int i = 0; i < places.size(); i++) {
            if (stone(i) != Stone.BROKEN) {
                set(i, i == index ? Stone.RAISED : Stone.SUNK);
            }
        }
    }

    public void shatter(int index) {
        set(index, Stone.BROKEN);
    }

    /** Everything as it was before the fight. */
    public void restore() {
        for (int i = 0; i < places.size(); i++) {
            set(i, Stone.SUNK);
        }
        setAblaze(false);
    }

    public void setAblaze(boolean ablaze) {
        if (this.ablaze != ablaze) {
            this.ablaze = ablaze;
            markStateDirty();
        }
    }

    public boolean isAblaze() {
        return ablaze;
    }

    /** Where fire comes from to sweep the floor; null where there is no such place. */
    @Nullable
    public Vec3 fireFrom() {
        ESObject from = fireFrom.resolve(owner().root());
        if (from == null) {
            return null;
        }
        Vector3d at = from.transform().levelPosition();
        return new Vec3(at.x, at.y, at.z);
    }

    // ---- how it looks, on every side: the stones are walked into on each

    @Override
    public void updateTick(float deltaSeconds) {
        for (int i = 0; i < places.size(); i++) {
            Place place = places.get(i);
            Stone now = stone(i);
            if (now != place.shown) {
                shows(place, now);
                place.shown = now;
            }
            float to = switch (now) {
                case SUNK, BROKEN -> 0f;
                case STIRRED -> Math.min(PEEKS, depth);
                case RAISED -> depth;
            };
            if (place.up == to) {
                continue;
            }
            if (now == Stone.BROKEN) {
                put(place, 0f, true);
            } else {
                put(place, to > place.up
                        ? Math.min(to, place.up + COMES_UP * deltaSeconds)
                        : Math.max(to, place.up - GOES_DOWN * deltaSeconds), false);
            }
        }
        if (level() != null && level().isClientSide()) {
            glow(deltaSeconds);
        }
    }

    private void put(Place place, float up, boolean atOnce) {
        place.up = up;
        if (place.pillar != null) {
            // sunk it is out of the world: the floor under it may be thinner than it is tall
            place.pillar.setEnabled(up > 0f);
            place.pillar.transform().setLocalPosition(new Vector3f(0f, up - depth, 0f), atOnce);
        }
    }

    private static void shows(Place place, Stone now) {
        boolean calls = now == Stone.STIRRED || now == Stone.RAISED;
        FxPlayer calling = place.part(CALLS, FxPlayer.class);
        if (calling != null && calling.isPlaying() != calls) {
            if (calls) {
                calling.play();
            } else {
                calling.stop(false);
            }
        }
        if (place.shown == null) {
            // one it finds as it comes into view has been so for a while
            return;
        }
        FxPlayer happens = switch (now) {
            case RAISED -> place.part(RISES, FxPlayer.class);
            case BROKEN -> place.part(BREAKS, FxPlayer.class);
            default -> null;
        };
        if (happens != null) {
            happens.play();
        }
        switch (now) {
            // all of them at once
            case STIRRED -> place.sounds(RISES, 0.3f, 1.2f);
            case RAISED -> place.sounds(RISES, 1f, 1f);
            case SUNK -> place.sounds(RISES, place.shown == Stone.RAISED ? 0.7f : 0.2f, 0.85f);
            case BROKEN -> place.sounds(BREAKS, 1f, 1f);
        }
    }

    private void glow(float deltaSeconds) {
        float to = ablaze ? 1f : 0f;
        if (warmth != to) {
            warmth = Mth.approach(warmth, to, deltaSeconds / WARMS_IN);
            lights.set(warmth);
            for (MeshRendererBase mesh : heatedMeshes) {
                if (warmth > 0f) {
                    mesh.setScalarParameterValueOnMaterials(parameter, heat * warmth);
                } else {
                    mesh.clearMaterialParameterValue(MeshRendererBase.ALL_SLOTS, parameter, true);
                }
            }
        }
        if (blazing != ablaze) {
            blazing = ablaze;
            for (FxPlayer effect : blazes) {
                if (ablaze) {
                    effect.play();
                } else {
                    effect.stop(false);
                }
            }
        }
    }
}
