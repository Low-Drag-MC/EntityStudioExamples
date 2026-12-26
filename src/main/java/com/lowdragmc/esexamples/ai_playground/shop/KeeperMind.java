package com.lowdragmc.esexamples.ai_playground.shop;

import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.ai_playground.shop.KeeperBody.Mood;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Topic;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Senses;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Senses.Noise;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Suspicion.Seen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What goes on in the owl's head, on the server: whom it watches, what it fetches, how it takes an offer, and what it does
 * to a thief. What it does with its body is written as a {@link Script}; what it sees and hears goes on beside that.
 */
final class KeeperMind {

    /** What it is at. */
    enum Job {
        /** Minds the shop, behind its counter. */
        MINDS,
        FETCHES,
        /** Has laid a good on the counter for a customer who is not there. */
        WAITS,
        HAGGLES,
        PUTS_AWAY,
        HUNTS,
        CARRIES
    }

    /** Somebody wants something brought. */
    private record Order(Customer customer, Good good) {}

    /** Blocks a second it goes, on foot and in the air of the shop, and after a thief. */
    private static final float GOES = 1.55f;
    private static final float CARRIES = 1.1f;
    private static final float FLIES = 4.6f;
    private static final float HUNTS = 8.6f;
    private static final float DIVES = 15.5f;
    /** How long it takes aim, how near a thief must be to where it comes down, and how often it tries. */
    static final float AIMS = 0.5f;
    private static final float CATCHES = 1.35f;
    static final int TRIES = 3;
    /** How long a thief must be out of its sight for it to give up. */
    private static final float LOSES = 3.5f;
    /** How far from the shop it goes. */
    private static final float LEASH = 60f;
    /** How long it waits for a customer whose good is on the counter. */
    private static final float WAITS = 18f;
    /** Without a customer for so long, it falls asleep. */
    private static final float NAPS = 40f;

    private final ShopComponent shop;
    private final Keeper body;
    private final Script script = new Script();
    private final Deque<Order> orders = new ArrayDeque<>();

    private Job job = Job.MINDS;
    /** What its eyes are on because of what it does, or null when it may look where it likes. */
    @Nullable
    private Vector3f busyWith;
    /** Not to be disturbed by a noise, and seeing nothing else. */
    private boolean absorbed;

    // the haggling
    @Nullable
    private Haggle haggle;
    @Nullable
    private Customer haggler;
    private int answers;
    private float goneFor;
    private float silent;
    /** What it is proud of today. */
    private Topic pride = Topic.FEATHERS;

    // whom it watches
    @Nullable
    private Customer watched;
    private float watchFor;
    private float listens;
    @Nullable
    private Customer heard;
    private float alone;
    private float nextWhim = 6f;
    private int dozing;

    // the thief
    @Nullable
    private Customer thief;
    private int misses;
    private float lost;
    private float huntFor;
    private float aimFor;
    private float restFor;
    private final Vector3f rush = new Vector3f();
    private float rushed;
    private final Vector3f lastSeen = new Vector3f();
    /** Missing from their shelves, and it knows. */
    private final Set<Good> missed = EnumSet.noneOf(Good.class);
    private float gapFor;

    KeeperMind(ShopComponent shop, Keeper body) {
        this.shop = shop;
        this.body = body;
    }

    Job job() {
        return job;
    }

    @Nullable
    Haggle haggle() {
        return haggle;
    }

    @Nullable
    Customer haggler() {
        return haggler;
    }

    Topic pride() {
        return pride;
    }

    boolean isAsleep() {
        return body.gait == Gait.DOZE;
    }

    /** Whether it is out after somebody, or has them. */
    boolean isHunting() {
        return job == Job.HUNTS || job == Job.CARRIES;
    }

    private RandomSource random() {
        return shop.random();
    }

    // ==== every tick

    void tick(float seconds) {
        alone = shop.customers().stream().anyMatch(customer -> customer.inside) ? 0f : alone + seconds;
        silent += seconds;
        watch(seconds);
        script.tick(seconds);
        switch (job) {
            case MINDS -> mind(seconds);
            case WAITS -> wait(seconds);
            case HAGGLES -> attend(seconds);
            case HUNTS -> hunt(seconds);
            case CARRIES -> {
                if (shop.hasLost()) {
                    robbed();
                }
            }
            default -> {}
        }
        Vector3f looks = body.lookAt < 0 ? body.lookPoint : shop.eyesOf(body.lookAt);
        body.turnHead(looks == null ? body.lookPoint : looks, seconds);
    }

    private void play(String clip) {
        body.play(clip, shop.time());
    }

    private void say(Line line, @Nullable Customer to, Object... args) {
        body.say(random(), line, to == null ? -1 : to.entity, args);
        silent = 0f;
    }

    private static String word(Good good) {
        return "@" + good.id();
    }

    // ==== eyes and ears

    /** Whether it sees {@code at}: before its face, and nothing in between. */
    boolean sees(Vector3f at) {
        Vector3f eyes = body.eyes();
        return !isAsleep() && !absorbed && Senses.inSight(eyes, body.headWay(), at) && ShopRoom.isOpenBetween(eyes, at)
                && shop.isClear(eyes, at);
    }

