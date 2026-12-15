package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.collision.Narrowphase;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a body with seats does about its riders: which seat a rider takes, who steers, where a rider sits and gets off.
 * {@link SeatComponent}'s answers to vanilla's riding methods come here, for all the body's seats at once.
 *
 * <p>A body with no running seat is left to vanilla's rules in every method: each answers "not mine".
 */
public final class Seats {

    private Seats() {}

    /**
     * The seat {@link SeatLibrary#getIn} asked for, read by the arrival it causes. Per thread: the integrated server
     * and the client run arrivals at once, and a client never asks.
     */
    private static final ThreadLocal<SeatComponent> REQUESTED = new ThreadLocal<>();

    // ---- finding seats

    /** The running seats on every tree the body wears, in mount then tree order. */
    public static List<SeatComponent> of(Entity body) {
        return ESEntityRuntime.findAll(body, SeatComponent.class, new ArrayList<>(2));
    }

    /** The running seats in one tree, in tree order. */
    static List<SeatComponent> seatsIn(ESObject root) {
        List<SeatComponent> found = root.getComponentsInChildren(SeatComponent.class, new ArrayList<>(2));
        found.removeIf(seat -> !seat.isActive());
        return found;
    }

    /** The seat {@code rider} sits in on {@code body}, or null. */
    @Nullable
    public static SeatComponent seatOf(Entity body, Entity rider) {
        int id = rider.getId();
        for (SeatComponent seat : of(body)) {
            if (seat.occupantId() == id) {
                return seat;
            }
        }
        return null;
    }

    /** The seat {@code rider} sits in, or has just got up from. */
    @Nullable
    private static SeatComponent seatOfOrLeftBy(Entity body, Entity rider) {
        SeatComponent seat = seatOf(body, rider);
        if (seat != null) {
            return seat;
        }
        int id = rider.getId();
        for (SeatComponent left : of(body)) {
            if (left.lastOccupantId() == id) {
                return left;
            }
        }
        return null;
    }

    /** The body's driver's seat, the first marked one, or null. */
    @Nullable
    public static SeatComponent driverSeat(Entity body) {
        for (SeatComponent seat : of(body)) {
            if (seat.driver) {
                return seat;
            }
        }
        return null;
    }

    // ---- where a rider gets in

    /** An entry a rider would get in by, and the seat it would give them. */
    public record Entry(Entity body, SeatEntryComponent entry, SeatComponent seat) {}

    /** How far around a rider bodies are looked through for entries: an entry stands outside its body's box. */
    private static final double ENTRY_SEARCH = 8.0;

    /** How far above or below a rider's feet an entry may be. */
    private static final double ENTRY_HEIGHT = 1.5;

    /** The running entries on every tree the body wears. */
    public static List<SeatEntryComponent> entriesOf(Entity body) {
        List<SeatEntryComponent> found = ESEntityRuntime.findAll(body, SeatEntryComponent.class, new ArrayList<>(2));
        found.removeIf(entry -> !entry.isActive());
        return found;
    }

    /**
     * The entry {@code rider} would get in by now and the seat it would give: the nearest with the rider in its reach
     * across the ground, no more than {@link #ENTRY_HEIGHT} above or below them, a seat free, and its body going no
     * faster than it allows. Null when there is none, and for a rider already riding.
     *
     * <p>Asked alike by the server getting a rider in and by the rider's own client showing the prompt, so the prompt
     * says what the key does.
     */
    @Nullable
    public static Entry entryFor(Entity rider) {
        if (rider.isPassenger() || !rider.isAlive() || rider.isSpectator()) {
            return null;
        }
        Vec3 feet = rider.position();
        Entry best = null;
        double nearest = Double.MAX_VALUE;
        for (Entity body : rider.level().getEntities(rider, rider.getBoundingBox().inflate(ENTRY_SEARCH))) {
            List<SeatEntryComponent> entries = entriesOf(body);
            if (entries.isEmpty()) {
                continue;
            }
            double speed = speedOf(body);
            for (SeatEntryComponent entry : entries) {
                Vec3 at = entry.position();
                if (at == null || speed > entry.maxBodySpeed || Math.abs(at.y - feet.y) > ENTRY_HEIGHT) {
                    continue;
                }
                double dx = at.x - feet.x;
                double dz = at.z - feet.z;
                double distance = dx * dx + dz * dz;
                if (distance > (double) entry.reach * entry.reach || distance >= nearest) {
                    continue;
                }
                SeatComponent seat = entry.getFreeSeat();
                if (seat != null) {
                    best = new Entry(body, entry, seat);
                    nearest = distance;
                }
            }
        }
        return best;
    }

