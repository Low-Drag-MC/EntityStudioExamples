package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.script.ScriptPin;
import com.lowdragmc.entitystudio.core.script.ScriptSide;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Getting in and out of a body with seats, from Java and from scripts.
 *
 * <p>Riding is vanilla's: getting on and off are {@code startRiding} and {@code stopRiding}, so a vanilla boat and a
 * body with seats are got into the same way, and a command or another mod that puts a player on the body works too.
 * These add which seat.
 */
@ScriptClass(category = "es_riding")
public final class SeatLibrary {

    private SeatLibrary() {}

    /**
     * Puts {@code rider} on {@code body}, in {@code seat} when one is given (a seat of that body), else in the driver's
     * seat if free, else in the first free one. The server's call; on a client it does nothing.
     *
     * <p>A free seat is all it asks: not vanilla's rule as well, which keeps whoever got off anything off for three
     * seconds and anybody sneaking off altogether.
     *
     * @param rider who gets in; unwired, this script's own body
     * @param body  what they get in
     * @param seat  which seat, or nothing for the first free one, the driver's first
     * @return whether they are in it now
     */
    @ScriptCallable(
            side = ScriptSide.AUTHORITY_ONLY,
            keywords = {"ride", "enter", "vehicle", "sit"})
    public static boolean getIn(
            @ScriptPin(defaultToSelf = true) @Nullable Entity rider, @Nullable Entity body, @Nullable SeatComponent seat) {
        if (rider == null || body == null || rider.level().isClientSide || rider.getVehicle() == body) {
            return false;
        }
        if (seat != null && seat.hostEntity() != body) {
            return false;
        }
        return Seats.withRequested(seat, () -> {
            Boolean room = Seats.canAddPassenger(body, rider);
            // forced past vanilla's rule, which would have a door's prompt offer a key that does nothing
            return room == null ? rider.startRiding(body) : room && rider.startRiding(body, true);
        });
    }

    /**
     * Takes {@code rider} off whatever they ride, at their seat's exit when there is room there. The server's call.
     *
     * @param rider who gets out; unwired, this script's own body
     * @return whether they were riding anything
     */
    @ScriptCallable(
            side = ScriptSide.AUTHORITY_ONLY,
            keywords = {"exit", "leave", "vehicle", "dismount"})
    public static boolean getOut(@ScriptPin(defaultToSelf = true) @Nullable Entity rider) {
        if (rider == null || rider.level().isClientSide || !rider.isPassenger()) {
            return false;
        }
        rider.stopRiding();
        return true;
    }

    /**
     * The seat {@code rider} sits in, or nothing when they ride nothing or something without seats.
     *
     * @param rider whose seat; unwired, this script's own body
     */
    @Nullable
    @ScriptCallable(
            pure = true,
            keywords = {"seat", "riding"})
    public static SeatComponent getSeat(@ScriptPin(defaultToSelf = true) @Nullable Entity rider) {
        Entity body = rider == null ? null : rider.getVehicle();
        return body == null ? null : Seats.seatOf(body, rider);
    }
}