    private void watch(float seconds) {
        listens -= seconds;
        watchFor -= seconds;
        for (Customer customer : shop.customers()) {
            if (customer.entity < 0) {
                continue;
            }
            Vector3f eyes = shop.eyesOf(customer.entity);
            if (eyes == null) {
                continue;
            }
            if (customer.usedTo > 0) {
                customer.usedTo--;
            }
            listen(customer);
            boolean seen = sees(eyes) || sees(new Vector3f(customer.at).add(0f, 0.7f, 0f));
            Good held = shop.stock().heldBy(customer.entity);
            Seen what = !seen ? Seen.NOTHING
                    : held != null ? Seen.CARRYING
                    : customer.reaching != null ? Seen.REACHING
                    : shop.isSneaking(customer) && customer.inside ? Seen.SNEAKING : Seen.NOTHING;
            float before = customer.suspicion.level();
            boolean sure = customer.suspicion.see(what, seconds);
            if (what.ordinal() >= Seen.REACHING.ordinal() && before < 0.3f && customer.suspicion.level() >= 0.3f && !isHunting()) {
                look(customer, 1.5f);
                if (what == Seen.REACHING) {
                    say(Line.SUSPECTS, customer);
                }
            }
            if (sure && held != null && !isHunting()) {
                alarm(customer);
                return;
            }
            if (sure && held == null && what == Seen.REACHING) {
                // caught with a hand on it: nothing is stolen yet
                shop.lets(customer);
                customer.suspicion.forget();
                customer.mood = Math.max(-3, customer.mood - 1);
                if (!isHunting()) {
                    say(Line.SUSPECTS, customer);
                    body.feel(Mood.OFFENDED, 3f);
                    look(customer, 3f);
                }
            }
        }
        if (!isHunting()) {
            missGoods(seconds);
        }
        chooseLook();
    }

    /** It turns its head for a noise, whatever it is at, if only that is not in its own feet or wings. */
    private void listen(Customer customer) {
        Noise noise = shop.noiseOf(customer);
        float far = body.at.distance(customer.at);
        boolean near = customer.inside || customer.at.distance(ShopRoom.DOOR) < 3f;
        if (!near || !Senses.hears(noise, far) || isHunting()) {
            return;
        }
        if (isAsleep()) {
            wake(customer);
        }
        if (customer.usedTo > 0 && noise != Noise.LOUD || absorbed || listens > 0f && heard == customer) {
            return;
        }
        heard = customer;
        listens = 1.1f;
        // steps are nothing new after a while
        customer.usedTo = 20 * 5;
    }

    private void look(Customer customer, float seconds) {
        heard = customer;
        listens = seconds;
    }

    private void chooseLook() {
        if (isHunting()) {
            return;
        }
        if (listens > 0f && heard != null && heard.entity >= 0 && !absorbed) {
            body.lookAt(heard.entity);
            return;
        }
        if (busyWith != null) {
            body.lookAt(busyWith);
            return;
        }
        if (job == Job.HAGGLES && haggler != null && haggler.entity >= 0) {
            body.lookAt(haggler.entity);
            return;
        }
        if (watchFor <= 0f) {
            List<Customer> there = new ArrayList<>();
            for (Customer customer : shop.customers()) {
                if (customer.entity >= 0 && (customer.inside || customer.at.distance(ShopRoom.DOOR) < 5f)) {
                    there.add(customer);
                }
            }
            boolean rests = watched != null || there.isEmpty();
            there.remove(watched);
            if (rests) {
                // somewhere in its shop, for a moment
                watched = null;
                watchFor = 1.5f + random().nextFloat();
                float side = (random().nextFloat() - 0.5f) * 5f;
                body.lookAt(new Vector3f(side, 1.2f + random().nextFloat(), 3f + random().nextFloat() * 3f));
            } else {
                watched = there.get(random().nextInt(there.size()));
                watchFor = 2f + 1.6f * random().nextFloat();
            }
        }
        if (watched != null) {
            if (watched.entity < 0) {
                watched = null;
                watchFor = 0f;
            } else {
                body.lookAt(watched.entity);
            }
        }
    }

    /** An empty place on a shelf does not escape it for long. */
    private void missGoods(float seconds) {
        Good gap = null;
        for (Good good : Good.values()) {
            if (shop.stock().where(good) != Where.THIEF) {
                missed.remove(good);
            } else if (!missed.contains(good) && sees(new Vector3f(ShopRoom.shelf(good).at()).add(0f, 0.2f, 0f))) {
                gap = good;
            }
        }
        if (gap == null) {
            gapFor = Math.max(0f, gapFor - seconds * 0.5f);
            return;
        }
        gapFor += seconds;
        if (gapFor < 1.6f) {
            return;
        }
        gapFor = 0f;
        missed.add(gap);
        Customer who = shop.customerOf(shop.stock().holder(gap));
        say(Line.GAP, null, word(gap));
        play("ruffle");
        if (who == null) {
            return;
        }
        if (who.inside) {
            who.suspicion.see(Seen.CARRYING, 0.28f);
            look(who, 3.5f);
        } else {
            // through the door, and after them
            alarm(who);
        }
    }

    // ==== minding the shop

