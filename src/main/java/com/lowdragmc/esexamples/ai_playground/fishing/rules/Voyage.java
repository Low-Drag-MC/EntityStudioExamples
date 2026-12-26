package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.End;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight.Gear;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish.Mood;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher.Catch;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Vector3f;

/**
 * A whole game in one bottle: the weather, two boats, up to four who fish, the album, the pearls and what they buy, and at
 * last the Old One. It knows nothing of the game it is played in.
 */
public final class Voyage {

    public enum Phase {
        FISHING,
        /** Eight kinds are in the album: the storm, and the Old One. */
        STORM,
        /** The message is out of its mouth: the sun comes up. */
        DAWN
    }

    /** What pearls buy, three steps each. */
    public enum Ware {
        LINE,
        REEL,
        LAMP;

        public static Ware at(int index) {
            return values()[Math.floorMod(index, values().length)];
        }
    }

    /** One page of the album. */
    public record Page(int count, float size, int who) {}

    public static final int FISHERS = 4;
    public static final int SEATS = 2;
    public static final int NEEDS = Balance.NEEDS;
    public static final int STEPS = 3;
    public static final int PLANKS = 3;
    /** After so many ticks an empty boat goes back to its berth, so fast. */
    private static final int LEFT = 40;
    private static final float BROUGHT = 2.6f;
    /** Where the boats wait at the jetty: x, z and which way they look. */
    private static final float[][] BERTHS = {{2.35f, 10.6f, 0f}, {-2.35f, 10.6f, 0f}};
    /** The seats: across, up from the water line, and along; and the eye over them. The first one rows. */
    public static final float[][] SEAT = {{0f, 0.34f, -0.25f}, {0f, 0.34f, 0.95f}};
    public static final float EYE = 0.95f;
    /** The squid's ink: every so many ticks, if it is so near. */
    private static final int INK = 90;
    private static final float INKS = 10f;

    public int tick;
    public Phase phase = Phase.FISHING;
    public int since;
    /** So long into the storm the next lightning comes. */
    private int thunders = 50;
    public Change weather = Change.still(0f);
    public final Hull[] boats = new Hull[2];
    public final Rocking[] rocking = {new Rocking(), new Rocking()};
    public final int[] planks = {PLANKS, PLANKS};
    /** Ticks until a sunk boat lies at the pier again, 0 while it floats. */
    public final int[] sunk = new int[2];
    /** For how long nobody has been in a boat. */
    private final int[] alone = new int[2];
    /** What pulls at each boat, and where: told to who rows. */
    public final Vector3f[] pulls = {new Vector3f(), new Vector3f()};
    /** Seconds by which who rows sees each boat farther on than it is here: their delay. */
    public final float[] ahead = new float[2];
    public final Fisher[] fishers = new Fisher[FISHERS];
    public final Page[] album = new Page[Kind.values().length];
    public final int[] wares = new int[Ware.values().length];
    public int pearls;
    public final Sea sea;
    public final OldOne old;
    public int landed;
    public int lost;
    /** The heaviest: its kind, or null, and its weight. */
    public Kind heaviest;
    public float weight;
    /** Ticks from the beginning to the message. */
    public int took;
    /** What happened since it was last asked. */
    public final List<Moment> news = new ArrayList<>();

    private final Tackle[] lines = new Tackle[FISHERS];
    /** How many of each kind got away. */
    private final int[] escaped = new int[Kind.values().length];
    private final Random random;
    private int turnsAt = Balance.CALM;
    private boolean rains;
    private final Vector3f at = new Vector3f();

    public Voyage(long seed) {
        random = new Random(seed);
        for (int i = 0; i < boats.length; i++) {
            boats[i] = new Hull();
            berth(i);
        }
        sea = new Sea(random, lines, List.of(boats), news);
        old = new OldOne(random, news);
    }

    private void berth(int boat) {
        boats[boat].set(new Hull(BERTHS[boat][0], BERTHS[boat][1], BERTHS[boat][2]));
        rocking[boat].settle(boats[boat], tick, weather());
        planks[boat] = PLANKS;
    }

    public float weather() {
        return weather.at(tick);
    }

    public Gear gear() {
        return gear(wares[0], wares[1]);
    }

    /** What one holds after so many steps of the line and of the reel. */
    public static Gear gear(int line, int reel) {
        return new Gear(Balance.BEARS[line], Balance.REELS[reel], Balance.LINES[reel]);
    }

    public float deepest() {
        return deepest(wares[1]);
    }

    public static float deepest(int reel) {
        return Balance.DEPTHS[reel];
    }

