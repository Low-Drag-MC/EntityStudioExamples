package com.lowdragmc.esexamples.ai_playground.fishing.rules;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish.Mood;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish.School;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.joml.Vector3f;

/** All the fish of the bottle: how they swim about, what they make of a lure, and what frightens them. */
public final class Sea {

    private static final float DT = 0.05f;
    /** As many look at one lure at a time. */
    private static final int AT_ONE = 2;
    /** Ticks until another one comes for one that was caught. */
    private static final int COMES_AGAIN = 800;
    /** An answer to a bite may come so late, ticks: by a slow line. */
    static final int LATE = 12;

    public final List<Fish> fish = new ArrayList<>();
    private final List<School> schools = new ArrayList<>();
    private final Random random;
    /** The lines in the water, by angler; null where there is none. */
    final Tackle[] lines;
    private final List<Hull> boats;
    private final List<Moment> news;
    /** Ticks nobody has made a noise for. */
    public int quiet;
    /** How often each kind was caught already: they get to know the lures. */
    final int[] caught = new int[Kind.values().length];
    /** The Old One is about: they all hide. */
    public boolean hides;
    /** How readily they take a lure, 1 is as it was made. */
    float eager = 1f;
    private int tick;
    private float weather;

    private final Vector3f away = new Vector3f();
    private final Vector3f to = new Vector3f();
    private final Vector3f ahead = new Vector3f();
    private final Vector3f lureAt = new Vector3f();

    Sea(Random random, Tackle[] lines, List<Hull> boats, List<Moment> news) {
        this.random = random;
        this.lines = lines;
        this.boats = boats;
        this.news = news;
        int id = 0;
        for (Kind kind : Kind.values()) {
            for (int s = 0; s < kind.home.schools(); s++) {
                School school = kind.home.members() > 1 ? new School() : null;
                if (school != null) {
                    somewhere(kind, school.at);
                    somewhere(kind, school.goal);
                    schools.add(school);
                }
                for (int m = 0; m < kind.home.members(); m++) {
                    Fish one = new Fish(id++, kind, school);
                    if (school != null) {
                        one.place.set(random.nextFloat() - 0.5f, (random.nextFloat() - 0.5f) * 0.6f, random.nextFloat() - 0.5f)
                                .mul(kind.body.length() * 5.5f);
                        one.at.set(school.at).add(one.place);
                    } else {
                        somewhere(kind, one.at);
                    }
                    born(one);
                    fish.add(one);
                }
            }
        }
    }

    /** Which kind the fish of that number is: they are counted off kind by kind. */
    public static Kind kindOf(int id) {
        int left = id;
        for (Kind kind : Kind.values()) {
            left -= kind.count();
            if (left < 0) {
                return kind;
            }
        }
        throw new IllegalArgumentException("no fish " + id);
    }

    /** How many fish there are in all. */
    public static int count() {
        int all = 0;
        for (Kind kind : Kind.values()) {
            all += kind.count();
        }
        return all;
    }

    private void born(Fish one) {
        one.size = 0.8f + 0.38f * random.nextFloat() + (random.nextInt(8) == 0 ? 0.2f : 0f);
        one.yaw = random.nextFloat() * 6.28f;
        one.feels(Mood.ROAMS, 0);
        one.goalUntil = 0;
        one.wary = tick + 100;
        Bottle.pushOut(one.at, 0.4f);
    }

    /** A place where such ones live. */
    private void somewhere(Kind kind, Vector3f at) {
        if (kind.isInWreck()) {
            Bottle.HULL.a().lerp(Bottle.HULL.b(), random.nextFloat(), at);
            float turn = random.nextFloat() * 6.28f;
            at.add(2.6f * (float) Math.sin(turn), random.nextFloat() * 1.8f, 2.6f * (float) Math.cos(turn));
            return;
        }
        for (int tries = 0; tries < 12; tries++) {
            float z = 11f + random.nextFloat() * 44f;
            float x = (random.nextFloat() * 2f - 1f) * (Bottle.radius(z) - 2.5f);
            float bed = Bottle.bed(x, z);
            if (kind.isOnSand()) {
                at.set(x, bed + (kind == Kind.CRAB ? 0.25f : 0.9f), z);
                if (bed > -4f) {
                    continue;
                }
            } else {
                float high = kind.home.high();
                float deep = kind.home.deep();
                if (kind == Kind.JELLY && weather < 0.3f || kind == Kind.SUNFISH && !isStill()) {
                    // they wait in the deep for their hour
                    high = 8.5f;
                    deep = 11f;
                }
                at.set(x, -high - random.nextFloat() * (deep - high), z);
                if (at.y < bed + 0.9f) {
                    continue;
                }
            }
            if (Bottle.clear(at, away) > 0.8f) {
                return;
            }
        }
        Bottle.pushOut(at, 0.8f);
    }