    private void mind(float seconds) {
        if (!script.isOver()) {
            return;
        }
        absorbed = false;
        busyWith = null;
        if (isAsleep()) {
            if (alone == 0f && dozing++ % 80 == 79) {
                body.feel(Mood.SLEEPY, 5f);
            }
            return;
        }
        if (shop.onCounter() != null) {
            // left there as it flew after a thief
            putAway(false);
            return;
        }
        Order order = orders.poll();
        if (order != null) {
            if (shop.stock().isOnShelf(order.good) && order.customer.entity >= 0) {
                fetch(order.customer, order.good);
            }
            return;
        }
        nextWhim -= seconds;
        if (alone > NAPS) {
            body.gait = Gait.DOZE;
            body.mood = Mood.SLEEPY;
            dozing = 0;
            return;
        }
        if (nextWhim <= 0f) {
            whim();
        }
    }

    /** What it does by itself shows what it is proud of today. */
    private void whim() {
        nextWhim = 7f + 6f * random().nextFloat();
        int what = random().nextInt(10);
        if (what < 5) {
            switch (pride) {
                case FEATHERS -> preen();
                case SHOP -> write();
                case WISDOM -> think();
            }
        } else if (what < 7) {
            switch (random().nextInt(3)) {
                case 0 -> preen();
                case 1 -> write();
                default -> think();
            }
        } else if (what == 7) {
            script.run(() -> play("ruffle")).pause(KeeperBody.seconds("ruffle"));
        } else if (silent > 12f) {
            say(alone > 0f ? Line.ALONE : Line.WHAT_NEED, null);
        }
    }

    /** With its beak in its feathers, or its glasses in its book, it sees nothing: a moment for who has watched it. */
    private void preen() {
        script.run(() -> play("preen")).pause(0.5f)
                .run(() -> absorb(new Vector3f(body.at).add(Place.way(body.yaw).mul(0.5f)).add(0.3f, 1f, 0f)))
                .pause(2.0f).run(this::looksUp).pause(0.5f);
    }

    private void write() {
        script.run(() -> play("note")).pause(0.4f)
                .run(() -> absorb(new Vector3f(body.at).add(Place.way(body.yaw).mul(0.7f)).add(0f, 1.1f, 0f)))
                .pause(1.9f).run(this::looksUp).pause(0.5f);
    }

    private void think() {
        script.run(() -> {
            play("think");
            body.feel(Mood.THINKING, 2.6f);
            busyWith = new Vector3f(1.2f, 4.2f, 1.5f);
        }).pause(2.4f).run(() -> busyWith = null);
    }

    private void absorb(Vector3f by) {
        busyWith = by;
        absorbed = true;
    }

    private void looksUp() {
        busyWith = null;
        absorbed = false;
    }

    private void wake(Customer by) {
        body.gait = Gait.STAND;
        body.feel(Mood.SHOCKED, 0.9f);
        play("wake");
        look(by, 2f);
        say(Line.WAKES, by);
        nextWhim = 8f;
    }

    /** {@code customer} has come in, over the threshold. */
    void entered(Customer customer, boolean chimes) {
        if (chimes && isAsleep()) {
            wake(customer);
        }
        if (isAsleep() || job != Job.MINDS || !script.isOver()) {
            return;
        }
        look(customer, 2.5f);
        script.run(() -> {
            play("greet");
            body.feel(Mood.PLEASED, 2.5f);
            say(Line.GREET, customer);
        }).pause(KeeperBody.seconds("greet"));
    }

    void left(Customer customer) {
        if (!isAsleep() && job == Job.MINDS && script.isOver() && shop.stock().heldBy(customer.entity) == null && sees(customer.at)) {
            look(customer, 2f);
            script.run(() -> play("farewell")).pause(KeeperBody.seconds("farewell"));
        }
    }

    /** The bell on the counter. */
    void rung(Customer customer) {
        if (isAsleep()) {
            wake(customer);
        } else if (!isHunting()) {
            look(customer, 2f);
            if (job == Job.MINDS && script.isOver()) {
                say(Line.WHAT_NEED, customer);
            } else if (job != Job.MINDS && customer != haggler) {
                say(Line.BUSY, customer);
            }
        }
    }

    /** {@code customer} has stepped up to talk. */
    void approached(Customer customer) {
        if (isAsleep()) {
            wake(customer);
        }
        if (job == Job.MINDS && script.isOver()) {
            look(customer, 2f);
            if (silent > 3f) {
                say(Line.WHAT_NEED, customer);
            }
        }
    }

    void begins(Customer customer, Errand errand) {
        pride = Topic.values()[random().nextInt(Topic.values().length)];
        if (job == Job.MINDS) {
            script.clear();
            looksUp();
            play("nod");
            script.pause(KeeperBody.seconds("nod"));
        }
        body.feel(Mood.PLEASED, 3f);
        say(Line.of("ERRAND", errand), customer);
    }

    /** {@code customer}'s errand is over. */
    void ended(Customer customer) {
        orders.removeIf(order -> order.customer == customer);
        if (customer.shopping != null) {
            customer.score();
        }
        if (customer.shopping == null || isHunting()) {
            return;
        }
        switch (customer.shopping.state()) {
            case WON -> {
                body.feel(Mood.PLEASED, 6f);
                say(Line.WON, customer);
            }
            case CLOSED -> {
                body.feel(Mood.SLEEPY, 4f);
                say(Line.CLOSED, customer);
            }
            case BARRED -> say(Line.BARRED, customer);
            default -> {}
        }
    }