    /** How fast a lure is drawn through the water. */
    public static float draws(int reel) {
        return Balance.REELS[reel] * 1.5f;
    }

    /** What the next step of a ware costs, or 0 when there is none. */
    public static int price(int step) {
        return step >= STEPS ? 0 : Balance.PRICES[step];
    }

    public int found() {
        int found = 0;
        for (Page page : album) {
            found += page != null ? 1 : 0;
        }
        return found;
    }

    // ---- who is there

    public Fisher enter() {
        for (int i = 0; i < fishers.length; i++) {
            if (fishers[i] == null) {
                fishers[i] = new Fisher(i);
                lines[i] = fishers[i].tackle;
                return fishers[i];
            }
        }
        return null;
    }

    public void leave(int who) {
        if (fishers[who] != null) {
            drop(fishers[who]);
            fishers[who] = null;
            lines[who] = null;
        }
    }

    /** Off the hook, whatever is on it, and the lure back to the rod. */
    private void drop(Fisher one) {
        if (one.hooked != null) {
            getsOff(one);
        }
        if (old.who == one.who) {
            old.free(0.1f);
        }
        one.tackle.become(Tackle.State.HOME);
    }

    private Fisher on(int boat, int seat) {
        for (Fisher one : fishers) {
            if (one != null && one.boat == boat && one.seat == seat) {
                return one;
            }
        }
        return null;
    }

    public boolean isFree(int boat, int seat) {
        return on(boat, seat) == null;
    }

    /** Into a boat, on the seat asked for or on another that is free. */
    public boolean board(int who, int boat, int seat) {
        Fisher one = fishers[who];
        if (one == null || sunk[boat] > 0) {
            return false;
        }
        for (int i = 0; i < SEATS; i++) {
            int there = (seat + i) % SEATS;
            Fisher sits = on(boat, there);
            if (sits == null || sits == one) {
                drop(one);
                one.boat = boat;
                one.seat = there;
                return true;
            }
        }
        return false;
    }

    public void goAshore(int who) {
        Fisher one = fishers[who];
        if (one != null) {
            drop(one);
            one.boat = -1;
        }
    }

    /** One tick of a boat, by the strokes of who rows it. */
    public void row(int boat, int ahead, int turn) {
        Hull hull = boats[boat];
        Vector3f pull = pulls[boat];
        hull.step(ahead, turn, pull.x, pull.z, pull.y * (float) Math.sin(hull.yaw), pull.y * (float) Math.cos(hull.yaw),
                sunk[1 - boat] > 0 ? null : boats[1 - boat]);
        if (hull.dips()) {
            at.set(hull.x, 0f, hull.z);
            news.add(Moment.of(Type.STROKE, boat, hull.ahead, 0f, at));
            sea.noise(hull.x, hull.z, 3.6f);
        }
        if (hull.bump > 0.7f) {
            at.set(hull.x, 0f, hull.z);
            news.add(Moment.of(Type.BUMP, boat, 0, hull.bump, at));
            rocking[boat].knock(0.3f * hull.bump, 0.25f * hull.bump, 0.2f * hull.bump);
            sea.noise(hull.x, hull.z, 6f);
        }
    }

    // ---- what one does

    public void cast(int who, float power) {
        Fisher one = fishers[who];
        if (one == null || one.tackle.state != Tackle.State.HOME) {
            return;
        }
        place(one);
        one.tackle.cast(one.tip, (float) (Math.sin(one.yaw) * Math.cos(one.pitch)), (float) Math.sin(one.pitch),
                (float) (Math.cos(one.yaw) * Math.cos(one.pitch)), power);
        news.add(Moment.of(Type.CAST, who, one.tackle.lure.ordinal(), power, one.tip));
    }

    public void choose(int who, LureKind lure) {
        Fisher one = fishers[who];
        if (one != null && one.tackle.state == Tackle.State.HOME) {
            one.tackle.lure = lure;
        }
    }

    public void depth(int who, float depth) {
        Fisher one = fishers[who];
        if (one != null) {
            one.tackle.depth = Math.clamp(depth, Tackle.SHALLOW, deepest());
        }
    }

    public void twitch(int who) {
        if (fishers[who] != null) {
            fishers[who].tackle.twitch();
        }
    }

    /** @param seen the tick of what stood before the eyes of who strikes */
    public void strike(int who, int seen) {
        Fisher one = fishers[who];
        if (one == null || one.tackle.state != Tackle.State.SWIMS) {
            return;
        }
        Fish fish = sea.strike(one.tackle, seen);
        if (fish != null) {
            hook(one, fish);
        }
    }

