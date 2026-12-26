package com.lowdragmc.esexamples.ai_playground.claw.rules;

import com.lowdragmc.esexamples.ai_playground.claw.sim.Cabinet;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Crane;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Moment;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyBody;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Tuning;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The whole game, a tick at a time and without a level round it: the machine, its heap, the round, what Clutch feels, what
 * happens in between. Whoever runs it hands in the keys, takes out the prizes and sends on the frames.
 */
public final class Arcade implements AutoCloseable {
    /** Toys in the heap; fewer when the Big One has to find room. */
    public static final int HEAP = 17;
    private static final int HEAP_WITH_BIG = 12;
    private static final int POUR_EVERY = 5;
    /** Keys that came in too fast are caught up with from here on. */
    private static final int MOST_WAITING = 4;
    /** Ticks without keys after which nobody holds any. */
    private static final int SILENT_MOST = 10;
    private static final float NUDGE_PUSH = 11f;
    private static final int NUDGE_TICKS = 3;
    /** Of 1, at which it tilts. */
    private static final float NUDGE_TILT = 0.36f;
    private static final float TILT_FADES = 0.006f;
    /** The first happening comes with this try, and then one every other. */
    private static final int HAPPENS_FROM = 3;
    private static final int HAPPENS_EVERY = 2;
    private static final int CAPSULE_COINS = 3;
    private static final int CAPSULE_ALONE = 8;
    private static final int SETTLES = 24;
    /** What was lifted by less than this was only touched, blocks. */
    private static final double RAISED = 0.12;
    /** For so many ticks with somebody there the round waits for a prize outside: it may lie where nobody comes, or be kept. */
    static final int WAITS = 60 * 20;

    /** The driver's keys of one of their ticks. */
    public record Keys(int number, float right, float back, boolean pressed) {
    }

    public final Cabinet cabinet;
    public final Program program;
    public final Round round = new Round();
    public final Clutch clutch = new Clutch();
    public final Cheer cheer = new Cheer();
    private final Random random;
    private final Deque<Keys> keys = new ArrayDeque<>();
    private Keys held = new Keys(0, 0f, 0f, false);
    private final List<Frame.Note> notes = new ArrayList<>();
    private final List<ToyKind> prizes = new ArrayList<>();
    private final List<ToyKind> haul = new ArrayList<>();
    private final Deque<Happening> bag = new ArrayDeque<>();
    private Happening happening = Happening.NONE;
    private final Set<Integer> moving = new HashSet<>();
    private final Set<Integer> inClaw = new HashSet<>();
    private final Set<Integer> gone = new HashSet<>();
    private int silent;
    private int tick;
    /** The toy in the claw, and the one that was. */
    private int holding = -1;
    private int wasHolding = -1;
    /** How high that was when the claw took it, and how much higher it has been since. */
    private double takenAt;
    private double raised;
    /** Whether something slipped out in this try. */
    private boolean slipped;
    private int poured;
    private float tilt;
    private int calm;
    private final Vector3d lastHead = new Vector3d();
    /** Null: the next frame has the crane in it, whatever it does. */
    @Nullable
    private Phase lastPhase = Phase.IDLE;
    private List<ToyKind> loose = List.of();
    /** Ticks the round has waited for a prize outside, without coins and with the Big One won. */
    private int waitsForCoins;
    private int waitsForBig;
    private int slurps;
    private boolean hadBig;
    /** How many times it has had the Big One and lost it. */
    private int bigLost;

    public Arcade(Tuning tuning, long seed) {
        random = new Random(seed);
        cabinet = new Cabinet(tuning);
        program = new Program(cabinet);
    }

    // ---- what comes in -------------------------------------------------------------------------

    /** The driver's keys, in the order they were held. */
    public void keys(Keys next) {
        if (keys.size() < 40 && next.number > (keys.isEmpty() ? held.number : keys.getLast().number)) {
            keys.add(next);
        }
    }

    /** Somebody else is at the levers, whose ticks count from their own beginning. */
    public void newDriver() {
        keys.clear();
        held = new Keys(0, 0f, 0f, false);
        // the new one is told: by the last one's count their own keys would be long played
        lastPhase = null;
    }

