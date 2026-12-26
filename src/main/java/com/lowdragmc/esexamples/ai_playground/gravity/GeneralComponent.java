package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The General: a jar as tall as three, who leads the last wave. No gun hurts them, only falling does, and the third fall
 * breaks them. The first time any turn will do. After that they hold on to the ground when the room turns, unless both
 * hands are busy: whoever wants them down has to turn it while they strike, or shake them off with a burst.
 */
public final class GeneralComponent extends FoeComponent {

    public static final String TYPE = "es_examples_gravity:general";

    public static final float HEIGHT = 4.6f;
    public static final float RADIUS = 1.05f;

    /** How long each of its acts takes, ticks, and when in it the blow falls: as long as its clips. */
    private static final int LAND = 26;
    private static final int ROAR = 48;
    private static final int SLAM = 50;
    private static final int SLAM_HITS = 22;
    private static final int SWEEP = 38;
    private static final int SWEEP_HITS = 16;
    private static final int SPEW = 44;
    private static final int SPEW_OUT = 19;
    private static final int CRASH = 80;
    private static final int BURST = 44;
    /** How long it can hold on. */
    private static final int HOLD = 52;

    /** How far the ring of a slam runs, and how much of that in a tick. */
    public static final float RING = 13f;
    public static final float RING_SPEED = 0.6f;
    private static final float RING_HARM = 22f;
    private static final float SWEEP_REACH = 4.6f;
    /** From one of its spews to the next, and with how many about it has enough. */
    private static final int SPEW_AGAIN = 200;
    private static final int ENOUGH = 7;

    /** A ring that runs out over a side. */
    private static final class Ring {
        final Vector3d middle;
        final Side side;
        final Set<KitComponent> hit = new HashSet<>();
        float reach = 0.8f;

        Ring(Vector3d middle, Side side) {
            this.middle = middle;
            this.side = side;
        }
    }

    private int cracks;

    @Nullable
    private transient Side pulledTo;
    /** Ticks since it began what it does. */
    private transient int clock;
    private transient int rest;
    private transient int spewIn = SPEW_AGAIN / 2;
    private transient float falling;
    /** Falls because it let go, or was thrown in here: it lands as it meant to. */
    private transient boolean ready = true;
    private transient boolean entered;
    private final transient Vector3f facing = new Vector3f(0f, 0f, 1f);
    private final transient List<Ring> rings = new ArrayList<>();

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public FoeKind kind() {
        return FoeKind.GENERAL;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(GeneralComponent.class).varInt("cracks", ESStateField.NET, g -> g.cracks, (g, v) -> g.cracks = v);
    }

    /** How often it has fallen. */
    public int cracks() {
        return cracks;
    }

    @Override
    public void hurt(float damage, Harm.Cause cause, @Nullable ServerPlayer by) {
        if (round == null || !isThere()) {
            return;
        }
        if (damage == Float.MAX_VALUE) {
            super.hurt(damage, cause, by);
            return;
        }
        Vector3d at = middle();
        round.arena().cue(Cue.GLANCED, at, at, hostEntity(), damage);
        if (act() == Act.HOLD && cause != Harm.Cause.SHOT && damage > 25f) {
            // shaken off
            letGo(false);
        }
    }

    private void begin(Act act) {
        act(act);
        clock = 0;
    }