    void lastMinute(Customer customer) {
        if (!isHunting() && customer.inside) {
            say(Line.LAST_MINUTE, customer);
        }
    }

    /** Somebody has struck it. */
    void struck(Customer customer) {
        if (isHunting() || body.mood == Mood.OFFENDED) {
            return;
        }
        if (isAsleep()) {
            wake(customer);
            return;
        }
        customer.mood = Math.max(-3, customer.mood - 1);
        look(customer, 3f);
        body.feel(Mood.OFFENDED, 3f);
        if (script.isOver()) {
            play("scold");
        }
    }

    // ==== fetching

    /** Whether the order is taken. */
    boolean order(Customer customer, Good good) {
        if (isAsleep()) {
            wake(customer);
        }
        if (!shop.stock().isOnShelf(good)) {
            if (!isHunting()) {
                say(Line.NOTHING_THERE, customer, word(good));
            }
            return false;
        }
        if (isHunting() || orders.stream().anyMatch(order -> order.customer == customer)) {
            return false;
        }
        if (job == Job.HAGGLES && haggler == customer || job == Job.WAITS && haggler == customer) {
            // another thing instead of what is there; but what it has just sold is paid for first
            if (haggle == null || !haggle.isOver()) {
                putAway(false);
            }
        } else if (job != Job.MINDS) {
            say(Line.BUSY, customer);
        } else if (absorbed || !script.isOver()) {
            script.clear();
            looksUp();
        }
        orders.add(new Order(customer, good));
        return true;
    }

    private void fetch(Customer customer, Good good) {
        job = Job.FETCHES;
        haggler = customer;
        ShopRoom.Spot spot = ShopRoom.shelf(good);
        say(spot.isHigh() ? Line.FETCH_HIGH : Line.FETCH, customer, word(good));
        look(customer, 0.8f);
        script.run(() -> play("nod")).pause(0.6f);
        goTo(spot);
        // its eyes are on what it takes, and nowhere else
        script.run(() -> {
            play(spot.isHigh() ? "take_high" : "take_low");
            absorb(new Vector3f(spot.at()).add(0f, 0.2f, 0f));
        }).pause(spot.isHigh() ? 0.95f : 0.80f).run(() -> {
            if (shop.stock().isOnShelf(good)) {
                hold(good);
            }
        }).pause(spot.isHigh() ? 0.85f : 1.1f);
        comeHome(spot);
        script.run(() -> {
            if (shop.stock().where(good) != Where.KEEPER) {
                // somebody was quicker
                script.clear();
                looksUp();
                say(Line.NOTHING_THERE, customer, word(good));
                job = Job.MINDS;
            }
        });
        script.run(() -> {
            play("put");
            busyWith = ShopRoom.ON_COUNTER;
        }).pause(0.74f).run(() -> {
            shop.stock().put(good, Where.COUNTER);
            shop.changed();
        }).pause(0.6f).run(() -> {
            busyWith = null;
            laid(good);
        });
    }

    /** On its feet or its wings to where it can reach {@code spot}. */
    private void goTo(ShopRoom.Spot spot) {
        Vector3f there = new Vector3f(spot.at()).add(0f, 0.2f, 0f);
        if (isOnFoot(spot)) {
            List<Vector3f> path = new ArrayList<>(ShopRoom.hatch());
            path.add(standsAt(spot));
            walk(path, Gait.HURRY, GOES);
            turn(Place.yaw(standsAt(spot), spot.at()));
        } else {
            rise();
            List<Vector3f> path = new ArrayList<>(over(spot));
            path.add(hangsAt(spot));
            fly(path, FLIES);
            script.then((seconds, time) -> {
                body.gait = Gait.HOVER;
                busyWith = there;
                boolean turned = body.turn(Place.yaw(hangsAt(spot), spot.at()), seconds);
                boolean still = body.fly(hangsAt(spot), 1.5f, 0.05f, true, seconds);
                return turned && still || time > 1.5f;
            });
        }
    }

    private void comeHome(ShopRoom.Spot spot) {
        if (isOnFoot(spot)) {
            List<Vector3f> path = new ArrayList<>(ShopRoom.hatch());
            Collections.reverse(path);
            path.add(ShopRoom.HOME);
            script.run(this::looksUp);
            walk(path, Gait.WALK, CARRIES);
        } else {
            script.run(this::looksUp);
            List<Vector3f> path = new ArrayList<>(over(spot));
            Collections.reverse(path);
            path.add(new Vector3f(ShopRoom.HOME).add(0f, 0.9f, 0f));
            fly(path, FLIES);
            settle(ShopRoom.HOME);
        }
        turn((float) Math.PI);
    }

    private static boolean isOnFoot(ShopRoom.Spot spot) {
        return !spot.isHigh() && spot.at().x < 0f;
    }

    /** Where it stands before a low shelf. */
    private static Vector3f standsAt(ShopRoom.Spot spot) {
        Vector3f way = Place.way(spot.yaw());
        return new Vector3f(spot.at().x + way.x * 0.95f, ShopRoom.FLOOR, spot.at().z + way.z * 0.95f);
    }