    /** That fish is on that hook; for tests, too. */
    public void hook(Fisher one, Fish fish) {
        int who = one.who;
        place(one);
        fish.lure = null;
        fish.feels(Mood.FAST, 0);
        one.hooked = fish;
        one.fight = new Fight(fish.kind, fish.size, fish.at, one.tip, random);
        if (album[fish.kind.ordinal()] == null) {
            one.fight.stamina = Balance.fresh(escaped[fish.kind.ordinal()]);
        }
        one.tackle.become(Tackle.State.FAST);
        news.add(Moment.of(Type.HOOKED, who, fish.id, 0f, fish.at));
    }

    /** Weighs what one has caught. */
    public int weigh(int who) {
        Fisher one = fishers[who];
        if (one == null || one.bag.isEmpty()) {
            return 0;
        }
        int sum = 0;
        for (Catch caught : one.bag) {
            sum += caught.pearls();
        }
        one.bag.clear();
        pearls += sum;
        news.add(Moment.of(Type.WEIGHED, who, sum, 0f, Bottle.COUNTER));
        return sum;
    }

    public boolean buy(int who, Ware ware) {
        int price = price(wares[ware.ordinal()]);
        if (price == 0 || price > pearls) {
            return false;
        }
        pearls -= price;
        wares[ware.ordinal()]++;
        news.add(Moment.of(Type.BOUGHT, who, ware.ordinal(), wares[ware.ordinal()], Bottle.COUNTER));
        return true;
    }

    /** The message out of the Old One's mouth. */
    public boolean pluck(int who) {
        Fisher one = fishers[who];
        if (one == null || !old.mayBePlucked() || one.boat != old.boat) {
            return false;
        }
        Fisher holds = fishers[old.who];
        if (holds != null) {
            holds.tackle.become(Tackle.State.HOME);
        }
        old.pluck();
        become(Phase.DAWN);
        took = tick;
        weather = weather.towards(0f, tick, 160);
        return true;
    }

    private void become(Phase next) {
        phase = next;
        since = 0;
    }

    /** For tests, and for who would rather see the end. */
    public void storm() {
        become(Phase.STORM);
        weather = weather.towards(1f, tick, 240);
        sea.hides = true;
    }

    // ---- a tick

    /** The eye of one in a boat; one on the pier has it already. Then the rod's tip. */
    public void place(Fisher one) {
        if (one.boat >= 0) {
            Hull hull = boats[one.boat];
            float[] seat = SEAT[one.seat];
            float sin = (float) Math.sin(hull.yaw);
            float cos = (float) Math.cos(hull.yaw);
            one.eye.set(hull.x + seat[0] * cos + seat[2] * sin, rocking[one.boat].y + seat[1] + EYE, hull.z - seat[0] * sin + seat[2] * cos);
        }
        Fisher.tip(one.eye, one.yaw, one.pitch, one.tip);
    }

    /** One tick; the boats were rowed before it. */
    public void step() {
        tick++;
        since++;
        skies();
        float now = weather();
        for (int i = 0; i < boats.length; i++) {
            if (sunk[i] > 0 && --sunk[i] == 0) {
                berth(i);
            }
            Fisher rows = on(i, 0);
            Fisher sits = on(i, 1);
            float nod = (sits != null ? 0.55f : 0f) - (rows != null ? 0.15f : 0f);
            rocking[i].step(boats[i], tick, now, 0f, nod * 0.2f);
            pulls[i].zero();
            alone[i] = rows == null && sits == null && sunk[i] == 0 ? alone[i] + 1 : 0;
            if (alone[i] > LEFT) {
                homeward(i);
            }
        }
        int crew = crew();
        sea.eager = Balance.eager(crew);
        old.tires = Balance.tires(crew);
        sea.step(tick, now);
        for (Fisher one : fishers) {
            if (one != null) {
                place(one);
                if (one.fight != null) {
                    fight(one, now);
                } else if (old.who != one.who || one.tackle.state != Tackle.State.FAST) {
                    float draws = one.pulls && one.tackle.state == Tackle.State.SWIMS ? draws(wares[1]) : 0f;
                    one.tackle.lamp = wares[2];
                    one.tackle.depth = Math.min(one.tackle.depth, deepest());
                    if (one.tackle.step(one.tip, draws, Balance.LINES[wares[1]], tick, now)) {
                        news.add(Moment.of(Type.PLOP, one.who, 0, 0f, one.tackle.cork));
                        sea.noise(one.tackle.cork.x, one.tackle.cork.z, 1.4f);
                    }
                }
            }
        }
        oldOne(now);
    }