    /** Whether all is as quiet as the sunfish wants it. */
    public boolean isStill() {
        return quiet > 300 && weather < 0.25f;
    }

    // ---- what frightens them

    /** A splash at (x, z), heard {@code far} blocks: the shy ones are off. */
    public void noise(float x, float z, float far) {
        if (far > 3f) {
            quiet = 0;
        }
        for (Fish one : fish) {
            float dx = one.at.x - x;
            float dz = one.at.z - z;
            float d = (float) Math.sqrt(dx * dx + dz * dz + one.at.y * one.at.y);
            if (d < far * (0.5f + 0.8f * one.kind.taste.shy()) && (one.mood == Mood.ROAMS || one.isTempted() && one.mood != Mood.BITES)
                    && random.nextFloat() < 0.35f + one.kind.taste.shy()) {
                if (one.isTempted() && one.mood != Mood.COMES) {
                    tell(Type.SCARED, one, 0f);
                }
                flee(one, x, z);
            }
        }
    }

    private void flee(Fish one, float x, float z) {
        one.lure = null;
        one.feels(Mood.FLEES, 24 + random.nextInt(16));
        one.wary = tick + 160 + random.nextInt(120);
        one.goal.set(one.at.x - x, -0.5f, one.at.z - z).normalize(9f).add(one.at);
        if (one.school != null) {
            one.school.scattered = tick + 45;
        }
    }

    // ---- lures

    /** How much {@code one} would like what hangs on that line, 0 to 1. */
    float fancy(Fish one, Tackle line) {
        Kind kind = one.kind;
        line.lureAt(lureAt);
        float like = kind.likes(line.lure);
        if (kind == Kind.JELLY && weather < 0.3f || kind == Kind.SUNFISH && !isStill() || hides) {
            return 0f;
        }
        float off;
        if (kind.isOnSand()) {
            off = Math.max(0f, lureAt.y - Bottle.bed(lureAt.x, lureAt.z) - 1.6f);
        } else if (kind.isInWreck()) {
            off = Math.max(0f, Math.min(Bottle.HULL.clear(lureAt, away), 20f) - 3.2f);
        } else {
            off = Math.max(0f, Math.max(kind.home.high() + lureAt.y, -kind.home.deep() - lureAt.y));
        }
        like *= Math.clamp(1f - off / 2.2f, 0f, 1f);
        if (kind == Kind.PUFFER || kind == Kind.SQUID) {
            like *= 0.55f + 0.2f * line.lamp;
        }
        if (kind.taste.spoon() > 0.8f) {
            // the quick ones want to see it glitter
            like *= 0.5f + 0.7f * Math.min(1f, line.dance + line.way.length() * 0.4f);
        } else {
            like *= 1f - 0.7f * kind.taste.shy() * line.dance;
        }
        int caught = this.caught[kind.ordinal()];
        return Math.min(1f, like * (caught == 0 ? 1.25f : caught == 1 ? 0.5f : 0.3f));
    }

    private int lookers(Tackle line) {
        int count = 0;
        for (Fish one : fish) {
            if (one.lure == line && one.isTempted()) {
                count++;
            }
        }
        return count;
    }

    private void looksAbout(Fish one) {
        for (Tackle line : lines) {
            if (line == null || line.state != Tackle.State.SWIMS || line.since < 15) {
                continue;
            }
            float fancy = fancy(one, line);
            if (fancy < 0.12f) {
                continue;
            }
            float sees = (3.5f + 5f * fancy) * (0.7f + 0.3f * eager);
            if (one.at.distance(lureAt) < sees && random.nextFloat() < fancy * 0.5f * eager && lookers(line) < AT_ONE) {
                one.lure = line;
                one.feels(Mood.COMES, 160);
                return;
            }
        }
    }