    /** Where it hangs in the air before {@code spot}, its feet about what stands there. */
    private static Vector3f hangsAt(ShopRoom.Spot spot) {
        Vector3f way = Place.way(spot.yaw());
        return new Vector3f(spot.at()).add(way.mul(0.62f)).add(0f, 0.18f, 0f);
    }

    /** The way through the air of the shop: over the counter, under the lamps. */
    private static List<Vector3f> over(ShopRoom.Spot spot) {
        if (spot.isBehindCounter()) {
            return List.of();
        }
        float side = Math.signum(spot.at().x);
        return List.of(new Vector3f(side * 0.95f, 1.45f, -1.7f), new Vector3f(side * 2.5f, 1.5f, spot.at().z * 0.5f - 0.3f));
    }

    private void walk(List<Vector3f> path, Gait gait, float speed) {
        for (Vector3f to : path) {
            script.then((seconds, time) -> {
                body.gait = gait;
                return body.walk(to, speed, seconds);
            });
        }
        script.run(() -> body.gait = Gait.STAND);
    }

    private void turn(float yaw) {
        script.then((seconds, time) -> {
            boolean there = body.turn(yaw, seconds);
            if (!body.gait.isInAir()) {
                body.gait = there ? Gait.STAND : Gait.WALK;
            }
            return there;
        });
    }

    private void rise() {
        script.run(() -> {
            busyWith = null;
            play("take_off");
        }).pause(0.42f).then((seconds, time) -> {
            body.gait = Gait.HOVER;
            return body.fly(new Vector3f(body.at.x, ShopRoom.FLOOR + 0.9f, body.at.z), 2.6f, 0.25f, true, seconds) || time > 0.6f;
        });
    }

    private void fly(List<Vector3f> path, float speed) {
        for (int i = 0; i < path.size(); i++) {
            Vector3f to = path.get(i);
            boolean last = i == path.size() - 1;
            script.then((seconds, time) -> {
                body.gait = body.speed() > 1.2f ? Gait.FLY : Gait.HOVER;
                return body.fly(to, speed, last ? 0.12f : 0.7f, last, seconds) || time > 6f;
            });
        }
    }

    /** Comes down where it stands. */
    private void settle(Vector3f at) {
        script.run(() -> play("land")).then((seconds, time) -> {
            body.gait = Gait.HOVER;
            return body.fly(at, 2.4f, 0.06f, true, seconds) || time > 1.2f;
        }).run(() -> {
            body.gait = Gait.STAND;
            body.at.set(at);
        });
    }

    // ==== haggling

    /** {@code good} is on the counter now. */
    private void laid(Good good) {
        if (haggler == null || !haggler.isOnErrand()) {
            putAway(true);
        } else if (isHere(haggler)) {
            beginHaggle(good);
        } else {
            job = Job.WAITS;
            goneFor = 0f;
            play("beckon");
            say(Line.GONE, haggler, word(good));
        }
    }

    /** Whether {@code customer} is before the counter. */
    private boolean isHere(Customer customer) {
        return customer.entity >= 0 && (customer.atCounter || customer.inside && customer.at.distance(ShopRoom.ON_COUNTER) < 3.4f);
    }

    private void wait(float seconds) {
        if (!script.isOver() || haggler == null) {
            return;
        }
        Good good = shop.onCounter();
        if (good == null) {
            // taken from the counter
            job = Job.MINDS;
            return;
        }
        goneFor += seconds;
        if (isHere(haggler)) {
            beginHaggle(good);
        } else if (goneFor > WAITS || haggler.entity < 0) {
            putAway(true);
        }
    }

    private void beginHaggle(Good good) {
        job = Job.HAGGLES;
        goneFor = 0f;
        haggle = new Haggle(good, pride, shop.stock().flaw(good) >= 0, haggler.mood, new Random(random().nextLong()));
        answer(Answer.ASKS);
    }

    private void attend(float seconds) {
        if (haggler == null || haggle == null) {
            job = Job.MINDS;
            return;
        }
        Good good = shop.onCounter();
        if (good == null && !haggle.isOver()) {
            endHaggle();
            job = Job.MINDS;
            return;
        }
        if (!script.isOver()) {
            return;
        }
        if (haggle.isOver()) {
            if (good == null) {
                endHaggle();
                job = Job.MINDS;
            } else {
                putAway(false);
            }
            return;
        }
        goneFor = isHere(haggler) && haggler.isOnErrand() ? 0f : goneFor + seconds;
        if (goneFor > 9f) {
            putAway(true);
        }
    }

    void offer(Customer customer, int coins) {
        if (!mayTalk(customer) || coins <= 0) {
            return;
        }
        if (coins > customer.shopping.purse()) {
            tooPoor(customer);
        } else {
            answer(haggle.offer(coins));
        }
    }

    private void tooPoor(Customer customer) {
        play("shake");
        say(Line.TOO_POOR, customer, haggle.ask());
    }

    void accept(Customer customer) {
        if (!mayTalk(customer)) {
            return;
        }
        if (haggle.ask() > customer.shopping.purse()) {
            tooPoor(customer);
            return;
        }
        answer(haggle.accept());
    }

    void praise(Customer customer, Topic topic) {
        if (mayTalk(customer)) {
            Answer answer = haggle.praise(topic);
            told = topic;
            answer(answer);
        }
    }

