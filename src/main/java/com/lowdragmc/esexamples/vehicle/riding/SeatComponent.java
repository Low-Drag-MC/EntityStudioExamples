package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.script.ScriptCallable;
import com.lowdragmc.entitystudio.core.script.ScriptClass;
import com.lowdragmc.entitystudio.core.script.ScriptProperty;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.util.MulticastDelegate;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.entity.Rideable;
import com.lowdragmc.entitystudio.runtime.event.ESEvent;
import com.lowdragmc.entitystudio.runtime.event.ESEventLocators;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESObjectRef;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigNumber;
import com.lowdragmc.lowdraglib2.configurator.annotation.ConfigSetter;
import com.lowdragmc.lowdraglib2.configurator.annotation.Configurable;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * A place on a body where somebody sits: its object is the seat, where the rider's hips go and the way they face. A
 * body with one can be ridden; who gets on how (a key, a click, a command) is up to whoever calls
 * {@link SeatLibrary#getIn}, which seats them in the driver's seat if that is free, else in the first free one in the
 * order of the tree.
 *
 * <p>The driver's seat makes its rider the body's controlling passenger, so EntityStudio has that player's client
 * predict and steer the body's mover. Every other seat is a passenger's, who is carried and steers nothing.
 *
 * <p>Put on an object that does not move with the pose: the server works out no pose, so a seat on a bone would seat
 * the rider in a different place on each side. The hand points are for the rider's animation, which runs on a client
 * only, and may be on bones (two points under a steering wheel's bone turn with it).
 *
 * <p>Who sits here is state of the seat, sent to every client: vanilla keeps only the order of the passengers, and in
 * that order a passenger becomes the first one, the driver, the moment the driver gets out.
 *
 * <p>The body's vanilla riding methods come here ({@link Rideable}); any one seat answers for all the body's seats.
 */
@ScriptClass(category = "es_riding")
public class SeatComponent extends ESComponent implements Rideable {

    public static final String TYPE = "es_examples_vehicle:seat";

    /** Whoever sits here steers the body. One seat of a body at most. */
    @Configurable(name = "es_examples_vehicle.seat.driver", tips = "es_examples_vehicle.seat.driver.tips")
    @ScriptProperty(keywords = {"controlling passenger", "pilot"})
    public boolean driver;

    /** Where a rider is put down when they get out, an object of the same prefab; unset, beside the body. */
    @Configurable(name = "es_examples_vehicle.seat.exit", tips = "es_examples_vehicle.seat.exit.tips")
    private ESObjectRef exit = new ESObjectRef();

    /** How far a rider may turn their head from the way the seat faces, degrees each way; 180 is free. */
    @Configurable(name = "es_examples_vehicle.seat.look_limit", tips = "es_examples_vehicle.seat.look_limit.tips")
    @ConfigNumber(range = {0f, 180f})
    @ScriptProperty
    public float lookLimit = 180f;

    /**
     * Whether a rider's look turns as the body turns, as in a boat or a car steered by keys. Off for a body steered by
     * where its rider looks (a horse, a dragon), or the turn would feed itself.
     */
    @Configurable(name = "es_examples_vehicle.seat.turn_look", tips = "es_examples_vehicle.seat.turn_look.tips")
    @ScriptProperty
    public boolean turnLookWithBody = true;

    /** Where the rider's left hand goes, an object of the same prefab; unset, nowhere. */
    @Configurable(name = "es_examples_vehicle.seat.left_hand", tips = "es_examples_vehicle.seat.hand.tips")
    private ESObjectRef leftHand = new ESObjectRef();

    /** Where the rider's right hand goes. */
    @Configurable(name = "es_examples_vehicle.seat.right_hand", tips = "es_examples_vehicle.seat.hand.tips")
    private ESObjectRef rightHand = new ESObjectRef();

    /** What kind of seat this is, for a rider's animation and scripts to choose how to sit. */
    @Configurable(name = "es_examples_vehicle.seat.tags", tips = "es_examples_vehicle.seat.tags.tips")
    private GameplayTagContainer tags = new GameplayTagContainer();

    /**
     * What an entry's prompt says getting in here is ("Drive", "Ride"): a translation key, or the words themselves.
     * Empty says "Get In".
     */
    @Configurable(name = "es_examples_vehicle.seat.prompt", tips = "es_examples_vehicle.seat.prompt.tips")
    private String prompt = "";

    /** The rider's entity id, or {@link #EMPTY}; the server's say, sent to every client. */
    private int occupant = EMPTY;

    /**
     * Who is on their way into or out of this seat ({@link SeatWayAbility}), or {@link #EMPTY}: the seat is theirs, so
     * nobody else gets in. The server's say, sent to every client; the rider's own machine says it ahead of the server,
     * as it starts the way ahead of it.
     */
    private int reservedBy = EMPTY;

    /**
     * Who last got up from here, until somebody sits down: vanilla asks where to put a rider down only after it has
     * taken them off ({@code LivingEntity.stopRiding}), when the seat is already empty.
     */
    private transient int lastOccupant = EMPTY;

    /**
     * On a client, who the server last said sits here. A rider the client seated itself is a guess
     * ({@link Seats#seatOnArrival}); one the server named stays until the server says otherwise.
     */
    private transient int heard = EMPTY;

    /** {@link #occupant} with nobody in it. Entity ids are never negative. */
    public static final int EMPTY = -1;

    /**
     * The seat's yaw when its rider was last placed, for turning their look with it ({@link #turnLookWithBody}); not a
     * number until the rider is first placed, which is when a driver is faced forward.
     */
    private transient float lastYaw = Float.NaN;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(SeatComponent.class)
                .varInt(
                        "occupant",
                        ESStateField.NET,
                        seat -> seat.occupant + 1,
                        (seat, value) -> seat.occupantFromServer(value - 1))
                .varInt(
                        "reserved_by",
                        ESStateField.NET,
                        seat -> seat.reservedBy + 1,
                        (seat, value) -> seat.reservedBy = value - 1);
    }

    /** On the server, a seat kept for a rider who is gone is let go: for a way let go of without its end. */
    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (reservedBy == EMPTY || host == null || host.level().isClientSide) {
            return;
        }
        Entity rider = host.level().getEntity(reservedBy);
        if (rider == null || rider.isRemoved()) {
            release(reservedBy);
        }
    }

    // ---- vanilla's riding methods, for the whole body

    @Nullable
    @Override
    public Boolean canAddPassenger(Entity vehicle, Entity passenger) {
        return Seats.canAddPassenger(vehicle, passenger);
    }

    @Override
    public void passengerAdded(Entity vehicle, Entity passenger) {
        Seats.seatOnArrival(vehicle, passenger);
    }

    @Override
    public void passengerRemoved(Entity vehicle, Entity passenger) {
        Seats.freeOnLeaving(vehicle, passenger);
    }

    @Nullable
    @Override
    public LivingEntity controllingPassenger(Entity vehicle) {
        return Seats.controllingPassenger(vehicle);
    }

    @Override
    public boolean positionRider(Entity vehicle, Entity passenger, Entity.MoveFunction place) {
        return Seats.positionRider(vehicle, passenger, place);
    }

    @Override
    public void passengerTurned(Entity vehicle, Entity passenger) {
        Seats.onPassengerTurned(vehicle, passenger);
    }

    @Nullable
    @Override
    public Vec3 dismountLocation(Entity vehicle, LivingEntity passenger) {
        return Seats.dismountLocation(vehicle, passenger);
    }

    @Nullable
    @Override
    public Quaternionf riderRotation(Entity vehicle, Entity passenger) {
        SeatComponent seat = Seats.seatOf(vehicle, passenger);
        return seat == null ? null : Seats.facingOf(seat);
    }

    // ---- who sits here

    /** The rider's entity id, or {@link #EMPTY}. */
    public int occupantId() {
        return occupant;
    }

    /** Who last got up from here, or {@link #EMPTY}; forgotten when they or anybody else sits down. */
    int lastOccupantId() {
        return lastOccupant;
    }

    /** On a client: whether the server said {@code rider} sits here, rather than the client guessing it. */
    boolean heardFromServer(int rider) {
        return heard == rider;
    }

    /** Whether nobody sits here, and nobody is on their way in or out. */
    @ScriptCallable(pure = true)
    public boolean isFree() {
        return occupant == EMPTY && reservedBy == EMPTY;
    }

    /** Whether {@code rider} may sit here: nobody else sits here, and nobody else is on their way in or out. */
    public boolean isFreeFor(Entity rider) {
        int id = rider.getId();
        return (occupant == EMPTY || occupant == id) && (reservedBy == EMPTY || reservedBy == id);
    }

    /** Whether somebody sits here: a seat kept for somebody on the way is not sat in. */
    @ScriptCallable(pure = true)
    public boolean isOccupied() {
        return occupant != EMPTY;
    }

    /** Who is on their way into or out of this seat, or {@link #EMPTY}. */
    public int reservedById() {
        return reservedBy;
    }

    /**
     * Keeps the seat for {@code rider} on their way in or out. The server's word, told to every client; on the rider's
     * own client, ahead of it.
     */
    void reserve(int rider) {
        if (reservedBy != rider) {
            reservedBy = rider;
            markStateDirty();
        }
    }

    /** Lets go of the seat kept for {@code rider}; one kept for somebody else stays kept. */
    void release(int rider) {
        if (reservedBy == rider && rider != EMPTY) {
            reservedBy = EMPTY;
            markStateDirty();
        }
    }

    /** Whoever sits here, or nothing — also nothing while the rider is not in this side's level yet. */
    @Nullable
    @ScriptCallable(
            pure = true,
            keywords = {"rider", "passenger"})
    public Entity getOccupant() {
        Entity host = hostEntity();
        return occupant == EMPTY || host == null ? null : host.level().getEntity(occupant);
    }

    /** Seats {@code rider} here, or empties the seat; the server's call, told to the clients. */
    void setOccupant(int rider) {
        if (occupant == rider) {
            return;
        }
        int was = occupant;
        occupant = rider;
        lastOccupant = rider == EMPTY ? was : EMPTY;
        lastYaw = Float.NaN;
        if (rider != EMPTY) {
            // sat down here, so not getting up from any other seat: a seat they left long ago would give its exit
            for (SeatComponent other : siblings()) {
                if (other.lastOccupant == rider) {
                    other.lastOccupant = EMPTY;
                }
            }
        }
        markStateDirty();
        announce(was, rider);
    }

    /**
     * The server's word for a client: who sits here. A rider the client had guessed into another seat
     * ({@link Seats#seatOnArrival}) is taken out of it, so one rider is never in two.
     */
    private void occupantFromServer(int rider) {
        heard = rider;
        if (occupant == rider) {
            return;
        }
        if (rider != EMPTY) {
            for (SeatComponent other : siblings()) {
                if (other != this && other.occupant == rider) {
                    other.setOccupant(EMPTY);
                }
            }
        }
        setOccupant(rider);
    }

    /** The running seats in this seat's tree, itself included. */
    private java.util.List<SeatComponent> siblings() {
        ESObject self = owner();
        return self == null ? java.util.List.of() : Seats.seatsIn(self.root());
    }

    // ---- where

    /** The object riders are put down by when they get out, or null for beside the body. */
    @Nullable
    public ESObject exitObject() {
        ESObject self = owner();
        return self == null ? null : exit.resolve(self.root());
    }

    public ESObjectRef exit() {
        return exit;
    }

    @ConfigSetter(field = "exit")
    public void setExit(@Nullable ESObjectRef ref) {
        exit = ref == null ? new ESObjectRef() : ref;
    }

    /** Where the rider's left hand goes, or null. */
    @Nullable
    @ScriptCallable(
            pure = true,
            keywords = {"hand target", "steering wheel", "ik"})
    public ESObject getLeftHand() {
        ESObject self = owner();
        return self == null ? null : leftHand.resolve(self.root());
    }

    /** Where the rider's right hand goes, or null. */
    @Nullable
    @ScriptCallable(
            pure = true,
            keywords = {"hand target", "steering wheel", "ik"})
    public ESObject getRightHand() {
        ESObject self = owner();
        return self == null ? null : rightHand.resolve(self.root());
    }

    public ESObjectRef leftHand() {
        return leftHand;
    }

    public ESObjectRef rightHand() {
        return rightHand;
    }

    @ConfigSetter(field = "leftHand")
    public void setLeftHand(@Nullable ESObjectRef ref) {
        leftHand = ref == null ? new ESObjectRef() : ref;
    }

    @ConfigSetter(field = "rightHand")
    public void setRightHand(@Nullable ESObjectRef ref) {
        rightHand = ref == null ? new ESObjectRef() : ref;
    }

    /** What kind of seat this is — a copy. */
    @ScriptCallable(pure = true)
    public GameplayTagContainer getSeatTags() {
        return tags.copy();
    }

    @ConfigSetter(field = "tags")
    public void setSeatTags(@Nullable GameplayTagContainer tags) {
        this.tags = tags == null ? new GameplayTagContainer() : tags.copy();
    }

    /** What an entry's prompt says getting in here is: {@link #prompt}, or "Get In". */
    public Component promptText() {
        return Component.translatable(prompt.isEmpty() ? DEFAULT_PROMPT : prompt);
    }

    public String prompt() {
        return prompt;
    }

    @ConfigSetter(field = "prompt")
    public void setPrompt(@Nullable String prompt) {
        this.prompt = prompt == null ? "" : prompt;
    }

    private static final String DEFAULT_PROMPT = "es_examples_vehicle.seat.prompt.get_in";

    /** Where the seat is in the level, as of the last tick: where the rider's hips go. */
    @Nullable
    public Vec3 seatPosition() {
        ESObject self = owner();
        return self == null ? null : self.levelPosition();
    }

    /** How the seat is turned in the level, as of the last tick. */
    @Nullable
    public Quaternionf seatRotation() {
        ESObject self = owner();
        return self == null ? null : self.levelRotation();
    }

    float lastYaw() {
        return lastYaw;
    }

    void setLastYaw(float yaw) {
        lastYaw = yaw;
    }

    // ---- events

    /** A seat taken or left: the seat, and who. */
    public record Change(SeatComponent seat, Entity body, @Nullable Entity rider, int riderId, boolean driver) {}

    /**
     * Somebody sat down here — raised on every copy of the body (the server, and each client as it hears it), for
     * what every machine shows: a door opening, a light coming on.
     */
    public static final ESEvent<SeatComponent, Change> ON_SEAT_TAKEN = ESEvent.builder(
                    "es_examples_vehicle:seat/taken", "es_examples_vehicle.event.seat.taken", SeatComponent.class, Change.class)
            .docs("es_examples_vehicle.event.seat.taken")
            .category("es_examples_vehicle.event.category.riding")
            .providedBy("es_examples_vehicle.event.provider.seat")
            .side(ESEvent.Side.BOTH)
            .delegate(seat -> seat.takenDelegate)
            .locator(ESEventLocators.inTree(SeatComponent.class))
            .param("self", Entity.class, "es_examples_vehicle.event.param.self", Change::body)
            .param("rider", Entity.class, "es_examples_vehicle.event.param.rider", Change::rider)
            .param("driver", Boolean.class, "es_examples_vehicle.event.param.driver", Change::driver)
            .build();

    /** Somebody got up from here — raised as {@link #ON_SEAT_TAKEN} is. */
    public static final ESEvent<SeatComponent, Change> ON_SEAT_LEFT = ESEvent.builder(
                    "es_examples_vehicle:seat/left", "es_examples_vehicle.event.seat.left", SeatComponent.class, Change.class)
            .docs("es_examples_vehicle.event.seat.left")
            .category("es_examples_vehicle.event.category.riding")
            .providedBy("es_examples_vehicle.event.provider.seat")
            .side(ESEvent.Side.BOTH)
            .delegate(seat -> seat.leftDelegate)
            .locator(ESEventLocators.inTree(SeatComponent.class))
            .param("self", Entity.class, "es_examples_vehicle.event.param.self", Change::body)
            .param("rider", Entity.class, "es_examples_vehicle.event.param.rider", Change::rider)
            .param("driver", Boolean.class, "es_examples_vehicle.event.param.driver", Change::driver)
            .build();

    private final transient MulticastDelegate<Change> takenDelegate = new MulticastDelegate<>();
    private final transient MulticastDelegate<Change> leftDelegate = new MulticastDelegate<>();

    /** Hears riders sitting down here — {@link #ON_SEAT_TAKEN}, from Java. */
    public Subscription onSeatTaken(Consumer<Change> listener) {
        return takenDelegate.add(listener);
    }

    /** Hears riders getting up from here — {@link #ON_SEAT_LEFT}, from Java. */
    public Subscription onSeatLeft(Consumer<Change> listener) {
        return leftDelegate.add(listener);
    }

    private void announce(int was, int now) {
        Entity body = hostEntity();
        if (body == null) {
            return;
        }
        if (was != EMPTY) {
            leftDelegate.broadcast(new Change(this, body, body.level().getEntity(was), was, driver));
        }
        if (now != EMPTY) {
            takenDelegate.broadcast(new Change(this, body, body.level().getEntity(now), now, driver));
        }
    }

    @Override
    public String toString() {
        return "SeatComponent{" + (driver ? "driver, " : "") + "occupant=" + occupant + "}";
    }
}