    /**
     * How far around a rider bodies are looked through for the seat kept for them: as far as the way lets them be from
     * the body ({@code SeatWayAbility}'s {@code TAKEN_AWAY}).
     */
    private static final double KEPT_SEARCH = 8.0;

    /** The seat kept for {@code rider} on their way into or out of it ({@link SeatComponent#reservedById}), or null. */
    @Nullable
    public static SeatComponent keptFor(Entity rider) {
        int id = rider.getId();
        for (Entity body : rider.level().getEntities(rider, rider.getBoundingBox().inflate(KEPT_SEARCH))) {
            for (SeatComponent seat : of(body)) {
                if (seat.reservedById() == id) {
                    return seat;
                }
            }
        }
        return null;
    }

    /** How fast the body went over its last tick, across the ground, blocks a second. */
    static double speedOf(Entity body) {
        return Math.hypot(body.getX() - body.xo, body.getZ() - body.zo) * 20.0;
    }

    /**
     * How far clear of the body's solid shapes, sideways, a rider it lets through must be before it stops: only just
     * clear is not enough, as the rider's own client sees the body where it last heard it was, and a rider in a body
     * there is pushed out of it whichever way is free — up onto it, or down into the ground.
     */
    private static final double CLEARANCE = 0.15;

    /** Whether {@code rider} is clear of the solid shapes on {@code body}'s prefabs, by {@link #CLEARANCE}. */
    public static boolean clearOf(Entity body, Entity rider) {
        AABB room = rider.getBoundingBox().inflate(CLEARANCE, 0, CLEARANCE);
        EsShape shape = new EsShape();
        for (ColliderComponent collider : ESEntityRuntime.findAll(body, ColliderComponent.class, new ArrayList<>())) {
            if (!collider.isActive() || !collider.isPhysicsCollisionEnabled()) {
                continue;
            }
            Vec3 at = collider.worldPositionAbsolute();
            if (Narrowphase.overlaps(collider.worldShape(shape), collider.worldRotation(), at.x, at.y, at.z, room)) {
                return false;
            }
        }
        return true;
    }

    // ---- vanilla's questions

    /**
     * {@code Entity.getControllingPassenger}: the player in the driver's seat. Asked by vanilla many times a tick, so
     * a body nobody rides answers before looking for a seat.
     *
     * <p>Players only: a mob in the driver's seat rides along and steers nothing (no AI drives here). A driver on their
     * way in or out ({@link SeatWayAbility}) steers nothing either: the seat is kept for them, on their own machine
     * from the way's start, while the server's word that they are off is still on its way.
     */
    @Nullable
    public static LivingEntity controllingPassenger(Entity body) {
        if (body.getPassengers().isEmpty()) {
            return null;
        }
        SeatComponent seat = driverSeat(body);
        if (seat == null || !seat.isOccupied()) {
            return null;
        }
        Entity rider = seat.getOccupant();
        return rider instanceof Player player && body.hasPassenger(player) && seat.reservedById() != player.getId()
                ? player
                : null;
    }

    /**
     * {@code Entity.canAddPassenger}, for a body with seats: whether a seat is free for it — the one asked for, when
     * one was. Null when the body has no seat, for vanilla's rule.
     */
    @Nullable
    public static Boolean canAddPassenger(Entity body, Entity passenger) {
        List<SeatComponent> seats = of(body);
        if (seats.isEmpty()) {
            return null;
        }
        SeatComponent asked = REQUESTED.get();
        if (asked != null && seats.contains(asked)) {
            return asked.isFreeFor(passenger);
        }
        return firstFree(seats) != null;
    }

    /**
     * Seats a rider who has just got on: in the seat asked for, else the one kept for them on their way in, else the
     * driver's seat if free, else the first free one. On a client this is a guess until the server's word arrives, and
     * no guess at all when that word came first.
     */
    public static void seatOnArrival(Entity body, Entity rider) {
        List<SeatComponent> seats = of(body);
        if (seats.isEmpty()) {
            return;
        }
        int id = rider.getId();
        SeatComponent kept = null;
        for (SeatComponent seat : seats) {
            if (seat.occupantId() == id) {
                return;
            }
            if (seat.reservedById() == id && !seat.isOccupied()) {
                kept = seat;
            }
        }
        SeatComponent asked = body.level().isClientSide ? null : REQUESTED.get();
        SeatComponent chosen = asked != null && seats.contains(asked) && asked.isFreeFor(rider)
                ? asked
                : kept != null ? kept : firstFree(seats);
        if (chosen != null) {
            chosen.setOccupant(id);
        }
    }