    void point(Customer customer, int spot) {
        if (mayTalk(customer)) {
            int flaw = shop.stock().flaw(haggle.good());
            answer(haggle.pointAt(flaw >= 0 && spot == flaw));
        }
    }

    void walkAway(Customer customer) {
        if (mayTalk(customer)) {
            answer(haggle.walkAway());
        }
    }

    /** What it was praised for last. */
    private Topic told = Topic.FEATHERS;

    private boolean mayTalk(Customer customer) {
        return job == Job.HAGGLES && haggle != null && !haggle.isOver() && customer == haggler && customer.isOnErrand();
    }

    /** Shows and says what it makes of it. */
    private void answer(Answer answer) {
        Customer to = haggler;
        Good good = haggle.good();
        int ask = haggle.ask();
        to.mood = haggle.mood();
        script.clear();
        looksUp();
        switch (answer) {
            case ASKS -> says("present", Mood.CALM, Line.ASKS, word(good), ask);
            case SOLD -> {
                says("coins", Mood.PLEASED, ask >= good.price() * 0.9f ? Line.SOLD_DEAR : Line.SOLD, word(good), ask);
                sell(to, good, ask);
            }
            case LOWER -> says("think", Mood.THINKING, Line.LOWER, ask);
            case FIRM -> says("shake", Mood.CALM, Line.FIRM, ask);
            case INSULTED -> says("offended", Mood.OFFENDED, Line.INSULTED, word(good), ask);
            case AGAIN -> says("shrug", Mood.OFFENDED, Line.AGAIN, ask);
            case FLATTERED -> says("laugh", Mood.LAUGHING, Line.of("FLATTERED", told), ask);
            case UNMOVED -> says("shrug", Mood.CALM, Line.of("UNMOVED", told), ask);
            case SEES_THROUGH -> says("shake", Mood.OFFENDED, Line.SEES_THROUGH, ask);
            case ADMITS -> says("nod", Mood.SAD, Line.of("ADMITS", good.flaw()), ask);
            case NO_FLAW -> says("offended", Mood.OFFENDED, Line.NO_FLAW, word(good), ask);
            case KNOWN -> says("nod", Mood.CALM, Line.KNOWN, ask);
            case CALLS_BACK -> says("beckon", Mood.SHOCKED, Line.CALLS_BACK, ask);
            case LETS_GO -> says("shrug", Mood.SAD, Line.LETS_GO, word(good));
            case PUTS_AWAY -> says("offended", Mood.OFFENDED, Line.PUTS_AWAY, word(good));
        }
        shop.setDeal(Deal.of(to.entity, haggle, answer, ++answers));
    }

    private void says(String clip, Mood mood, Line line, Object... args) {
        play(clip);
        body.feel(mood, mood == Mood.CALM ? 0.1f : KeeperBody.seconds(clip) + 0.4f);
        say(line, haggler, args);
        // the good does not go back on its shelf before it has had its say
        if (haggle.isOver()) {
            script.pause(KeeperBody.seconds(clip) * 0.8f);
        }
    }

    private void sell(Customer to, Good good, int price) {
        script.clear();
        script.pause(0.55f).run(() -> {
            shop.sold(to, good, price);
            shop.stock().put(good, Where.GONE);
            shop.restock(good);
            shop.changed();
        }).pause(KeeperBody.seconds("coins") - 0.55f);
    }

    private void endHaggle() {
        haggle = null;
        haggler = null;
        shop.setDeal(null);
    }

    /** Takes what is on the counter back to its shelf. */
    private void putAway(boolean speaks) {
        Good good = shop.onCounter();
        Customer to = haggler;
        endHaggle();
        if (good == null) {
            job = Job.MINDS;
            return;
        }
        if (speaks) {
            say(Line.PUTS_AWAY, to, word(good));
        }
        job = Job.PUTS_AWAY;
        script.clear();
        looksUp();
        script.run(() -> {
            play("take");
            busyWith = ShopRoom.ON_COUNTER;
        }).pause(0.76f).run(() -> hold(good)).pause(0.7f);
        shelve(good);
    }

    private void hold(Good good) {
        shop.stock().put(good, Where.KEEPER);
        shop.changed();
    }

    /** With {@code good} in its wings: to its shelf, and home. */
    private void shelve(Good good) {
        ShopRoom.Spot spot = ShopRoom.shelf(good);
        goTo(spot);
        script.run(() -> {
            play(spot.isHigh() ? "take_high" : "put");
            absorb(new Vector3f(spot.at()).add(0f, 0.2f, 0f));
        }).pause(spot.isHigh() ? 0.95f : 0.74f).run(() -> {
            shop.stock().put(good, Where.SHELF);
            shop.changed();
        }).pause(0.6f);
        comeHome(spot);
        script.run(() -> job = Job.MINDS);
    }

    // ==== the thief