    /** A boat that was left is brought back to its berth by the water, round the jetty's end: none is ever out of reach. */
    private void homeward(int boat) {
        Hull hull = boats[boat];
        float[] berth = BERTHS[boat];
        float side = Math.signum(berth[0]);
        float x = berth[0];
        float z = berth[1];
        if (hull.x * side < 1.9f || hull.z > 17f) {
            boolean behind = hull.x * side < 0f && hull.z < 16f;
            x = behind ? -side * 3f : side * 3f;
            z = behind ? 17f : 16.5f;
        }
        float dx = x - hull.x;
        float dz = z - hull.z;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        float goes = Math.min(BROUGHT, far * 0.9f) / Math.max(far, 1e-3f);
        pulls[boat].set((dx * goes - hull.vx) * 2.4f, 0f, (dz * goes - hull.vz) * 2.4f);
        float turns = (float) Math.IEEEremainder(berth[2] - hull.yaw, 2 * Math.PI);
        hull.spin += Math.clamp(turns, -1f, 1f) * 0.07f;
    }

    private void skies() {
        if (phase == Phase.FISHING) {
            if (tick >= turnsAt) {
                rains = !rains;
                weather = weather.towards(rains ? 0.42f : 0.03f, tick, 300);
                turnsAt = tick + (rains ? Balance.RAINS : Balance.CALM);
            }
            if (found() >= NEEDS && fishing() == 0) {
                storm();
            }
        } else if (phase == Phase.STORM && since >= thunders) {
            thunders = since + 60 + random.nextInt(60) + random.nextInt(120);
            at.set(random.nextFloat() * 16f - 8f, 11f, 16f + random.nextFloat() * 36f);
            news.add(Moment.of(Type.THUNDER, -1, 0, 0.5f + 0.5f * random.nextFloat(), at));
        } else if (phase == Phase.DAWN) {
            sea.hides = since < 300;
        }
    }

    /** How many are in the bottle. */
    private int crew() {
        int count = 0;
        for (Fisher one : fishers) {
            count += one != null ? 1 : 0;
        }
        return count;
    }

    private int fishing() {
        int count = 0;
        for (Fisher one : fishers) {
            count += one != null && one.fight != null ? 1 : 0;
        }
        return count;
    }

    private void pull(Fisher one, float tension, Vector3f to) {
        if (one.boat < 0) {
            return;
        }
        Vector3f pull = pulls[one.boat];
        float x = to.x - one.tip.x;
        float z = to.z - one.tip.z;
        float far = Math.max(1f, (float) Math.sqrt(x * x + z * z));
        // at which end: y is the place along the boat
        pull.x += x / far * tension;
        pull.z += z / far * tension;
        pull.y = SEAT[one.seat][2];
    }

    private void fight(Fisher one, float now) {
        Fight fight = one.fight;
        Fish fish = one.hooked;
        boolean leapt = fight.leaps;
        fight.step(one.tip, Fisher.lean(one.eye, one.yaw, fight.fish), one.pulls, one.gives, gear(), tick, now);
        fish.speed = fight.way.length();
        if (fish.speed > 0.2f) {
            fish.yaw = (float) Math.atan2(fight.way.x, fight.way.z);
            fish.pitch = (float) Math.asin(Math.clamp(fight.way.y / fish.speed, -1f, 1f));
        }
        Vector3f before = new Vector3f(fish.at);
        fish.at.set(fight.fish);
        fish.speed = Math.min(15f, before.distance(fish.at) * 20f);
        fish.turns = 0f;
        one.tackle.cork.set(fish.at);
        one.tackle.hangs = 0f;
        one.tackle.trails.zero();
        if (fight.leaps != leapt) {
            news.add(Moment.of(leapt ? Type.FALLS : Type.LEAPS, one.who, fish.id, fish.size, fish.at));
        }
        if (fish.kind == Kind.SQUID && fight.ticks % INK == INK / 3 && fish.at.distance(one.eye) < INKS) {
            news.add(Moment.of(Type.INKS, one.who, fish.id, 1f, fish.at));
        }
        pull(one, fight.tension * (0.35f + 0.5f * fish.kind.body.length()), fish.at);
        if (fight.end == End.LANDED) {
            land(one);
        } else if (fight.end != null) {
            news.add(Moment.of(Type.LOST, one.who, fight.end.ordinal(), fish.kind.ordinal(), fish.at));
            escaped[fish.kind.ordinal()]++;
            getsOff(one);
            lost++;
            one.lost++;
            one.tackle.become(Tackle.State.GONE);
        }
    }