    /**
     * Empties the seat of a rider who has got off. On a client, only a seat it guessed: vanilla's client takes every
     * rider off and puts them back on whenever the passengers change, and the server tells only the seats that
     * changed, so a seat it named would be guessed again and never put right (a passenger guessed into the driver's
     * seat the driver had just left would steer, on that client, a body the server does not move).
     */
    public static void freeOnLeaving(Entity body, Entity rider) {
        int id = rider.getId();
        boolean client = body.level().isClientSide;
        for (SeatComponent seat : of(body)) {
            if (seat.occupantId() == id && !(client && seat.heardFromServer(id))) {
                seat.setOccupant(SeatComponent.EMPTY);
            }
        }
    }

    @Nullable
    private static SeatComponent firstFree(List<SeatComponent> seats) {
        for (SeatComponent seat : seats) {
            if (seat.driver && seat.isFree()) {
                return seat;
            }
        }
        for (SeatComponent seat : seats) {
            if (seat.isFree()) {
                return seat;
            }
        }
        return null;
    }

    /** Runs {@code getIn} with {@code seat} asked for; see {@link #REQUESTED}. */
    static boolean withRequested(@Nullable SeatComponent seat, BooleanSupplier getIn) {
        SeatComponent before = REQUESTED.get();
        REQUESTED.set(seat);
        try {
            return getIn.getAsBoolean();
        } finally {
            REQUESTED.set(before);
        }
    }

    // ---- where a rider sits

    /**
     * {@code Entity.positionRider}: the rider's hips at the seat, its body facing the way the seat faces, its look
     * turned with the seat ({@link SeatComponent#turnLookWithBody}) and held within the seat's look limit.
     *
     * <p>The hips, not the feet: a rider's {@code getVehicleAttachmentPoint} is how far above its feet it sits (a
     * player's 0.6), so it is put that far below the seat along the seat's up, which is the body's up turned with it.
     *
     * @return false when the rider has no seat here, for vanilla's placing
     */
    public static boolean positionRider(Entity body, Entity passenger, Entity.MoveFunction place) {
        SeatComponent seat = seatOf(body, passenger);
        if (seat == null) {
            // the server's word that the seat is empty can arrive before the word that the rider got off
            seatOnArrival(body, passenger);
            seat = seatOf(body, passenger);
            if (seat == null) {
                return false;
            }
        }
        Quaternionf facing = facingOf(seat);
        Vec3 feet = facing == null ? null : seatedFeet(seat, body, passenger, facing);
        if (feet == null) {
            return false;
        }
        place.accept(passenger, feet.x, feet.y, feet.z);
        Vector3f facingAngles = Orientation.yawPitchRollOf(facing, new Vector3f());
        float yaw = facingAngles.x;
        if (passenger instanceof LivingEntity living) {
            living.setYBodyRot(yaw);
        }
        float last = seat.lastYaw();
        if (Float.isNaN(last)) {
            if (seat.driver) {
                // taking the wheel faces the rider the way the body goes, as a controller possessing a pawn takes the
                // pawn's whole rotation: a driver who got in from the side would otherwise steer looking out of the
                // window, and one who got in looking down would drive looking at the floor
                passenger.yRotO = yaw;
                passenger.setYRot(yaw);
                passenger.setYHeadRot(yaw);
                passenger.xRotO = facingAngles.y;
                passenger.setXRot(facingAngles.y);
            }
        } else if (seat.turnLookWithBody) {
            float turned = Mth.wrapDegrees(yaw - last);
            passenger.setYRot(passenger.getYRot() + turned);
            passenger.setYHeadRot(passenger.getYHeadRot() + turned);
        }
        seat.setLastYaw(yaw);
        clampLook(seat, passenger, yaw);
        return true;
    }

    /** {@code Entity.onPassengerTurned}: a rider turning their head is held within the seat's look limit. */
    public static void onPassengerTurned(Entity body, Entity passenger) {
        SeatComponent seat = seatOf(body, passenger);
        Quaternionf facing = seat == null ? null : facingOf(seat);
        if (facing != null) {
            clampLook(seat, passenger, Orientation.yawPitchRollOf(facing, new Vector3f()).x);
        }
    }

    /** As vanilla's boat clamps its rider ({@code Boat.clampRotation}), at the seat's limit rather than 105°. */
    private static void clampLook(SeatComponent seat, Entity passenger, float seatYaw) {
        if (seat.lookLimit >= 180f) {
            return;
        }
        float relative = Mth.wrapDegrees(passenger.getYRot() - seatYaw);
        float clamped = Mth.clamp(relative, -seat.lookLimit, seat.lookLimit);
        if (clamped == relative) {
            return;
        }
        passenger.yRotO += clamped - relative;
        passenger.setYRot(passenger.getYRot() + clamped - relative);
        passenger.setYHeadRot(passenger.getYRot());
    }