    /** Somebody shakes the machine that way. */
    public void nudge(float x, float z) {
        if (program.phase() == Phase.SULK) {
            return;
        }
        float length = Math.max(0.01f, (float) Math.sqrt(x * x + z * z));
        cabinet.shake(x / length * NUDGE_PUSH, z / length * NUDGE_PUSH, NUDGE_TICKS);
        tilt += NUDGE_TILT;
        calm = 0;
        if (tilt >= 1f) {
            tilt = 0f;
            note(Moment.TILT, 0);
            cheer.end();
            program.sulk();
        } else {
            note(Moment.NUDGE, Math.round(tilt * 100));
        }
    }

    /** Somebody claps to a beat. Only the first clap to each is answered, or who claps on and on would fill everybody's ears. */
    public void clap(int beat, float beside) {
        if (!cheer.takes(tick, beat)) {
            return;
        }
        boolean good = cheer.clap(tick, beat, beside);
        note(good ? Moment.CLAP : Moment.MISCLAP, Math.round(cheer.spirit() * 100));
    }

    /** Lets a toy out of the flap that nobody has won, for tests. */
    public void gives(ToyKind kind) {
        prizes.add(kind);
    }

    /** Puts a prize on the shelf. */
    public boolean place(ToyKind kind) {
        if (!round.place(kind)) {
            return false;
        }
        waitsForCoins = 0;
        note(Moment.PLACED, kind.index());
        clutch.won();
        if (round.state() == Round.State.WON) {
            note(Moment.FULL, 0);
        }
        return true;
    }

    public boolean sell(ToyKind kind) {
        int pays = round.sell(kind);
        if (pays > 0) {
            note(Moment.SOLD, kind.index());
            note(Moment.PAID, pays);
        }
        return pays > 0;
    }

    /** A new round, with the heap as it lies; the Big One leaves. */
    public void anew() {
        round.load(Round.COINS, 0, 0, 0, 0, Round.State.PLAYING);
        for (ToyBody toy : List.copyOf(cabinet.toys())) {
            if (toy.kind.big() || toy.kind.special()) {
                takeOut(toy);
            }
        }
        haul.clear();
        bag.clear();
        bigLost = 0;
        end();
        note(Moment.ANEW, 0);
    }

    /** The prizes that lie about outside, which may still bring coins or fill the shelf. */
    public void loosePrizes(List<ToyKind> kinds) {
        loose = kinds;
    }

    // ---- what goes out -------------------------------------------------------------------------

    /** What fell through the chute since this was last asked. */
    public List<ToyKind> takePrizes() {
        List<ToyKind> out = List.copyOf(prizes);
        prizes.clear();
        return out;
    }

    public Happening happening() {
        return happening;
    }

    public int tick() {
        return tick;
    }

    /** 0 to 1, where it tilts. */
    public float tilt() {
        return tilt;
    }

    /** How set it is on the Big One: the times it has lost it, as far as they count. */
    public int resolve() {
        return Math.min(bigLost, Cheer.RESOLVED);
    }

    /** Whether nothing moves and nobody plays: a tick may be left out. */
    public boolean isAsleep() {
        return calm > 60;
    }

    // ---- a tick --------------------------------------------------------------------------------

    public void tick(boolean visited) {
        tick++;
        boolean moves = takeKeys();
        boolean pressed = held.pressed;
        if (program.phase() == Phase.IDLE && pressed) {
            start();
            pressed = false;
        }
        waits(visited);
        Phase before = program.phase();
        cheer.tick();
        cabinet.crane.strength(cheer.strength());
        if (isAsleep() && program.phase() == Phase.IDLE && !needsToys() && !isBroke()) {
            clutch.tick(Phase.IDLE, -1, -1, visited);
            return;
        }
        program.tick(held.right, held.back, pressed, moves);
        held = new Keys(held.number, held.right, held.back, false);
        follow(before, program.phase());
        for (ToyBody toy : cabinet.fallen()) {
            falls(toy);
        }
        if (cabinet.slurps() > slurps) {
            slurps = cabinet.slurps();
            note(Moment.SLURP, 0);
        }
        look(visited);
        tilt = Math.max(0f, tilt - TILT_FADES);
        if (program.phase() == Phase.IDLE) {
            idle();
        }
        boolean still = program.phase() == Phase.IDLE && cabinet.toys().stream().noneMatch(ToyBody::isAwake)
                && cabinet.crane.head().linearVelocity(new Vector3f()).length() < 0.02f * cabinet.tuning.scale;
        calm = still ? calm + 1 : 0;
    }