    /** Strikes at what is at that line; {@code seen} is the tick of what who strikes had before his eyes. */
    Fish strike(Tackle line, int seen) {
        Fish early = null;
        for (Fish one : fish) {
            if (one.lure != line) {
                continue;
            }
            if (one.mood == Mood.BITES) {
                int in = Math.clamp(seen, tick - LATE, tick) - (tick - one.since);
                if (in >= -1 && in <= one.kind.holds() + 1) {
                    return one;
                }
            } else if (one.mood == Mood.NIBBLES || one.mood == Mood.CIRCLES) {
                early = one;
            }
        }
        if (early != null) {
            tell(Type.SCARED, early, 0f);
            line.lureAt(lureAt);
            flee(early, lureAt.x, lureAt.z);
        }
        return null;
    }

    private void tell(Type type, Fish one, float much) {
        int who = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i] == one.lure && one.lure != null) {
                who = i;
            }
        }
        news.add(Moment.of(type, who, one.id, much, one.at));
    }

    // ---- a tick

    void step(int tick, float weather) {
        this.tick = tick;
        this.weather = weather;
        quiet++;
        for (School school : schools) {
            lead(school);
        }
        for (Fish one : fish) {
            step(one);
        }
    }

    private void lead(School school) {
        if (tick >= school.goalUntil || school.at.distance(school.goal) < 2f) {
            Kind kind = Kind.BREAM;
            for (Fish one : fish) {
                if (one.school == school) {
                    kind = one.kind;
                    break;
                }
            }
            somewhere(kind, school.goal);
            school.goalUntil = tick + 200 + random.nextInt(200);
        }
        school.goal.sub(school.at, to);
        float wants = (float) Math.atan2(to.x, to.z);
        school.yaw += Math.clamp(wrap(wants - school.yaw), -0.05f, 0.05f);
        school.pitch += (Math.clamp((float) Math.atan2(to.y, Math.hypot(to.x, to.z)), -0.5f, 0.5f) - school.pitch) * 0.05f;
        float speed = 1.0f;
        school.at.add((float) (Math.sin(school.yaw) * Math.cos(school.pitch)) * speed * DT, (float) Math.sin(school.pitch) * speed * DT,
                (float) (Math.cos(school.yaw) * Math.cos(school.pitch)) * speed * DT);
        Bottle.pushOut(school.at, 1.2f);
    }

    static float wrap(float turn) {
        return (float) (turn - 2 * Math.PI * Math.round(turn / (2 * Math.PI)));
    }

    private void step(Fish one) {
        one.since++;
        switch (one.mood) {
            case CAUGHT -> {
                if (one.since > COMES_AGAIN) {
                    somewhere(one.kind, one.at);
                    born(one);
                }
                return;
            }
            case FAST -> {
                return;
            }
            case ROAMS -> roam(one);
            case FLEES -> {
                swim(one, one.goal, one.kind.home.flees(), 2f);
                if (one.since > one.lasts) {
                    one.feels(Mood.ROAMS, 0);
                    one.goalUntil = 0;
                }
            }
            default -> tempted(one);
        }
    }

    private void roam(Fish one) {
        Kind kind = one.kind;
        if ((tick + one.id * 3) % 8 == 0 && tick > one.wary) {
            looksAbout(one);
        }
        if (one.school != null) {
            School school = one.school;
            float loose = tick < school.scattered ? 3.5f : 1f;
            // its place goes round slowly, so that nobody keeps his
            float turn = tick * 0.011f + one.id;
            to.set(one.place.x + 0.35f * (float) Math.sin(turn), one.place.y + 0.2f * (float) Math.sin(turn * 1.7f), one.place.z + 0.35f * (float) Math.cos(turn * 1.3f))
                    .rotateY(school.yaw).mul(loose).add(school.at);
            float behind = to.distance(one.at);
            // a little before it, along the school's way: it never stops
            to.add((float) Math.sin(school.yaw) * 1.6f, 0f, (float) Math.cos(school.yaw) * 1.6f);
            for (Fish other : fish) {
                if (other.school == school && other != one) {
                    float d = other.at.distanceSquared(one.at);
                    float least = kind.body.length() * 1.5f;
                    if (d < least * least) {
                        ahead.set(one.at).sub(other.at);
                        to.fma(1.6f, ahead);
                    }
                }
            }
            swim(one, to, Math.clamp(kind.home.speed() * (0.55f + behind * 0.5f), 0.5f, kind.home.flees()), 1.2f);
            return;
        }
        if (tick >= one.goalUntil || one.at.distance(one.goal) < 1.2f) {
            somewhere(kind, one.goal);
            one.goalUntil = tick + 120 + random.nextInt(200);
            if (tick > one.wary) {
                // word gets about of a good lure
                Tackle line = lines[random.nextInt(lines.length)];
                if (line != null && line.state == Tackle.State.SWIMS) {
                    float fancy = fancy(one, line);
                    if (random.nextFloat() < fancy * 1.3f * eager && lureAt.distance(one.at) < 34f) {
                        one.goal.set(lureAt).add(random.nextFloat() * 3f - 1.5f, 0f, random.nextFloat() * 3f - 1.5f);
                    }
                }
            }
        }
        float speed = kind.home.speed();
        if (one.at.distance(one.goal) > 14f) {
            speed *= 1.5f;
        }
        swim(one, one.goal, speed, 1f);
    }

    private void tempted(Fish one) {
        Tackle line = one.lure;
        if (line == null || line.state != Tackle.State.SWIMS) {
            one.lure = null;
            one.feels(Mood.ROAMS, 0);
            return;
        }
        float fancy = fancy(one, line);
        line.lureAt(lureAt);
        Vector3f lure = new Vector3f(lureAt);
        float far = one.at.distance(lure);
        float mouth = 0.45f * one.length() + 0.1f;
        switch (one.mood) {
            case COMES -> {
                swim(one, lure, one.kind.home.speed() * 1.6f, 1.4f);
                if (far < 1.3f + mouth) {
                    one.feels(Mood.CIRCLES, 16 + random.nextInt(34));
                } else if (one.since > one.lasts || fancy < 0.08f) {
                    one.lure = null;
                    one.feels(Mood.ROAMS, 0);
                }
            }
            case CIRCLES -> {
                float turn = (one.id % 2 == 0 ? 1 : -1) * one.since * 0.09f + one.id;
                float round = 0.75f + mouth;
                to.set(lure).add(round * (float) Math.sin(turn), 0.15f * (float) Math.sin(turn * 0.7f), round * (float) Math.cos(turn));
                swim(one, to, Math.max(0.9f, one.kind.home.speed()), 2f);
                if (one.since > one.lasts) {
                    if (fancy < 0.08f || random.nextFloat() > 0.45f + fancy) {
                        one.lure = null;
                        one.wary = tick + 200;
                        one.feels(Mood.ROAMS, 0);
                    } else {
                        one.touches = random.nextInt(one.kind.taste.nibbles() + 1);
                        one.feels(one.touches > 0 ? Mood.NIBBLES : Mood.BITES, 0);
                        one.lasts = 0;
                    }
                }
            }
            case NIBBLES -> {
                // to it and back, once a touch
                int in = one.since % 18;
                if (in < 9) {
                    reach(one, lure, mouth, Math.max(1.6f, one.kind.home.speed()));
                    if (in == 8) {
                        tell(Type.NIBBLE, one, 0f);
                        one.touches--;
                    }
                } else {
                    to.set(one.at).sub(lure).normalize(1f).add(one.at);
                    float yaw = one.yaw;
                    swim(one, to, 0.7f, 0f);
                    one.yaw = yaw;
                    one.turns = 0f;
                    if (in == 17 && one.touches <= 0) {
                        one.feels(Mood.BITES, 0);
                        one.lasts = 0;
                    }
                }
            }
            case BITES -> {
                if (one.lasts == 0) {
                    reach(one, lure, mouth, Math.max(2.4f, one.kind.home.speed()));
                    if (far < mouth + 0.12f || one.since > 24) {
                        // it has it: from here the ticks are counted
                        one.since = 0;
                        one.lasts = one.kind.holds();
                        tell(Type.BITE, one, one.lasts);
                        for (Fish other : fish) {
                            if (other != one && other.lure == line) {
                                other.lure = null;
                                other.wary = tick + 60;
                                other.feels(Mood.ROAMS, 0);
                            }
                        }
                    }
                } else {
                    to.set(lure).add(0f, -0.4f, 0f);
                    reach(one, to, mouth, 1.2f);
                    if (one.since > one.lasts + LATE) {
                        tell(Type.SPAT, one, 0f);
                        flee(one, lure.x, lure.z);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** With its mouth to {@code what}. */
    private void reach(Fish one, Vector3f what, float mouth, float fast) {
        what.sub(one.at, ahead);
        float far = ahead.length();
        float yaw = (float) Math.atan2(ahead.x, ahead.z);
        float before = one.yaw;
        one.yaw += Math.clamp(wrap(yaw - one.yaw), -0.35f, 0.35f);
        one.turns = 0f;
        one.pitch = Math.clamp((float) Math.atan2(ahead.y, Math.hypot(ahead.x, ahead.z)), -0.8f, 0.8f);
        float go = Math.clamp((far - mouth) * 6f, 0f, fast);
        if (Math.abs(wrap(yaw - before)) > 1.2f) {
            go *= 0.2f;
        }
        one.speed = go;
        go(one);
    }

    /** Towards {@code goal}, off walls, rocks and boats; {@code nimble} is how sharply it may turn. */
    private void swim(Fish one, Vector3f goal, float fast, float nimble) {
        goal.sub(one.at, ahead);
        float len = Math.max(1e-3f, ahead.length());
        ahead.div(len);
        float sin = (float) Math.sin(one.yaw);
        float cos = (float) Math.cos(one.yaw);
        // looks a second ahead of its nose
        float look = 0.4f + one.speed * 0.7f;
        Vector3f nose = new Vector3f(one.at.x + sin * look, one.at.y + (float) Math.sin(one.pitch) * look, one.at.z + cos * look);
        float margin = one.kind.isOnSand() ? 0.35f : 0.9f + 0.4f * one.length();
        float free = Math.min(Bottle.clear(nose, away), margin);
        if (free < margin) {
            ahead.fma((margin - free) / margin * 1.8f, away);
            // straight at a wall it takes the side it leans to already
            if (ahead.lengthSquared() < 0.15f) {
                ahead.add(cos * 0.7f, 0f, -sin * 0.7f);
            }
        }
        if (one.at.y > -1.3f) {
            for (Hull boat : boats) {
                float dx = nose.x - boat.x;
                float dz = nose.z - boat.z;
                float d = (float) Math.sqrt(dx * dx + dz * dz);
                if (d < 2.2f && d > 1e-3f) {
                    ahead.add(dx / d * (2.2f - d), -0.6f, dz / d * (2.2f - d));
                }
            }
        }
        float yaw = wrap((float) Math.atan2(ahead.x, ahead.z) - one.yaw);
        float most = nimble * (3.4f - 1.1f * Math.min(2f, one.length()));
        float turns = Math.clamp(yaw * 2.6f, -most, most);
        one.turns += Math.clamp(turns - one.turns, -0.45f, 0.45f);
        one.yaw = wrap(one.yaw + one.turns * DT);
        float pitch = Math.clamp((float) Math.atan2(ahead.y, Math.hypot(ahead.x, ahead.z)), -0.75f, 0.75f);
        one.pitch += Math.clamp(pitch - one.pitch, -0.08f, 0.08f);
        // slower in a sharp turn, and quick to be off
        float wants = fast * (1f - 0.45f * Math.min(1f, Math.abs(yaw) / 1.6f));
        one.speed += Math.clamp(wants - one.speed, -0.12f, one.mood == Mood.FLEES ? 0.9f : 0.10f);
        go(one);
    }

    private void go(Fish one) {
        float flat = one.speed * (float) Math.cos(one.pitch) * DT;
        one.at.add(flat * (float) Math.sin(one.yaw), one.speed * (float) Math.sin(one.pitch) * DT, flat * (float) Math.cos(one.yaw));
        Bottle.pushOut(one.at, one.kind.isOnSand() ? 0.16f : 0.25f + 0.12f * one.length());
        float top = -0.12f - 0.14f * one.length();
        if (one.at.y > top) {
            one.at.y = top;
            one.pitch = Math.min(one.pitch, 0f);
        }
    }

    // ---- told in few words

    /**
     * What the clients have to hear of {@code one} now, or null: they take it to go on as it did, which is off by too much
     * only now and then.
     */
    public static Track tell(Fish one, int tick, float off) {
        if (one.told != null && tick - one.told.tick() < 32) {
            Vector3f thought = one.told.at(tick, new Vector3f());
            if (thought.distance(one.at) < off && Math.abs(wrap(one.told.yaw(tick) - one.yaw)) < 0.5f) {
                return null;
            }
        }
        Track track = new Track(tick, one.at.x, one.at.y, one.at.z, one.yaw, one.pitch, one.speed, one.turns);
        // what they will read out of it, not what it was
        one.told = Track.unpack(tick, track.pack());
        return one.told;
    }
}