    /**
     * The way a seat faces, in the level: its object's turn with the prefab's half turn taken back off, so a seat
     * placed unturned in a prefab faces the prefab's front, which is the body's ({@link PrefabInstance#MODEL_HALF_TURN}).
     */
    @Nullable
    public static Quaternionf facingOf(SeatComponent seat) {
        ESObject object = seat.owner();
        return object == null ? null : facingOf(object);
    }

    /** The way any object of a prefab faces in the level, as a seat does ({@link #facingOf(SeatComponent)}). */
    public static Quaternionf facingOf(ESObject object) {
        return object.levelRotation().rotateY((float) Math.toRadians(PrefabInstance.MODEL_HALF_TURN));
    }

    /**
     * Where a rider sitting in {@code seat} has their feet: their hips at the seat, so below it by
     * {@code getVehicleAttachmentPoint} (a player's 0.6) along the seat's up, which is the body's up turned with it.
     */
    @Nullable
    public static Vec3 seatedFeet(SeatComponent seat, Entity body, Entity rider, Quaternionf facing) {
        Vec3 at = seat.seatPosition();
        if (at == null) {
            return null;
        }
        Vec3 hips = rider.getVehicleAttachmentPoint(body);
        Vector3f up = facing.transform(new Vector3f(0f, 1f, 0f));
        return new Vec3(at.x - hips.x - up.x * hips.y, at.y - up.y * hips.y, at.z - hips.z - up.z * hips.y);
    }

    // ---- getting off

    /**
     * {@code Entity.getDismountLocationForPassenger}: the seat's exit when there is room there, else beside the body
     * on the seat's side, else the other side — vanilla's horse's search ({@code AbstractHorse}), from the exit first.
     * Asked after the rider was taken off, so of the seat they have just left. A rider taken off to get out by the
     * seat's way ({@link SeatWayAbility}) is left in the seat, where the way out starts.
     *
     * @return null when the rider had no seat here, or no room was found anywhere, for vanilla's answer
     */
    @Nullable
    public static Vec3 dismountLocation(Entity body, LivingEntity passenger) {
        SeatComponent seat = seatOfOrLeftBy(body, passenger);
        if (seat == null) {
            return null;
        }
        if (seat.reservedById() == passenger.getId()) {
            Quaternionf facing = facingOf(seat);
            Vec3 feet = facing == null ? null : seatedFeet(seat, body, passenger, facing);
            if (feet != null) {
                return feet;
            }
        }
        ESObject exit = seat.exitObject();
        if (exit != null) {
            Vec3 at = exit.levelPosition();
            Vec3 found = roomAt(body, passenger, at.x, Math.min(at.y, body.getBoundingBox().minY), at.z);
            if (found != null) {
                return found;
            }
        }
        Quaternionf facing = facingOf(seat);
        Vec3 at = seat.seatPosition();
        if (facing == null || at == null) {
            return null;
        }
        // the side of the body the seat is on: a driver on the left gets out on the left
        Vector3f right = facing.transform(new Vector3f(-1f, 0f, 0f));
        Vec3 fromMiddle = at.subtract(body.position());
        float side = fromMiddle.x * right.x + fromMiddle.z * right.z >= 0 ? 1f : -1f;
        for (float which : new float[] {side, -side}) {
            double reach = (body.getBbWidth() + passenger.getBbWidth()) / 2.0 + 1e-5;
            Vec3 found = roomAt(
                    body,
                    passenger,
                    at.x + right.x * which * reach,
                    body.getBoundingBox().minY,
                    at.z + right.z * which * reach);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /**
     * A floor at {@code (x, z)} the rider fits on, searched up from {@code fromY} to a little above the body — as
     * {@code AbstractHorse.getDismountLocationInDirection} searches, taking the pose it fits in.
     */
    @Nullable
    private static Vec3 roomAt(Entity body, LivingEntity passenger, double x, double fromY, double z) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double top = body.getBoundingBox().maxY + 0.75;
        for (Pose pose : passenger.getDismountPoses()) {
            cursor.set(x, fromY, z);
            do {
                double floor = body.level().getBlockFloorHeight(cursor);
                if (cursor.getY() + floor > top) {
                    break;
                }
                if (DismountHelper.isBlockFloorValid(floor)) {
                    Vec3 feet = new Vec3(x, cursor.getY() + floor, z);
                    AABB box = passenger.getLocalBoundsForPose(pose).move(feet);
                    if (DismountHelper.canDismountTo(body.level(), passenger, box)) {
                        passenger.setPose(pose);
                        return feet;
                    }
                }
                cursor.move(Direction.UP);
            } while (cursor.getY() < top);
        }
        return null;
    }
}
