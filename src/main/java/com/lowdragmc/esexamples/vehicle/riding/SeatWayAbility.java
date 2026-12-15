package com.lowdragmc.esexamples.vehicle.riding;

import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.movement.layered.MoveMixMode;
import com.lowdragmc.entitystudio.core.movement.layered.RootMotionTurn;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
import com.lowdragmc.entitystudio.core.warp.OffsetDirection;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilityTask;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbilities;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.ability.tasks.PlayMontageAndWaitTask;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.vehicle.VehicleExample;
import com.lowdragmc.esexamples.vehicle.riding.SeatTransitionComponent.Way;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Getting into a seat, or out of it, by the way its body plays ({@link SeatTransitionComponent}): an ability of the
 * rider's, started by the gameplay event {@link #GET_IN_EVENT} or {@link #GET_OUT_EVENT} on the rider's own machine
 * (the driver's key sends it), which plays it there at once and asks the server, the event going with the request. A
 * server that says no takes the montage back there.
 *
 * <p>The rider is free all the way, not on the body: the montage's root motion walks them in or out, warped onto the
 * body's objects as they are now — {@link #AT_ENTRY} the entry, {@link #IN_SEAT} where a rider sits in the seat — so a
 * car pushed meanwhile is still got into. On the way they pass through the body ({@link Body#ignoreWhenMoving}), and
 * fall nowhere (a gravity of 0, so the montage's own rise and fall is theirs). Getting in, the server puts them on the
 * body at the montage's {@link #SEATED}; getting out, it takes them off as the way starts, left in the seat. The seat
 * is kept for them the while ({@link SeatComponent#reservedById}): nobody else gets in, and every machine's door
 * ({@link SeatDoorNotify}) knows whose it is.
 *
 * <p>Given up on the way — cancelled by the rider, refused, the body gone, the rider dead or taken away from it — they
 * stand where the way had them; the body lets them through until they are clear of it
 * ({@link DriverComponent#letThroughUntilClear}), so they walk out of it rather than being thrown.
 *
 * @implNote Unreal has no getting into a vehicle of its own; this is its pieces: a locally predicted Gameplay Ability
 *     triggered by a gameplay event, Play Montage And Wait, warp targets from another actor's components
 *     ({@code AddOrUpdateWarpTargetFromComponent}), {@code IgnoreActorWhenMoving}, and the attach made by the server
 *     at the end (doc 80 §11.20).
 */
public final class SeatWayAbility implements GameplayAbility {

    public static final String GET_IN = "es_examples_vehicle:seat_get_in";
    public static final String GET_OUT = "es_examples_vehicle:seat_get_out";

    /**
     * The events that start the two: the body as the target; getting in, the entry and the seat as the two optional
     * objects.
     */
    public static final GameplayTag GET_IN_EVENT = GameplayTag.of("es_examples_vehicle.seat.get_in");

    public static final GameplayTag GET_OUT_EVENT = GameplayTag.of("es_examples_vehicle.seat.get_out");

    /** Held by the rider while either runs, which keeps the other from starting. */
    public static final GameplayTag ON_THE_WAY = GameplayTag.of("es_examples_vehicle.seat.on_the_way");

    /** The warp targets the rider's montages name. */
    public static final String AT_ENTRY = "SeatEntry";

    public static final String IN_SEAT = "Seat";

    /** The notify on the montage of the way in where the rider is seated. */
    public static final String SEATED = "Seated";

    /** How much further than an entry's reach the way in may start from its spot: the walk up stops short of it. */
    private static final double SLACK = 1.0;

    /** How far from the body's box a rider is taken away from it (teleported, say): the way is given up. */
    private static final double TAKEN_AWAY = 8.0;

    /**
     * The rider's gravity off for the way: a modifier that is never saved, so a rider who leaves the game on the way
     * (saved before the run ends) comes back with their gravity.
     */
    private static final AttributeModifier NO_GRAVITY = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(VehicleExample.NS, "seat_way_no_gravity"),
            -1.0,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private final Way way;

    /** The run's own: what it is getting into or out of. */
    @Nullable
    private Entity body;

    @Nullable
    private SeatComponent seat;

    private boolean began;

    /** Getting in, the game time the server seated the rider at, or -1: the run ends on a later tick. */
    private long seatedAt = -1L;

    private SeatWayAbility(Way way) {
        this.way = way;
    }

    /** Registers both, on both sides: the rider's own client makes its runs as the server does. */
    public static void register() {
        GameplayTagContainer onTheWay = GameplayTagContainer.of(ON_THE_WAY);
        for (Way each : Way.values()) {
            AbilitySettings settings = new AbilitySettings(
                    onTheWay,
                    new GameplayTagRequirements(new GameplayTagContainer(), onTheWay, null),
                    onTheWay,
                    null,
                    null,
                    "",
                    "",
                    null,
                    List.of(new AbilityTrigger(each == Way.IN ? GET_IN_EVENT : GET_OUT_EVENT, null)));
            GameplayAbilities.register(each == Way.IN ? GET_IN : GET_OUT, settings, () -> new SeatWayAbility(each));
        }
    }

    public static boolean isGiven(Entity rider, Way way) {
        AbilitySystemComponent system = AbilitySystems.of(rider);
        return system != null
                && system.findAbilitySpecFromClass(GameplayAbilities.def(way == Way.IN ? GET_IN : GET_OUT)) != null;
    }

    /** Whether {@code rider} is on their way into or out of a seat, on this machine. */
    public static boolean isOnTheWay(Entity rider) {
        AbilitySystemComponent system = AbilitySystems.of(rider);
        return system != null && system.hasTag(ON_THE_WAY);
    }

    /**
     * Starts {@code rider}'s way, on their own machine: the event that starts the ability there and on the server.
     *
     * @return whether it started here
     */
    public static boolean start(Entity rider, Way way, Entity body, @Nullable SeatEntryComponent entry, SeatComponent seat) {
        AbilitySystemComponent system = AbilitySystems.of(rider);
        if (system == null) {
            return false;
        }
        GameplayEventData event = new GameplayEventData(
                way == Way.IN ? GET_IN_EVENT : GET_OUT_EVENT, rider, body, 0f, null, null, null, null, entry, seat);
        return system.handleGameplayEvent(event) > 0;
    }

    /** Gives the rider's way up where it is: the rider's call, on their own machine; the server is told. */
    public static void giveUp(Entity rider) {
        AbilitySystemComponent system = AbilitySystems.of(rider);
        if (system != null) {
            system.cancelAbilitiesWithTags(GameplayTagContainer.of(ON_THE_WAY));
        }
    }

    // ---- whether it may start: asked of the request on both sides

    private record Plan(Entity body, SeatComponent seat, SeatTransitionComponent transition, SeatEntryComponent entry) {}

    @Override
    public boolean shouldRespondToEvent(AbilityActivation run, GameplayEventData payload) {
        Entity rider = run.getAvatarActorFromActorInfo();
        return rider != null && plan(rider, payload) != null;
    }

    /**
     * The way {@code payload} asks for, when {@code rider} can take it now; null otherwise. In: the seat is the one the
     * entry gives, free, played from this entry, the rider near its spot. Out: the rider sits in the seat. Both: the
     * body goes no faster than the entry lets anybody in, and the montage is there to play on the rider.
     */
    @Nullable
    private Plan plan(Entity rider, @Nullable GameplayEventData payload) {
        Entity on = payload == null ? null : payload.target();
        if (on == null || on.isRemoved() || on.level() != rider.level() || !rider.isAlive() || gravity(rider) == null) {
            return null;
        }
        SeatComponent asked = payload.optionalObject2() instanceof SeatComponent s && s.hostEntity() == on ? s : null;
        if (way == Way.IN) {
            SeatEntryComponent entry =
                    payload.optionalObject() instanceof SeatEntryComponent e && e.hostEntity() == on ? e : null;
            if (rider.isPassenger() || entry == null || asked == null || firstFreeFor(entry, rider) != asked) {
                return null;
            }
            SeatTransitionComponent transition = SeatTransitionComponent.of(asked);
            Vec3 spot = entry.position();
            if (transition == null
                    || !transition.startsAt(entry)
                    || !transition.canPlay(rider, Way.IN)
                    || spot == null
                    || Math.hypot(spot.x - rider.getX(), spot.z - rider.getZ()) > entry.reach + SLACK) {
                return null;
            }
            return new Plan(on, asked, transition, entry);
        }
        SeatComponent sitting = Seats.seatOf(on, rider);
        SeatTransitionComponent transition = SeatTransitionComponent.of(sitting);
        SeatEntryComponent entry = transition == null ? null : transition.entryComponent();
        if (rider.getVehicle() != on || sitting != asked || entry == null || !transition.canPlay(rider, Way.OUT)) {
            return null;
        }
        return new Plan(on, sitting, transition, entry);
    }

    /**
     * The entry's first seat free for {@code rider}: the one it gives them. Not {@link SeatEntryComponent#getFreeSeat}:
     * the rider's client, mirroring a way the server started, may already have heard the seat is kept for them.
     */
    @Nullable
    private static SeatComponent firstFreeFor(SeatEntryComponent entry, Entity rider) {
        for (SeatComponent each : entry.seats()) {
            if (each.isFreeFor(rider)) {
                return each;
            }
        }
        return null;
    }

    // ---- the run, on the rider's own machine and on the server

    @Override
    public void onActivate(AbilityActivation run) {
        Entity rider = run.getAvatarActorFromActorInfo();
        Plan plan = rider == null ? null : plan(rider, run.event());
        if (plan == null) {
            run.end(true);
            return;
        }
        body = plan.body();
        seat = plan.seat();
        began = true;
        seatedAt = -1L;
        seat.reserve(rider.getId());
        Body.of(rider).ignoreWhenMoving(body, true);
        gravity(rider).addOrUpdateTransientModifier(NO_GRAVITY);

        MotionWarpingComponent warping = ESEntityRuntime.find(rider, MotionWarpingComponent.class);
        if (warping != null) {
            ESObject entryObject = plan.entry().owner();
            warping.addOrUpdateWarpTargetFromObject(
                    AT_ENTRY, entryObject, true, OffsetDirection.TARGET_FORWARD, new Vector3f(), 0f);
            if (way == Way.IN) {
                // where a rider sitting in the seat has their feet: under the seat by how far they sit above them
                float hips = (float) rider.getVehicleAttachmentPoint(body).y;
                warping.addOrUpdateWarpTargetFromObject(
                        IN_SEAT, seat.owner(), true, OffsetDirection.TARGET_FORWARD, new Vector3f(0f, -hips, 0f), 0f);
            }
        }
        if (way == Way.OUT && run.hasAuthority()) {
            // off the body as the way starts, left in the seat (Seats.dismountLocation): the way out walks them from
            // there; vanilla's riding is the server's, as Unreal's attachment is
            SeatLibrary.getOut(rider);
        }

        PlayMontageAndWaitTask task = PlayMontageAndWaitTask.playMontageAndWait(
                run,
                way == Way.IN ? "Seat Get In" : "Seat Get Out",
                plan.transition().riderMontage(way).ref(),
                1f,
                "",
                true,
                0f,
                false,
                run.system().owner(),
                true,
                0,
                MoveMixMode.OVERRIDE_ALL,
                RootMotionTurn.MOVER_SETTING);
        if (way == Way.IN) {
            // The way in holds its last frame (it does not blend out by itself): what would show under it as it did is
            // the rider standing, until the server's word that they sit arrives. The server seats them here, and the
            // run ends a tick later (see seat), which stops the montage on every machine
            task.onNotifyBegin.add(event -> {
                if (SEATED.equals(event.notifyName()) && run.hasAuthority()) {
                    seat(run, rider);
                }
            });
            task.onCompleted.add(event -> {
                if (run.hasAuthority()) {
                    seat(run, rider);
                }
            });
        } else {
            task.onBlendOut.add(event -> run.end(false));
            task.onCompleted.add(event -> run.end(false));
        }
        task.onInterrupted.add(event -> run.end(true));
        task.onCancelled.add(event -> run.end(true));
        run.beginTask(task);
        run.beginTask(new AbilityTask() {
            // given up where it is, on each side; and ended the tick after the server seats the rider
            @Override
            public boolean isTickingTask() {
                return true;
            }

            @Override
            public void tickTask(float deltaSeconds) {
                if (run.hasEnded()) {
                    return;
                }
                if (seatedAt >= 0L) {
                    // by the game's clock, not a timer of the tree's: seated by a notify the rider's travel hands on
                    // before its tree ticks, a next-tick timer came due in the tick they sat in
                    if (rider.level().getGameTime() > seatedAt) {
                        run.end(false);
                    }
                } else if (!stillOn(rider)) {
                    run.end(true);
                }
            }

            @Override
            public void cancel() {}
        });
    }

    /**
     * On the server, at the end of the way in: the rider on the body, in the seat kept for them; given up if not.
     *
     * <p>The run ends a tick after they are seated, not as they are: the clients are told of the riding by vanilla at
     * the start of the server's next tick, and of the run's end (which lets the held montage go, and gravity back) as
     * it ends. Ended at once, the end came first, and every client showed the rider standing up beside the seat for a
     * tick before it heard they sat.
     *
     * <p>The seat is theirs as they sit, not kept for them that tick: a rider in a kept seat steers nothing and is got
     * off back into it.
     */
    private void seat(AbilityActivation run, Entity rider) {
        if (run.hasEnded() || seatedAt >= 0L) {
            return;
        }
        // seated meanwhile by something else (a script, say), in this seat, is seated all the same
        boolean there = rider.getVehicle() == body && Seats.seatOf(body, rider) == seat;
        if (!stillOn(rider) || !(there || SeatLibrary.getIn(rider, body, seat))) {
            run.end(true);
            return;
        }
        seat.release(rider.getId());
        seatedAt = rider.level().getGameTime();
    }

    /**
     * Whether the way still has somewhere to go: the body and its seat there, the rider alive and by the body. By the
     * body where the tick began too: a rider moved by the server is carried by the way's warp before this is asked, and
     * one taken away in a warp window would be pulled back by the time the body is measured from.
     */
    private boolean stillOn(Entity rider) {
        if (body == null || body.isRemoved() || seat == null || !seat.isActive() || !rider.isAlive()) {
            return false;
        }
        AABB box = body.getBoundingBox();
        double far = TAKEN_AWAY * TAKEN_AWAY;
        return box.distanceToSqr(rider.position()) <= far
                && box.distanceToSqr(new Vec3(rider.xo, rider.yo, rider.zo)) <= far;
    }

    /** The rider's gravity, which the way turns off; null for one that is no living entity, which walks no way. */
    @Nullable
    private static AttributeInstance gravity(Entity rider) {
        return rider instanceof LivingEntity living ? living.getAttribute(Attributes.GRAVITY) : null;
    }

    @Override
    public void onEnd(AbilityActivation run, boolean cancelled) {
        Entity rider = run.getAvatarActorFromActorInfo();
        if (!began || rider == null) {
            return;
        }
        began = false;
        MotionWarpingComponent warping = ESEntityRuntime.find(rider, MotionWarpingComponent.class);
        if (warping != null) {
            warping.removeWarpTargets(List.of(AT_ENTRY, IN_SEAT));
        }
        AttributeInstance gravity = gravity(rider);
        if (gravity != null) {
            gravity.removeModifier(NO_GRAVITY.id());
        }
        if (seat != null) {
            seat.release(rider.getId());
        }
        if (body != null) {
            DriverComponent.letThroughUntilClear(rider, body);
        }
    }
}
