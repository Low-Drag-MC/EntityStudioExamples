package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.montage.MontagePlayer;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * A seat's way in and out through one of its body's entries, played: what the rider plays getting in at {@link #entry}
 * and getting out to it, and the door's halves. Put beside the seat. Getting in and out by it is the rider's
 * {@link SeatWayAbility}; a rider who gets in by another entry, or has nothing that plays montages, sits down at once,
 * as everybody does in a seat without one.
 *
 * <p>The door is opened and shut by a {@link SeatDoorNotify} window on the rider's montage, each machine on its own
 * copy of the car, where the rider's hand is on it: {@link #doorOpen} as the window opens, holding the door open, and
 * {@link #doorShut} as it closes — at its end, or wherever the rider's montage stopped.
 */
@ScriptClass(category = "es_riding")
public class SeatTransitionComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:seat_transition";

    /** Getting in, or out. */
    public enum Way {
        IN,
        OUT
    }

    /** The entry the way in starts at and the way out ends at, an object of the same prefab; unset, the seat's exit. */
    @Configurable(name = "es_examples_vehicle.seat_transition.entry", tips = "es_examples_vehicle.seat_transition.entry.tips")
    private ESObjectRef entry = new ESObjectRef();

    @Configurable(name = "es_examples_vehicle.seat_transition.rider_in", tips = "es_examples_vehicle.seat_transition.rider_in.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef riderGetIn = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.seat_transition.rider_out", tips = "es_examples_vehicle.seat_transition.rider_out.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef riderGetOut = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.seat_transition.door_open", tips = "es_examples_vehicle.seat_transition.door_open.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef doorOpen = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.seat_transition.door_shut", tips = "es_examples_vehicle.seat_transition.door_shut.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef doorShut = AssetRef.EMPTY;

    /** How long the door held open takes to fade into its shutting, seconds. */
    private static final float DOOR_HANDOVER = 0.1f;

    @Override
    public String type() {
        return TYPE;
    }

    /** The running one beside {@code seat}, or null. */
    @Nullable
    public static SeatTransitionComponent of(@Nullable SeatComponent seat) {
        ESObject object = seat == null ? null : seat.owner();
        SeatTransitionComponent way = object == null ? null : object.getComponent(SeatTransitionComponent.class);
        return way != null && way.isActive() ? way : null;
    }

    // ---- what it is

    /** The seat beside it, or null. */
    @Nullable
    public SeatComponent seat() {
        ESObject self = owner();
        return self == null ? null : self.getComponent(SeatComponent.class);
    }

    /** The entry its way starts and ends at: {@link #entry}, else the seat's exit; null when neither is an entry. */
    @Nullable
    public SeatEntryComponent entryComponent() {
        ESObject self = owner();
        if (self == null) {
            return null;
        }
        ESObject object = entry.resolve(self.root());
        if (object == null) {
            SeatComponent seat = seat();
            object = seat == null ? null : seat.exitObject();
        }
        return object == null ? null : object.getComponent(SeatEntryComponent.class);
    }

    /** Whether a rider getting in by {@code by} into its seat gets in this way. */
    public boolean startsAt(@Nullable SeatEntryComponent by) {
        return by != null && by == entryComponent() && !riderGetIn.isEmpty();
    }

    public AssetRef riderMontage(Way way) {
        return way == Way.IN ? riderGetIn : riderGetOut;
    }

    /**
     * Whether {@code rider} can be played this way now: something on them plays montages, the montage is there, and
     * the body goes no faster than its entry lets anybody in.
     */
    public boolean canPlay(Entity rider, Way way) {
        AssetRef montage = riderMontage(way);
        SeatEntryComponent by = entryComponent();
        Entity body = hostEntity();
        PrefabInstance tree = tree();
        return !montage.isEmpty()
                && by != null
                && body != null
                && tree != null
                && Seats.speedOf(body) <= by.maxBodySpeed
                && ESEntityRuntime.find(rider, AnimationBlueprintComponent.class) != null
                && tree.assets().get(ESAssetKinds.MONTAGE, montage.ref()) != null;
    }

    // ---- the door, on each client's copy of the body

    /**
     * Opens the door, held open until {@link #shutDoor}: played here only, as every machine plays it for itself.
     *
     * @return the play to hand to {@link #shutDoor}, or -1 when nothing plays
     */
    public int openDoor() {
        return playDoor(doorOpen, "Seat Door (open)");
    }

    /** Shuts the door {@link #openDoor} opened: the open one fades into the shutting. */
    public void shutDoor(int opened) {
        ESObject self = owner();
        AnimationBlueprintComponent blueprint = self == null ? null : MontagePlays.blueprintOf(self);
        MontagePlayer player = blueprint == null ? null : blueprint.montages();
        if (player != null && opened > 0) {
            player.stopInstance(opened, DOOR_HANDOVER);
        }
        playDoor(doorShut, "Seat Door (shut)");
    }

    private int playDoor(AssetRef door, String what) {
        ESObject self = owner();
        if (door.isEmpty() || self == null) {
            return -1;
        }
        // not stopping the rest: one door's montage leaves the other door's playing
        return MontagePlays.play(
                        self.tree(), null, false, self.name(), MontagePlays.blueprintOf(self), door.ref(), 1f, 0f,
                        null, false, 0, RootMotionMix.DEFAULT, what)
                .instanceId();
    }

    // ---- settings

    public ESObjectRef entry() {
        return entry;
    }

    @ConfigSetter(field = "entry")
    public void setEntry(@Nullable ESObjectRef ref) {
        entry = ref == null ? new ESObjectRef() : ref;
    }

    public AssetRef riderGetIn() {
        return riderGetIn;
    }

    public void setRiderGetIn(@Nullable AssetRef montage) {
        riderGetIn = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef riderGetOut() {
        return riderGetOut;
    }

    public void setRiderGetOut(@Nullable AssetRef montage) {
        riderGetOut = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef doorOpen() {
        return doorOpen;
    }

    public void setDoorOpen(@Nullable AssetRef montage) {
        doorOpen = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef doorShut() {
        return doorShut;
    }

    public void setDoorShut(@Nullable AssetRef montage) {
        doorShut = montage == null ? AssetRef.EMPTY : montage;
    }
}