    void alarm(Customer thief) {
        if (isHunting()) {
            return;
        }
        this.thief = thief;
        job = Job.HUNTS;
        misses = 0;
        lost = 0f;
        huntFor = 0f;
        aimFor = 0f;
        restFor = 0f;
        lastSeen.set(thief.at);
        script.clear();
        looksUp();
        drop();
        if (shop.deal() != null) {
            // whoever haggles has to wait, and ask for it again
            endHaggle();
        }
        orders.clear();
        body.gait = body.gait.isInAir() ? Gait.HOVER : Gait.STAND;
        body.hunted = thief.entity;
        body.lookAt(thief.entity);
        body.feel(Mood.SHOCKED, 0.65f);
        play("shock");
        say(Line.ALARM, thief);
        shop.changed();
        script.pause(0.6f).run(() -> {
            body.feel(Mood.ANGRY, 60f);
            play("take_off");
        }).pause(0.42f).then((seconds, time) -> {
            body.gait = Gait.HOVER;
            return body.fly(new Vector3f(body.at.x, 1.5f, body.at.z), 4f, 0.3f, false, seconds) || time > 0.5f;
        });
    }

    /** Whatever it has in its wings goes where there is room. */
    private void drop() {
        for (Good good : Good.values()) {
            if (shop.stock().where(good) == Where.KEEPER) {
                shop.stock().put(good, shop.onCounter() == null ? Where.COUNTER : Where.SHELF);
            }
        }
    }

    private void hunt(float seconds) {
        if (thief == null || thief.entity < 0 || shop.stock().heldBy(thief.entity) == null) {
            // gave it back, or is gone from the world
            comeBack(Mood.CALM, null);
            return;
        }
        if (!script.isOver()) {
            return;
        }
        huntFor += seconds;
        Vector3f eyes = shop.eyesOf(thief.entity);
        boolean seen = eyes != null && ShopRoom.isOpenBetween(body.eyes(), eyes) && shop.isClear(body.eyes(), eyes);
        lost = seen ? 0f : lost + seconds;
        if (seen) {
            lastSeen.set(thief.at);
        }
        if (misses >= TRIES) {
            escaped(Line.GIVES_UP);
            return;
        }
        if (lost > LOSES || Math.hypot(thief.at.x, thief.at.z) > LEASH || huntFor > 45f) {
            escaped(Line.LOST_SIGHT);
            return;
        }
        switch (body.dive) {
            case NONE -> close(seen, seconds);
            case AIMS -> aim(seconds);
            case COMES -> come(seconds);
        }
    }

    /** Gets above and behind them, or to the door first. */
    private void close(boolean seen, float seconds) {
        restFor -= seconds;
        boolean in = Math.hypot(body.at.x, body.at.z) < ShopRoom.OUTSIDE;
        boolean out = Math.hypot(lastSeen.x, lastSeen.z) > ShopRoom.OUTSIDE;
        Vector3f to;
        if (in && out) {
            to = body.at.z < 3f ? new Vector3f(0f, 1.35f, 4.4f) : new Vector3f(0f, 1.5f, 8f);
        } else if (!in && !out) {
            to = Math.abs(body.at.x) > 1.2f || body.at.z < 6f ? new Vector3f(0f, 1.6f, 8.6f) : new Vector3f(0f, 1.35f, 3f);
        } else {
            Vector3f away = new Vector3f(body.at).sub(lastSeen);
            away.y = 0f;
            float far = away.length();
            away.mul(far < 1e-3f ? 0f : 4.2f / far);
            float high = out ? 3.0f : 1.2f;
            to = new Vector3f(lastSeen).add(away).add(0f, high, 0f);
            to.y = Math.max(to.y, shop.groundAt(body.at) + (out ? 1.6f : 0.6f));
            boolean near = far < (out ? 8f : 6f);
            if (seen && near && restFor <= 0f) {
                body.dive = Keeper.Dive.AIMS;
                aimFor = 0f;
                return;
            }
        }
        body.gait = Gait.FLY;
        body.fly(to, HUNTS, 0.5f, false, seconds);
    }

    /** Hangs there, and fixes on where they will be: from here on it does not turn any more. */
    private void aim(float seconds) {
        if (aimFor == 0f) {
            play("threat");
        }
        aimFor += seconds;
        body.gait = Gait.HOVER;
        Vector3f run = new Vector3f(thief.at).sub(thief.was).mul(1f / seconds);
        run.y = 0f;
        if (run.length() > 9f) {
            run.normalize(9f);
        }
        if (aimFor < AIMS * 0.6f) {
            float far = body.at.distance(thief.at);
            body.aim.set(thief.at).fma(AIMS * 0.4f + far / DIVES, run);
        }
        Vector3f hold = new Vector3f(body.aim).sub(body.at).normalize().mul(-0.6f).add(body.at).add(0f, 0.4f * seconds, 0f);
        body.fly(hold, 2f, 0.1f, true, seconds);
        body.turn(Place.yaw(body.at, body.aim), seconds);
        if (aimFor >= AIMS) {
            body.dive = Keeper.Dive.COMES;
            rush.set(body.aim).add(0f, 0.35f, 0f).sub(body.at);
            rushed = rush.length() + 2.2f;
            play("grab");
        }
    }

    private void come(float seconds) {
        body.gait = Gait.GLIDE;
        float step = DIVES * seconds;
        rushed -= step;
        // over the ground, not into it
        if (body.at.y < body.aim.y + 0.4f) {
            rush.y = 0f;
        }
        body.rush(rush, DIVES, seconds);
        Vector3f there = new Vector3f(thief.at).add(0f, 0.5f, 0f);
        if (distance(there, new Vector3f(body.at).fma(-seconds, new Vector3f(rush).normalize(DIVES)), body.at) < CATCHES) {
            caught();
            return;
        }
        if (rushed <= 0f) {
            body.dive = Keeper.Dive.NONE;
            misses++;
            restFor = 1.1f;
            if (misses < TRIES) {
                say(Line.MISSED, thief);
            }
        }
    }