    /**
     * One tick of the driver's keys. Without any the carriage waits for them: it moves a tick for each of theirs, so it
     * comes to the very place they saw it come to. Only after a while it is as if they had let go.
     *
     * @return whether the carriage moves
     */
    private boolean takeKeys() {
        boolean pressed = held.pressed;
        boolean more = keys.size() > MOST_WAITING;
        if (keys.isEmpty()) {
            silent++;
            if (silent > SILENT_MOST) {
                held = new Keys(held.number, 0f, 0f, pressed);
            }
            return silent > SILENT_MOST;
        }
        silent = 0;
        held = keys.poll();
        if (more && !held.pressed) {
            Program.drive(cabinet.crane.rail, program.phase(), program.ticks(), held.right, held.back, cabinet.tuning);
            held = keys.poll();
        }
        if (pressed && !held.pressed) {
            held = new Keys(held.number, held.right, held.back, true);
        }
        if (held.pressed) {
            calm = 0;
        }
        return true;
    }

    private void start() {
        // from the same place for the server as for the driver's client, which runs ahead from there
        if (!cabinet.crane.rail.isAt(Machine.HOME_X, Machine.HOME_Z) || !round.insert()) {
            return;
        }
        program.start();
        slipped = false;
        haul.clear();
        note(Moment.COIN, round.coins());
        if (round.tries() >= HAPPENS_FROM && (round.tries() - HAPPENS_FROM) % HAPPENS_EVERY == 0 && !round.bigIsDue()) {
            begin();
        }
    }

    private void begin() {
        if (bag.isEmpty()) {
            List<Happening> all = new ArrayList<>(List.of(Happening.SLIPPERY, Happening.MAGNET, Happening.TURNTABLE, Happening.CAPSULE));
            Collections.shuffle(all, random);
            bag.addAll(all);
        }
        begin(bag.poll());
    }

    /** Something is different from now on, until the try is over. */
    public void begin(Happening next) {
        end();
        happening = next;
        switch (happening) {
            case SLIPPERY -> cabinet.grip(0.3f);
            case MAGNET -> cabinet.magnet(26f);
            case TURNTABLE -> cabinet.turntable(0.3f);
            case CAPSULE -> pour(ToyTable.kind("capsule"));
            default -> {
            }
        }
        note(Moment.HAPPENING, happening.ordinal());
    }

    private void end() {
        if (happening == Happening.NONE) {
            return;
        }
        happening = Happening.NONE;
        cabinet.grip(1f);
        cabinet.magnet(0f);
        cabinet.turntable(0f);
        note(Moment.HAPPENING, 0);
    }

    /** What the machine's own steps mean. */
    private void follow(Phase before, Phase now) {
        holding = -1;
        inClaw.clear();
        if (now == Phase.CLOSE || now == Phase.LIFT || now == Phase.CARRY) {
            grips(now);
        }
        if (before == now) {
            return;
        }
        switch (now) {
            case LOWER -> note(Moment.DROP, 0);
            case CLOSE -> note(Moment.CLOSE, 0);
            case LIFT -> {
                ToyBody big = big();
                boolean has = big != null && cabinet.fingersOn(big) > 0;
                program.pace(has ? 0.55f : 1f);
                hadBig = has;
                if (has) {
                    cheer.begin(tick, bigLost);
                }
            }
            case CARRY -> {
                if (holding < 0) {
                    if (!slipped) {
                        note(Moment.EMPTY, 0);
                        clutch.empty();
                    }
                } else {
                    note(Moment.GRIPPED, holding);
                }
            }
            case OPEN -> {
                cheer.end();
                note(Moment.RELEASE, 0);
            }
            case IDLE -> {
                cheer.end();
                if (hadBig && big() != null) {
                    bigLost++;
                }
                hadBig = false;
            }
            default -> {
            }
        }
    }