    @Override
    protected void hunt(@Nullable KitComponent prey) {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        if (mover == null) {
            return;
        }
        clock++;
        spread();
        boolean stands = mover instanceof CharacterMovementComponent character && character.isOnGround();
        turn(mover, stands);
        if (act() == Act.HOLD) {
            if (clock >= HOLD) {
                letGo(true);
            }
            return;
        }
        Vector3f down = new Vector3f(round.down().down());
        if (!stands) {
            falling = Math.max(0f, velocity().dot(down));
            if (falling > 8f && act() != Act.FALL) {
                begin(Act.FALL);
            }
            return;
        }
        if (act() == Act.FALL) {
            landed();
            return;
        }
        rest--;
        spewIn--;
        Vector3f way = prey == null ? new Vector3f() : Reach.way(middle(), Mark.over(prey.hostEntity(), 1));
        way.fma(-way.dot(down), down);
        float distance = way.length();
        if (distance > 0.01f) {
            way.div(distance);
        }
        switch (act()) {
            case LAND -> after(LAND, entered ? Act.HUNT : Act.ROAR);
            case ROAR -> {
                entered = true;
                look(mover, way);
                after(ROAR, Act.HUNT);
            }
            case CRASH -> after(CRASH, Act.ROAR);
            case BURST -> {
                if (clock >= BURST) {
                    die(Harm.Cause.FALL, round.turnedBy());
                }
            }
            case SLAM -> {
                if (clock < SLAM_HITS - 6) {
                    look(mover, way);
                } else if (clock == SLAM_HITS) {
                    slam();
                }
                after(SLAM, Act.HUNT);
            }
            case SWEEP -> {
                if (clock < SWEEP_HITS - 5) {
                    look(mover, way);
                } else if (clock == SWEEP_HITS) {
                    sweep();
                }
                after(SWEEP, Act.HUNT);
            }
            case SPEW -> {
                if (clock == SPEW_OUT) {
                    Vector3d mouth = Mark.over(hostEntity(), HEIGHT);
                    round.arena().cue(Cue.SPEW, mouth, mouth, hostEntity(), 0f);
                    round.spew(mouth, new Vector3f(facing).cross(down));
                }
                after(SPEW, Act.HUNT);
            }
            default -> choose(mover, prey, way, distance);
        }
    }

    /** Goes over to {@code next} once it has done what it does for {@code ticks}. */
    private void after(int ticks, Act next) {
        if (clock >= ticks) {
            if (next == Act.ROAR) {
                Vector3d at = Mark.over(hostEntity(), HEIGHT);
                round.arena().cue(Cue.ROAR, at, at, hostEntity(), 0f);
            }
            rest = kind().interval() + round.random().nextInt(10);
            begin(next);
        }
    }

    private void choose(MovementComponent mover, @Nullable KitComponent prey, Vector3f way, float distance) {
        if (prey == null) {
            return;
        }
        if (rest <= 0) {
            if (spewIn <= 0 && round.foes().size() < ENOUGH) {
                spewIn = SPEW_AGAIN;
                strike(Act.SPEW);
            } else if (distance < SWEEP_REACH - 0.6f) {
                strike(Act.SWEEP);
            } else if (distance < RING - 1f) {
                strike(Act.SLAM);
            }
            if (act() != Act.HUNT) {
                return;
            }
        }
        look(mover, way);
        if (distance > 2.8f) {
            mover.addInputVector(way);
        }
    }

    private void strike(Act act) {
        begin(act);
        Vector3d at = middle();
        round.arena().cue(Cue.WINDUP, at, at, hostEntity(), act.ordinal());
    }

    private void look(MovementComponent mover, Vector3f way) {
        if (way.lengthSquared() > 0.5f) {
            facing.set(way);
            mover.setOrientationIntent(way);
        }
    }

    // ---- the room turns under it

    private void turn(MovementComponent mover, boolean stands) {
        if (pulledTo == round.down()) {
            if (act() == Act.HOLD) {
                // back to where it was
                begin(Act.LAND);
            }
            return;
        }
        boolean busy = switch (act()) {
            case SLAM, SWEEP, SPEW -> true;
            default -> false;
        };
        if (pulledTo != null && cracks > 0 && stands && !busy && act() != Act.BURST) {
            if (act() != Act.HOLD) {
                begin(Act.HOLD);
                Vector3d at = middle();
                round.arena().cue(Cue.HELD_ON, at, at, hostEntity(), 0f);
            }
            return;
        }
        if (act() != Act.HOLD) {
            // it was thrown into the room, and otherwise it was thrown off its feet
            ready = pulledTo == null || act() == Act.CRASH || act() == Act.FALL && ready;
            pull(mover);
        }
    }

    /** It lets go of the old ground: as it means to, and then nothing happens to it, or not. */
    private void letGo(boolean onPurpose) {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        ready = onPurpose;
        begin(Act.FALL);
        if (mover != null) {
            pull(mover);
        }
    }

