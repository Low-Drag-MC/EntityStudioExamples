package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.movement.layered.RootMotionMix;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetRef;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Plays a montage on the body when somebody sits in the seat on this object, and one when they get up: a car's door
 * opening and closing behind them, a saddle settling.
 *
 * <p>Played by the server, whose montages every client is sent, as anything else the server plays on a body; a client
 * playing it as well on hearing the seat change would play it twice.
 *
 * <p>Not while somebody gets in or out by the way of a seat at this door ({@link SeatWayAbility}): the way's montage
 * has the door.
 */
@ScriptClass(category = "es_riding")
public class SeatMontageComponent extends ESComponent {

    public static final String TYPE = "es_examples_vehicle:seat_montage";

    @Configurable(name = "es_examples_vehicle.seat_montage.sit", tips = "es_examples_vehicle.seat_montage.sit.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef sitMontage = AssetRef.EMPTY;

    @Configurable(name = "es_examples_vehicle.seat_montage.get_up", tips = "es_examples_vehicle.seat_montage.get_up.tips")
    @ESAssetRef(ESAssetKinds.MONTAGE_ID)
    private AssetRef getUpMontage = AssetRef.EMPTY;

    private transient Subscription taken;
    private transient Subscription left;

    @Override
    public String type() {
        return TYPE;
    }

    public AssetRef sitMontage() {
        return sitMontage;
    }

    public void setSitMontage(@Nullable AssetRef montage) {
        sitMontage = montage == null ? AssetRef.EMPTY : montage;
    }

    public AssetRef getUpMontage() {
        return getUpMontage;
    }

    public void setGetUpMontage(@Nullable AssetRef montage) {
        getUpMontage = montage == null ? AssetRef.EMPTY : montage;
    }

    @Override
    public void onEnable() {
        ESObject self = owner();
        SeatComponent seat = self == null ? null : self.getComponent(SeatComponent.class);
        if (seat == null || level() == null || level().isClientSide) {
            return;
        }
        taken = seat.onSeatTaken(change -> play(change, sitMontage, "Seat Montage (sit)"));
        left = seat.onSeatLeft(change -> play(change, getUpMontage, "Seat Montage (get up)"));
    }

    @Override
    public void onDisable() {
        if (taken != null) {
            taken.close();
            taken = null;
        }
        if (left != null) {
            left.close();
            left = null;
        }
    }

    private void play(SeatComponent.Change change, AssetRef montage, String what) {
        ESObject self = owner();
        if (montage.isEmpty() || self == null) {
            return;
        }
        if (doorOnAWay(change.body())) {
            // sat down at the end of a way in, or up at the start of a way out, or by a door somebody else's way holds
            // open: the way's montage has the door
            return;
        }
        AnimationBlueprintComponent blueprint = MontagePlays.blueprintOf(self);
        // not stopping the rest; a client taking it up stops its group, which is this door's alone
        MontagePlays.play(
                self.tree(), null, false, self.name(), blueprint, montage.ref(), 1f, 0f, null, false, 0,
                RootMotionMix.DEFAULT, what);
    }

    /** Whether a seat of {@code body} by this door (one playing the same montages) is kept for somebody's way. */
    private boolean doorOnAWay(Entity body) {
        for (SeatComponent seat : Seats.of(body)) {
            ESObject object = seat.reservedById() == SeatComponent.EMPTY ? null : seat.owner();
            SeatMontageComponent theirs = object == null ? null : object.getComponent(SeatMontageComponent.class);
            if (theirs != null
                    && theirs.sitMontage.ref().equals(sitMontage.ref())
                    && theirs.getUpMontage.ref().equals(getUpMontage.ref())) {
                return true;
            }
        }
        return false;
    }
}