    /** What is in the claw: the nearest of all its fingers touch. */
    private void grips(Phase now) {
        Vector3d head = cabinet.crane.position(new Vector3d());
        Vector3d at = new Vector3d();
        double nearest = Double.MAX_VALUE;
        boolean grasped = false;
        for (ToyBody toy : cabinet.toys()) {
            double far = toy.position(0, at).distance(head);
            double reach = toy.kind.big() ? 0.7 : 0.6;
            if (far > reach || at.y > head.y || !toy.isAwake()) {
                continue;
            }
            // between the fingers it touches none for a moment, and is not lost for that
            grasped = true;
            if (cabinet.fingersOn(toy) > 0) {
                inClaw.add(toy.id);
                if (far < nearest) {
                    nearest = far;
                    holding = toy.id;
                }
            }
        }
        if (now == Phase.CLOSE) {
            holding = -1;
            wasHolding = -1;
            return;
        }
        ToyBody big = cheer.isOn() ? big() : null;
        if (big != null && !inClaw.contains(big.id) && big.position(0, at).distance(head) > 0.7) {
            loses(big.id, true);
        } else if (holding >= 0) {
            double high = cabinet.toy(holding).position(0, at).y;
            if (holding != wasHolding) {
                takenAt = high;
                raised = 0;
            }
            raised = Math.max(raised, high - takenAt);
            wasHolding = holding;
        } else if (wasHolding >= 0 && !grasped) {
            // what it had hardly raised it never had
            loses(wasHolding, now == Phase.CARRY || raised > RAISED);
        }
    }

    @Nullable
    private ToyBody big() {
        return cabinet.toys().stream().filter(toy -> toy.kind.big()).findFirst().orElse(null);
    }

    /** What it held is out of its fingers again. */
    private void loses(int toy, boolean told) {
        if (told) {
            note(Moment.SLIPPED, toy);
            clutch.lost(toy);
            slipped = true;
        }
        wasHolding = -1;
        cheer.end();
        // with nothing in it, it goes up as fast as ever
        program.pace(1f);
    }

    private void falls(ToyBody toy) {
        takeOut(toy);
        note(Moment.WON, toy.kind.index());
        clutch.won();
        if (toy.kind.special()) {
            surprise();
            return;
        }
        if (toy.kind.big()) {
            waitsForBig = 0;
        }
        int pays = toy.kind.value();
        haul.add(toy.kind);
        if (haul.size() > 1) {
            // all count double: with the second the first one's share is made good
            pays = 2 * pays + (haul.size() == 2 ? haul.getFirst().value() : 0);
            note(Moment.DOUBLE, haul.size());
        }
        round.won(pays, haul);
        note(Moment.PAID, pays);
        prizes.add(toy.kind);
    }

    /** The capsule holds a toy one has not got, and coins. */
    private void surprise() {
        List<ToyKind> missing = ToyTable.kinds().stream()
                .filter(kind -> !kind.special() && !kind.big() && !round.stands(kind)).toList();
        int coins = missing.isEmpty() ? CAPSULE_ALONE : CAPSULE_COINS;
        if (!missing.isEmpty()) {
            prizes.add(missing.get(random.nextInt(missing.size())));
        }
        round.pay(coins);
        note(Moment.SURPRISE, coins);
    }

    private void takeOut(ToyBody toy) {
        cabinet.remove(toy);
        moving.remove(toy.id);
        gone.add(toy.id);
    }

    private void look(boolean visited) {
        int under = -1;
        double highest = -1;
        Vector3d head = cabinet.crane.position(new Vector3d());
        Vector3d at = new Vector3d();
        for (ToyBody toy : cabinet.toys()) {
            for (int i = 0; i < toy.parts(); i++) {
                toy.position(i, at);
                if (at.y > highest && at.y < head.y && Math.hypot(at.x - head.x, at.z - head.z) < 0.17) {
                    highest = at.y;
                    under = toy.id;
                }
            }
        }
        clutch.tick(program.phase(), under, holding, visited);
    }

    /** Counts for how long nothing has come of the prizes outside, while somebody is there who could see to them. */
    private void waits(boolean visited) {
        if (round.coins() > 0 || program.phase() != Phase.IDLE) {
            waitsForCoins = 0;
        } else if (visited) {
            waitsForCoins++;
        }
        if (!isBigOutside()) {
            waitsForBig = 0;
        } else if (visited) {
            waitsForBig++;
        }
    }

    private boolean isBigOutside() {
        return loose.stream().anyMatch(ToyKind::big) || prizes.stream().anyMatch(ToyKind::big);
    }