    private void pull(MovementComponent mover) {
        mover.setGravityOverride(true, round.gravity());
        pulledTo = round.down();
        falling = 0f;
    }

    private void landed() {
        float speed = falling;
        falling = 0f;
        Vector3d at = Mark.over(hostEntity(), 0);
        boolean cracks = !ready && Harm.landing(kind(), speed) > 0f;
        ready = false;
        round.arena().cue(Cue.SLAM, at, at, hostEntity(), -1f);
        if (!cracks) {
            begin(Act.LAND);
        } else {
            crack();
        }
    }

    /** One crack more, as a hard fall gives it. */
    public void crack() {
        cracks++;
        markStateDirty();
        round.arena().cue(Cue.CRACKED, middle(), Mark.over(hostEntity(), 0), hostEntity(), cracks);
        begin(cracks >= kind().health() ? Act.BURST : Act.CRASH);
    }

    // ---- what it does to the players

    private void slam() {
        Vector3d at = Mark.over(hostEntity(), 0).add(new Vector3d(facing).mul(1.6));
        rings.add(new Ring(at, round.down()));
        round.arena().cue(Cue.SLAM, at, at, hostEntity(), round.down().ordinal());
    }

    /** The rings run on. They harm who stands on their side and does not jump over them. */
    private void spread() {
        rings.removeIf(ring -> {
            ring.reach += RING_SPEED;
            for (KitComponent kit : round.kits()) {
                Vector3d feet = Mark.over(kit.hostEntity(), 0);
                double high = Room.over(ring.side, round.arena().toRoom(feet));
                if (kit.isUp() && high < 0.55 && !ring.hit.contains(kit) && isAt(ring, feet)) {
                    ring.hit.add(kit);
                    kit.hurt(RING_HARM, ring.middle);
                    kit.throwUp(new Vector3f(ring.side.up()).mul(9f));
                }
            }
            for (LooseComponent loose : round.loose(ring.middle, ring.reach + 1f)) {
                if (isAt(ring, loose.feet()) && Room.over(ring.side, round.arena().toRoom(loose.feet())) < 1.2) {
                    loose.push(Reach.way(ring.middle, loose.feet()).normalize(2f).add(new Vector3f(ring.side.up()).mul(4.5f)));
                }
            }
            return ring.reach > RING;
        });
    }

    private static boolean isAt(Ring ring, Vector3d at) {
        Vector3f way = Reach.way(ring.middle, at);
        way.fma(-way.dot(ring.side.down()), ring.side.down());
        return Math.abs(way.length() - ring.reach) < RING_SPEED;
    }

    private void sweep() {
        Vector3d at = Mark.over(hostEntity(), 1.6);
        Vector3d before = new Vector3d(facing).mul(2).add(at);
        round.arena().cue(Cue.SWEEP, at, before, hostEntity(), 0f);
        for (KitComponent kit : round.kits()) {
            Vector3f way = Reach.way(at, Mark.over(kit.hostEntity(), 1));
            float distance = way.length();
            if (kit.isUp() && distance < SWEEP_REACH && way.dot(facing) > -0.3f * distance) {
                kit.hurt(kind().damage(), at);
                kit.throwUp(way.normalize(11f).add(new Vector3f(round.down().up()).mul(5f)));
            }
        }
        for (LooseComponent loose : round.loose(at, SWEEP_REACH)) {
            loose.push(Reach.way(at, loose.feet()).normalize(12f).add(new Vector3f(round.down().up()).mul(4f)));
        }
    }

    @Override
    Vector3f velocity() {
        MovementComponent mover = ESEntityRuntime.drivingMover(hostEntity());
        return mover == null ? new Vector3f() : mover.velocity(new Vector3f());
    }

    /** Nothing throws it but the room. */
    @Override
    void push(Vector3f change) {}

    @Override
    public Vector3d feet() {
        return Mark.over(hostEntity(), RADIUS);
    }

    @Override
    public Vector3d head() {
        return Mark.over(hostEntity(), HEIGHT - RADIUS);
    }

    @Override
    public float radius() {
        return RADIUS;
    }
}
