package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.client.Playback.CranePose;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade.Keys;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Cabinet;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Crane;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Rail;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Tuning;
import java.util.ArrayDeque;
import java.util.Deque;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The claw as the one who steers it sees it: at once, however far the server is. While it is steered and until it has come
 * down, a claw of this client's own, over an empty floor, does what the keys say. The server's does the same for each of
 * those keys, so it stops at the same place, and then the picture goes over to the server's.
 */
final class Driver implements AutoCloseable {

    /** Seconds in which the picture goes over. */
    private static final float OVER = 0.3f;
    /** A machine that waits does not answer, and its carriage does not move for older keys than these. */
    private static final int MOST_PENDING = 60;

    /** Of the last keys. It goes on from turn to turn: the server may still get keys of the last turn, and takes no older ones after. */
    private static int number;

    private final Tuning tuning = new Tuning();
    private final Deque<Keys> pending = new ArrayDeque<>();
    private Cabinet cabinet;
    private Program program;
    private int began;
    /** 0: this client's own claw, 1: the server's. */
    private float over = 1f;
    private final Rail ahead = new Rail(Machine.HOME_X, Machine.HOME_Z);
    private final Vector3f railWas = new Vector3f();
    private final Vector3f railNow = new Vector3f();
    private final CranePose was = new CranePose();
    private final CranePose now = new CranePose();
    private boolean first = true;

    /** Whether the claw one sees is this client's own. */
    boolean isAhead() {
        return program != null;
    }

    /** The phase the driver sees. */
    Phase phase(Phase shown) {
        return program != null && over < 0.5f ? program.phase() : shown;
    }

    int ticks() {
        return program == null ? 0 : program.ticks();
    }

    /** One tick of keys. Returns them as they are to be sent. */
    Keys tick(float right, float back, boolean pressed, boolean mayStart, Playback playback) {
        Keys keys = new Keys(++number, Math.round(right * 127) / 127f, Math.round(back * 127) / 127f, pressed);
        pending.add(keys);
        settle(playback);
        boolean presses = pressed;
        if (program == null && pressed && mayStart && playback.latest().phase == Phase.IDLE
                && playback.rail().isAt(Machine.HOME_X, Machine.HOME_Z)) {
            cabinet = new Cabinet(tuning);
            program = new Program(cabinet);
            program.start();
            began = number;
            over = 0f;
            presses = false;
            read(was);
        }
        if (program != null) {
            was.set(now);
            program.tick(keys.right(), keys.back(), presses);
            read(now);
            if (began == number) {
                was.set(now);
            }
        }
        railWas.set(railNow);
        railNow.set(ahead(playback));
        if (first) {
            first = false;
            railWas.set(railNow);
        }
        return keys;
    }

    /** What the server has played is no longer ahead of it. */
    private void settle(Playback playback) {
        Frame latest = playback.latest();
        while (!pending.isEmpty() && (pending.peek().number() <= latest.played || pending.size() > MOST_PENDING)) {
            pending.poll();
        }
        if (program != null && latest.played >= began + 5 && latest.phase == Phase.IDLE) {
            // there was no coin for it, or it has tilted
            drop();
        }
    }

    private Vector3f ahead(Playback playback) {
        if (program != null) {
            Rail rail = cabinet.crane.rail;
            return new Vector3f(rail.x, Machine.RAIL, rail.z);
        }
        ahead.set(playback.rail());
        Frame latest = playback.latest();
        int ticks = latest.phaseTicks;
        for (Keys keys : pending) {
            Program.drive(ahead, latest.phase, ticks++, keys.right(), keys.back(), tuning);
        }
        return new Vector3f(ahead.x, Machine.RAIL, ahead.z);
    }

    private void read(CranePose into) {
        Crane crane = cabinet.crane;
        into.phase = program.phase();
        into.rail.set(crane.rail.x, Machine.RAIL, crane.rail.z);
        into.head.set(crane.position(new Vector3d()));
        crane.rotation(into.turned);
        for (int i = 0; i < Crane.FINGERS; i++) {
            into.fingers[i] = crane.opening(i);
        }
    }

    /**
     * Puts into {@code crane}, which is as the server has it, what the driver sees.
     *
     * @return how far aside what the claw holds has to be shown
     */
    Vector3f frame(CranePose crane, float partialTicks, float seconds) {
        Vector3f shift = new Vector3f(railWas).lerp(railNow, partialTicks).sub(crane.rail);
        crane.rail.add(shift);
        crane.head.add(shift);
        if (program == null) {
            return shift;
        }
        if (crane.phase.ordinal() >= Phase.LOWER.ordinal()) {
            over = Math.min(1f, over + seconds / OVER);
        }
        CranePose own = new CranePose().between(was, now, partialTicks);
        float eased = over * over * (3f - 2f * over);
        Phase phase = over < 0.5f ? own.phase : crane.phase;
        crane.between(own, new CranePose().set(crane), eased);
        crane.phase = phase;
        if (over >= 1f) {
            drop();
        }
        return shift;
    }

    private void drop() {
        if (cabinet != null) {
            cabinet.close();
        }
        cabinet = null;
        program = null;
        over = 1f;
    }

    @Override
    public void close() {
        drop();
    }
}