    /** Without coins, and it has not been said yet. */
    private boolean isBroke() {
        return round.coins() == 0 && round.state() == Round.State.PLAYING
                && (loose.isEmpty() && prizes.isEmpty() || waitsForCoins > WAITS);
    }

    private void idle() {
        if (program.ticks() == SETTLES) {
            end();
        }
        if (program.ticks() >= SETTLES && isBroke()
                && cabinet.toys().stream().noneMatch(toy -> toy.position(0, new Vector3d()).y < -0.05)) {
            round.checkBroke(false);
            note(Moment.BROKE, 0);
        }
        if (needsToys() && tick - poured >= POUR_EVERY) {
            if (bigMayCome() && cabinet.toys().size() >= HEAP_WITH_BIG - 1) {
                pour(ToyTable.big());
                note(Moment.BIG, 0);
            } else {
                pour(nextKind());
            }
        }
    }

    private boolean needsToys() {
        return cabinet.toys().size() < (round.standing() >= ToyTable.ON_SHELF - 2 ? HEAP_WITH_BIG : HEAP) || bigMayCome();
    }

    private boolean bigMayCome() {
        return round.bigIsDue() && big() == null && (!isBigOutside() || waitsForBig > WAITS);
    }

    /** One that is missing on the shelf and in the heap before all others, else about the one there are fewest of. */
    private ToyKind nextKind() {
        ToyKind best = null;
        double least = Double.MAX_VALUE;
        for (ToyKind kind : ToyTable.kinds()) {
            if (!kind.big() && !kind.special()) {
                long there = cabinet.toys().stream().filter(toy -> toy.kind == kind).count();
                double rank = there + (there == 0 && !round.stands(kind) ? -9 : 0) + random.nextDouble() * 1.5;
                if (rank < least) {
                    least = rank;
                    best = kind;
                }
            }
        }
        return best;
    }

    private void pour(ToyKind kind) {
        poured = tick;
        calm = 0;
        double x = random.nextDouble() * 1.1 - 0.55;
        double z = random.nextDouble() * 1.1 - 0.55;
        if (kind.big() || Machine.overChute(x - 0.25, z + 0.25)) {
            x = 0.25 + random.nextDouble() * 0.2;
            z = -0.25 - random.nextDouble() * 0.2;
        }
        cabinet.pour(kind, x, z, new Quaternionf().rotationYXZ(random.nextFloat() * 6.28f,
                kind.big() ? 0f : (random.nextFloat() - 0.5f) * 2.4f, 0f));
        note(Moment.REFILL, kind.index());
    }

    private void note(Moment moment, int number) {
        notes.add(new Frame.Note(moment, Math.max(0, number)));
    }

    // ---- what the clients are shown ------------------------------------------------------------

    /** What is new since the last tick; {@code full} for one who has seen nothing yet. */
    public Frame frame(boolean full) {
        Frame frame = new Frame();
        frame.tick = tick;
        frame.full = full;
        Crane crane = cabinet.crane;
        Vector3d head = crane.position(new Vector3d());
        if (full || head.distance(lastHead) > 1e-4 || program.phase() != lastPhase || program.phase() != Phase.IDLE) {
            frame.hasCrane = true;
            frame.phase = program.phase();
            frame.phaseTicks = program.ticks();
            frame.played = held.number;
            frame.rail.set(crane.rail);
            frame.cable = crane.cable();
            frame.head.set(head);
            crane.rotation(frame.headTurn);
            for (int i = 0; i < Crane.FINGERS; i++) {
                frame.fingers[i] = crane.opening(i);
            }
        }
        for (ToyBody toy : cabinet.toys()) {
            if (full || toy.isAwake() || moving.contains(toy.id)) {
                frame.toys.add(new Frame.Toy(toy.id, inClaw.contains(toy.id), new ToyPose(toy.kind).set(toy)));
            }
        }
        if (!full) {
            lastHead.set(head);
            lastPhase = program.phase();
            moving.clear();
            cabinet.toys().stream().filter(ToyBody::isAwake).forEach(toy -> moving.add(toy.id));
            frame.gone.addAll(gone);
            gone.clear();
            frame.notes.addAll(notes);
            notes.clear();
        }
        return frame;
    }

    @Override
    public void close() {
        cabinet.close();
    }
}