    private void getsOff(Fisher one) {
        Fish fish = one.hooked;
        fish.feels(Mood.FLEES, 40);
        fish.wary = tick + 300;
        fish.goal.set(fish.at.x - one.eye.x, -2f, fish.at.z - one.eye.z).normalize(9f).add(fish.at);
        one.hooked = null;
        one.fight = null;
        one.tackle.become(Tackle.State.HOME);
    }

    /** Aboard: into the bag, and into the album. */
    private void land(Fisher one) {
        Fish fish = one.hooked;
        Kind kind = fish.kind;
        Page page = album[kind.ordinal()];
        boolean isNew = page == null;
        boolean record = page != null && fish.size > page.size;
        album[kind.ordinal()] = new Page(isNew ? 1 : page.count + 1, isNew || record ? fish.size : page.size, isNew || record ? one.who : page.who);
        one.bag.add(new Catch(kind, fish.size));
        one.landed++;
        landed++;
        sea.caught[kind.ordinal()]++;
        if (fish.weight() > weight) {
            weight = fish.weight();
            heaviest = kind;
        }
        news.add(Moment.of(Type.CATCH, one.who, kind.ordinal() | (isNew ? 256 : 0) | (record ? 512 : 0), fish.size, fish.at));
        fish.feels(Mood.CAUGHT, 0);
        one.hooked = null;
        one.fight = null;
        one.tackle.become(Tackle.State.HOME);
    }

    // ---- the Old One

    private void oldOne(float now) {
        if (phase == Phase.FISHING || old.phase == OldOne.Phase.GONE) {
            return;
        }
        Fisher holds = old.who >= 0 ? fishers[old.who] : null;
        if (holds == null) {
            if (old.who >= 0) {
                old.free(0f);
            }
            Fisher tempts = null;
            Vector3f lure = null;
            if (phase == Phase.STORM && since > 160) {
                for (Fisher one : fishers) {
                    // from a boat only: the pier it does not go near
                    if (one != null && one.boat >= 0 && one.tackle.state == Tackle.State.SWIMS && one.tackle.cork.z > 14f) {
                        tempts = one;
                        lure = one.tackle.lureAt(new Vector3f());
                        break;
                    }
                }
            }
            if (old.lurk(lure) && tempts != null) {
                tempts.tackle.become(Tackle.State.FAST);
                old.take(tempts.who, tempts.boat, tempts.tip);
            }
            return;
        }
        int helpers = 0;
        for (Fisher one : fishers) {
            if (one != null && one != holds && one.pulls && one.tackle.state == Tackle.State.SWIMS && one.tackle.cork.distance(old.at) < 6f) {
                helpers++;
            }
        }
        old.helpers = helpers;
        int boat = old.boat;
        old.ahead = ahead[boat];
        Hull hull = boats[boat];
        int told = news.size();
        boolean on = old.fight(holds.tip, hull, Fisher.lean(holds.eye, holds.yaw, old.at), holds.pulls, holds.gives, gear(), tick, now);
        holds.tackle.cork.set(old.at);
        holds.tackle.hangs = 0f;
        for (int i = told; i < news.size(); i++) {
            switch (news.get(i).type()) {
                case RAMS -> {
                    planks[boat]--;
                    rocking[boat].knock(1.6f, 1.1f, random.nextBoolean() ? 1.9f : -1.9f);
                }
                case CRASH -> {
                    rocking[boat].knock(1.3f, 0.5f, 1.4f);
                }
                default -> {
                }
            }
        }
        if (old.phase == OldOne.Phase.DRAGS || old.phase == OldOne.Phase.TURNS || old.phase == OldOne.Phase.DIVES) {
            pull(holds, old.tension * 1.35f, old.at);
        }
        if (planks[boat] <= 0) {
            at.set(hull.x, 0f, hull.z);
            news.add(Moment.of(Type.SINKS, boat, 0, 0f, at));
            for (Fisher one : fishers) {
                if (one != null && one.boat == boat) {
                    if (one.hooked != null) {
                        getsOff(one);
                    }
                    one.tackle.become(Tackle.State.HOME);
                    one.boat = -1;
                }
            }
            old.free(0.25f);
            sunk[boat] = 120;
        } else if (!on) {
            news.add(Moment.of(Type.LOST, holds.who, End.SNAPPED.ordinal(), -1, old.at));
            lost++;
            holds.lost++;
            holds.tackle.become(Tackle.State.GONE);
            old.free(0.2f);
        }
    }
}
