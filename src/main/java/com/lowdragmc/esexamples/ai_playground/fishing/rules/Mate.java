package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Angler.Skill;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import java.util.ArrayDeque;
import java.util.Random;
import org.joml.Vector3f;

/** Plays a whole voyage by itself, as well as its skill allows: to see how long one takes, and to have company in a test. */
public final class Mate {

    private final Voyage voyage;
    private final Fisher me;
    private final Random random;
    private final Skill skill;
    private Angler hands;
    /** What it is after, where from, and how it goes about it. */
    private Kind after;
    private final Vector3f spot = new Vector3f();
    private final Vector3f aim = new Vector3f();
    private int waits;
    private int strikesAt = -1;
    private int walks;
    private int swings;
    /** What the oars are to do this tick, if it rows. */
    public int ahead;
    public int turn;

    public Mate(Voyage voyage, Fisher me, Skill skill, Random random) {
        this.voyage = voyage;
        this.me = me;
        this.skill = skill;
        this.random = random;
        hands = new Angler(skill, random);
    }

    private boolean isRower() {
        return me.boat >= 0 && me.seat == 0;
    }

    public void hear(Moment moment) {
        if (moment.type() == Moment.Type.BITE && moment.who() == me.who) {
            strikesAt = voyage.tick + hands.answers();
        }
    }

    public void step() {
        ahead = turn = 0;
        me.pulls = me.gives = false;
        if (me.boat >= 0 && me.seat == 1 && me.tackle.state == Tackle.State.HOME && voyage.isFree(me.boat, 0)) {
            // whoever rowed is gone
            voyage.board(me.who, me.boat, 0);
        }
        if (me.boat < 0) {
            ashore();
        } else if (me.fight != null) {
            hands.watch(me.fight);
            me.pulls = hands.reel;
            me.gives = hands.give;
            look(me.fight.fish, hands.lean * 0.6f);
        } else if (voyage.old.who == me.who) {
            oldOne();
        } else {
            glimpses.clear();
            hands = me.tackle.state == Tackle.State.SWIMS ? hands : new Angler(skill, random);
            fish();
        }
        if (isRower() && voyage.old.boat == me.boat && voyage.old.isOn()) {
            steersAway();
        }
    }

    private void look(Vector3f at, float beside) {
        float wants = (float) Math.atan2(at.x - me.eye.x, at.z - me.eye.z) + beside;
        me.yaw += Math.clamp(Sea.wrap(wants - me.yaw), -0.3f, 0.3f);
        me.pitch = -0.1f;
    }

    private void ashore() {
        me.eye.set(Bottle.COUNTER.x, Bottle.DECK + 1.6f, Bottle.COUNTER.z);
        // the way there, and the way back
        if (++walks == 60) {
            voyage.weigh(me.who);
            for (int i = 0; i < Voyage.STEPS; i++) {
                for (Ware ware : new Ware[] {Ware.REEL, Ware.LINE, Ware.LAMP}) {
                    if (voyage.wares[ware.ordinal()] <= i) {
                        voyage.buy(me.who, ware);
                    }
                }
            }
        }
        if (walks >= 120) {
            walks = 0;
            after = null;
            if (!voyage.board(me.who, me.who / 2, me.who % 2)) {
                voyage.board(me.who, 1 - me.who / 2, me.who % 2);
            }
        }
    }

    private int priceNext() {
        int least = 999;
        for (int step : voyage.wares) {
            int price = Voyage.price(step);
            if (price > 0) {
                least = Math.min(least, price);
            }
        }
        return least;
    }

    private void choose() {
        Kind best = Kind.BREAM;
        float bestIs = -9f;
        for (Kind kind : Kind.values()) {
            float is = -kind.ordinal() * 0.22f + random.nextFloat() * 0.8f + (voyage.album[kind.ordinal()] == null ? 3f : 0f);
            float needs = kind.isOnSand() ? 5f : kind.isInWreck() ? 8f : kind.home.high() + 0.4f;
            if (needs > voyage.deepest() || kind == Kind.JELLY && voyage.weather() < 0.32f || kind == Kind.SUNFISH && !voyage.sea.isStill()) {
                is -= 6f;
            }
            if (is > bestIs) {
                bestIs = is;
                best = kind;
            }
        }
        after = best;
        LureKind lure = LureKind.BEAD;
        for (LureKind other : LureKind.values()) {
            if (after.likes(other) > after.likes(lure)) {
                lure = other;
            }
        }
        voyage.choose(me.who, lure);
        if (after.isInWreck()) {
            spot.set(1f, 0f, 28f);
            aim.set(3.4f, 0f, 35f);
        } else {
            float z = after.isOnSand() && voyage.deepest() < 8f ? 15.5f : 21f + 10f * random.nextFloat();
            spot.set(random.nextFloat() * 6f - 3f, 0f, z);
            aim.set(random.nextFloat() * 9f - 4.5f, 0f, z + (random.nextBoolean() || z < 18f ? 7f : -5f));
        }
        waits = 0;
    }