    /** From {@code point} to the nearest place between {@code from} and {@code to}. */
    private static float distance(Vector3f point, Vector3f from, Vector3f to) {
        Vector3f way = new Vector3f(to).sub(from);
        float t = Math.clamp(new Vector3f(point).sub(from).dot(way) / Math.max(1e-6f, way.lengthSquared()), 0f, 1f);
        return new Vector3f(from).fma(t, way).distance(point);
    }

    private void caught() {
        Customer who = thief;
        Good good = shop.stock().heldBy(who.entity);
        body.dive = Keeper.Dive.NONE;
        job = Job.CARRIES;
        if (good != null) {
            hold(good);
        }
        if (!shop.lift(who)) {
            // cannot be carried off, as somebody in a boat: that is that
            shop.strike(who);
            comeBack(Mood.ANGRY, good);
            return;
        }
        body.gait = Gait.HAUL;
        say(Line.CAUGHT, who);
        body.feel(Mood.LAUGHING, 60f);
        body.lookAt(ShopRoom.TROUGH);
        Vector3f trough = ShopRoom.TROUGH;
        float high = 6.2f;
        boolean inside = Math.hypot(body.at.x, body.at.z) < ShopRoom.OUTSIDE;
        if (inside) {
            carry(new Vector3f(0f, 2.0f, 3.6f), 0.8f);
            carry(new Vector3f(0f, 2.1f, 9.2f), 0.8f);
        }
        script.then((seconds, time) -> {
            Vector3f to = new Vector3f(body.at.x, body.at.y, body.at.z).lerp(trough, 0.12f);
            to.y = Math.max(high, shop.groundAt(body.at) + 4f);
            return body.fly(to, 6f, 0.5f, false, seconds) || body.at.y > to.y - 0.4f || time > 2.5f;
        });
        // round by the front: not through the roof
        script.then((seconds, time) -> {
            Vector3f to = new Vector3f(trough.x, high + 0.4f, trough.z);
            if (body.at.z < 5f && Math.hypot(body.at.x, body.at.z) < 12f) {
                to.set(Math.signum(body.at.x + 0.01f) * 10f, high + 1f, 8f);
            }
            return body.fly(to, 7f, 0.5f, body.at.distance(to) < 4f, seconds)
                    && Math.hypot(body.at.x - trough.x, body.at.z - trough.z) < 1f || time > 14f;
        });
        script.then((seconds, time) -> {
            body.fly(new Vector3f(trough.x, 4.6f, trough.z), 4f, 0.1f, true, seconds);
            return time > 1.3f;
        }).run(() -> {
            play("drop");
            say(Line.DROPS, who);
        }).pause(0.18f).run(() -> {
            shop.drop();
            body.gait = Gait.HOVER;
        }).pause(1.3f).run(() -> {
            shop.strike(who);
            comeBack(Mood.ANGRY, good);
        });
    }

    /** Who hangs from it is out of its talons too early: dead, called away, or about to leave the world. They were caught all the same. */
    void robbed() {
        shop.drop();
        if (job == Job.CARRIES && thief != null) {
            shop.strike(thief);
            comeBack(Mood.ANGRY, held());
        }
    }

    /** What it has in its wings or talons, or null. */
    @Nullable
    private Good held() {
        for (Good good : Good.values()) {
            if (shop.stock().where(good) == Where.KEEPER) {
                return good;
            }
        }
        return null;
    }

    private void carry(Vector3f to, float near) {
        script.then((seconds, time) -> body.fly(to, 5.5f, near, false, seconds) || time > 4f);
    }

    private void escaped(Line line) {
        Customer who = thief;
        say(line, who);
        shop.stolen(who);
        comeBack(Mood.SAD, null);
    }

    /** Home, with {@code good} to be put back on its shelf, or with nothing. */
    private void comeBack(Mood mood, @Nullable Good good) {
        thief = null;
        body.hunted = -1;
        body.dive = Keeper.Dive.NONE;
        job = Job.PUTS_AWAY;
        script.clear();
        body.feel(mood, 6f);
        busyWith = new Vector3f(ShopRoom.HOME).add(0f, 1.2f, 0f);
        if (Math.hypot(body.at.x, body.at.z) > ShopRoom.INSIDE - 0.6f) {
            fly(List.of(
                    new Vector3f(0f, 2.2f, 10.5f), new Vector3f(0f, 1.35f, 7f), new Vector3f(0f, 1.35f, 3.6f),
                    new Vector3f(-0.95f, 1.4f, -1.4f)), 6.5f);
        } else if (ShopRoom.isBeforeCounter(body.at)) {
            fly(List.of(new Vector3f(-0.95f, 1.4f, -1.4f)), 5f);
        }
        fly(List.of(new Vector3f(ShopRoom.HOME).add(0f, 0.9f, 0f)), 4f);
        settle(ShopRoom.HOME);
        turn((float) Math.PI);
        script.run(() -> busyWith = null);
        if (good != null) {
            shelve(good);
        } else {
            script.run(() -> job = Job.MINDS);
        }
    }
}