    private void fish() {
        if (voyage.phase == Phase.STORM) {
            spot.set(0f, 0f, 30f);
            aim.set(0f, 0f, 38f);
            after = null;
        } else if (me.tackle.state == Tackle.State.HOME) {
            int worth = 0;
            for (Fisher.Catch caught : me.bag) {
                worth += caught.pearls();
            }
            if (isRower() && worth + voyage.pearls >= priceNext() && worth > 0) {
                // home with it
                spot.set(voyage.boats[me.boat].x > 0f ? 2.6f : -2.6f, 0f, 14.5f);
                if (row()) {
                    for (Fisher one : voyage.fishers) {
                        if (one != null && one.boat == me.boat && one != me) {
                            voyage.goAshore(one.who);
                        }
                    }
                    voyage.goAshore(me.who);
                }
                return;
            }
            if (after == null || voyage.album[after.ordinal()] != null && random.nextInt(100) == 0) {
                choose();
            }
        }
        switch (me.tackle.state) {
            case HOME -> {
                boolean there = isRower() ? row() : voyage.boats[me.boat].speed() < 0.6f;
                look(aim, 0f);
                if (there && ++swings > 24) {
                    swings = 0;
                    waits = 0;
                    float far = me.eye.distance(aim);
                    voyage.depth(me.who, depth());
                    voyage.cast(me.who, Math.clamp((far - 3f) / 13f, 0.05f, 1f));
                }
            }
            case SWIMS -> {
                if (strikesAt >= 0 && voyage.tick >= strikesAt) {
                    strikesAt = -1;
                    voyage.strike(me.who, voyage.tick);
                    return;
                }
                waits++;
                if (after != null && after.likes(LureKind.SPOON) > 0.8f && waits % 30 == 0) {
                    voyage.twitch(me.who);
                }
                if (waits > 900 || me.tackle.cork.distance(me.tip) > 18f) {
                    // nothing here: in with it, and elsewhere
                    me.pulls = true;
                    after = null;
                }
            }
            default -> {
            }
        }
    }

    private float depth() {
        if (after == null) {
            return 4f;
        }
        if (after.isOnSand() || after.isInWreck()) {
            return 20f;
        }
        return Math.min(voyage.deepest(), after.home.high() + (after.home.deep() - after.home.high()) * (0.3f + 0.4f * random.nextFloat()));
    }

    /** Rows to {@link #spot}; whether it is there. */
    private boolean row() {
        Hull boat = voyage.boats[me.boat];
        float dx = spot.x - boat.x;
        float dz = spot.z - boat.z;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far < 2.2f) {
            return boat.speed() < 0.7f;
        }
        float off = Sea.wrap((float) Math.atan2(dx, dz) - boat.yaw);
        // behind it and near: backwards
        boolean back = Math.abs(off) > 2.2f && far < 7f;
        if (back) {
            off = Sea.wrap(off + (float) Math.PI);
        }
        turn = Math.abs(off) > 0.2f ? (int) Math.signum(off) : 0;
        ahead = Math.abs(off) < 0.9f && boat.speed() < far ? back ? -1 : 1 : 0;
        return false;
    }

    // ---- the Old One

    /** What it has seen of it, the oldest first: it answers late, as whoever sits before a screen does. */
    private record Glimpse(OldOne.Phase phase, int since, int side, float strain) {}

    /** So many ticks later than its hands: the way to the server and back. */
    private static final int WIRE = 3;

    private final ArrayDeque<Glimpse> glimpses = new ArrayDeque<>();
    private int leansFor;
    private float leans;
    private boolean eases;

    private void oldOne() {
        OldOne old = voyage.old;
        glimpses.addLast(new Glimpse(old.phase, old.since, old.side, old.strain));
        while (glimpses.size() > skill.late + WIRE + 1) {
            glimpses.removeFirst();
        }
        Glimpse seen = glimpses.peekFirst();
        if (seen.phase != OldOne.Phase.DRAGS) {
            leans = 0f;
            leansFor = 0;
        } else if (leansFor != seen.side) {
            leansFor = seen.side;
            leans = -seen.side * 0.5f * (random.nextFloat() < skill.wrong ? -1f : 1f);
        }
        look(old.at, leans);
        if (seen.phase == OldOne.Phase.TIRED) {
            voyage.pluck(me.who);
            return;
        }
        if (seen.strain > skill.dares) {
            eases = true;
        } else if (seen.strain < skill.dares - 0.25f) {
            eases = false;
        }
        me.gives = seen.strain > 1.08f || seen.phase == OldOne.Phase.DIVES && seen.since > 5;
        me.pulls = !eases && !me.gives;
    }

    /** Off the line of the ram, by the oars. */
    private void steersAway() {
        OldOne old = voyage.old;
        Hull boat = voyage.boats[me.boat];
        if (old.phase == OldOne.Phase.AIMS && old.since > skill.late * 1.5f || old.phase == OldOne.Phase.RAMS) {
            float x = old.at.x - boat.x;
            float z = old.at.z - boat.z;
            // whether its line goes along the boat or across it
            float across = Sea.wrap((float) Math.atan2(x, z) - boat.yaw);
            ahead = boat.vx * Math.sin(boat.yaw) + boat.vz * Math.cos(boat.yaw) < -0.3f ? -1 : 1;
            turn = Math.abs(Math.sin(across)) < 0.7f ? (across > 0 ? -1 : 1) : 0;
        } else if (boat.x * boat.x > 60f || boat.z > 48f || boat.z < 18f) {
            spot.set(0f, 0f, 32f);
            row();
        }
    }
}
