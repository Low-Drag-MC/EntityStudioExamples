package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One battle: all that is on the floor and what both sides own. It changes only by {@link #give orders} and by
 * {@link #step}, and always the same way.
 */
public final class World {

    /** Steps a second. */
    public static final int STEPS = 20;
    static final float DT = 1f / STEPS;

    /** What each side begins with. */
    static final int WORKERS = 5;
    static final int BUTTONS = 200;
    static final int MATCHES = 120;
    /** However much there is to sleep in, no side has more than this. */
    public static final int MOST_BEDS = 90;
    /** A side hears of an attack only so often. */
    private static final int ALARM_EACH = 9 * STEPS;

    final Layout layout;
    final Ground ground;
    /** The ground with what is only laid out as well: nothing else may be built there. */
    final Ground plan;
    final Ways ways;
    final Dice dice;
    final Crowd crowd;

    final List<Unit> units = new ArrayList<>();
    final List<Building> buildings = new ArrayList<>();
    final List<Pile> piles = new ArrayList<>();
    final List<Camp> camps = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    private final Map<Integer, Thing> things = new HashMap<>();
    private final Purse[] purses = {new Purse(), new Purse()};
    private final int[] alarmed = {-10_000, -10_000};
    private final int[] alarm = new int[2];

    private final Orders orders;
    private final Combat combat;
    final Labour labour;
    final Motion motion;

    private List<Event> events = new ArrayList<>();
    private int nextId = 1;
    int now;
    @Nullable
    private Side winner;

    public World(Layout layout, long seed) {
        this.layout = layout;
        ground = new Ground(layout.wide(), layout.deep());
        plan = new Ground(layout.wide(), layout.deep());
        ways = new Ways(ground);
        dice = new Dice(seed);
        crowd = new Crowd(ground);
        orders = new Orders(this);
        combat = new Combat(this);
        labour = new Labour(this);
        motion = new Motion(this);
        for (Layout.Obstacle obstacle : layout.obstacles()) {
            take(obstacle.column(), obstacle.row(), obstacle.what().across, obstacle.what().down);
        }
        for (Layout.Heap heap : layout.heaps()) {
            Pile pile = add(new Pile(nextId++, heap.goods(), heap.column(), heap.row(), heap.amount()));
            piles.add(pile);
            take(heap.column(), heap.row(), Pile.CELLS, Pile.CELLS);
        }
        for (Layout.Spot spot : layout.camps()) {
            camps.add(add(new Camp(nextId++, spot.column() * Ground.CELL, spot.row() * Ground.CELL)));
        }
        for (Side side : Side.values()) {
            Layout.Spot spot = layout.keeps().get(side.ordinal());
            Building keep = place(side, BuildingType.KEEP, spot.column(), spot.row());
            finish(keep);
            Purse purse = purse(side);
            purse.buttons = BUTTONS;
            purse.matches = MATCHES;
            for (int i = 0; i < WORKERS; i++) {
                come(UnitType.of(side, Role.WORKER), keep);
            }
        }
        crowd.sort(units);
        countBeds();
        events.clear();
    }

    private void take(int column, int row, int across, int down) {
        ground.take(column, row, across, down, true);
        plan.take(column, row, across, down, true);
    }

    private <T extends Thing> T add(T thing) {
        things.put(thing.id, thing);
        return thing;
    }

    /** One twentieth of a second. */
    public void step() {
        if (winner != null) {
            return;
        }
        now++;
        crowd.sort(units);
        for (Building building : buildings) {
            building.chased = 0;
            building.hands = 0;
        }
        for (Unit unit : units) {
            unit.chased = 0;
        }
        for (Unit unit : units) {
            Thing target = unit.target == 0 ? null : things.get(unit.target);
            if (target != null) {
                target.chased++;
            }
        }
        for (Unit unit : units) {
            unit.wantX = 0f;
            unit.wantZ = 0f;
            if (!combat.goesOnStriking(unit)) {
                unit.act = Unit.Act.STAND;
                decide(unit);
            }
        }
        motion.move();
        for (Building building : List.copyOf(buildings)) {
            if (building.life <= 0) {
                continue;
            }
            if (!building.stands && isTrodden(building)) {
                raze(building);
                continue;
            }
            labour.goOn(building);
            if (building.finished) {
                train(building);
                combat.guard(building);
            }
        }
        combat.land();
        holdCamps();
        bury();
        countBeds();
    }

    private void decide(Unit unit) {
        switch (unit.task) {
            case IDLE, HOLD, ADVANCE, ATTACK -> combat.decide(unit);
            case MOVE -> {
                if (motion.arrives(unit)) {
                    rest(unit);
                }
            }
            case GATHER, RETURN, BUILD -> labour.decide(unit);
        }
    }

    /** It has done what it was told, and stays where it is. */
    void rest(Unit unit) {
        unit.task = Unit.Task.IDLE;
        unit.goalId = 0;
        unit.target = 0;
        unit.via = -1;
        unit.returns = false;
        unit.postX = unit.x;
        unit.postZ = unit.z;
        unit.pace = unit.type.speed;
    }

    /** Does what a side wants done, or says why not. */
    @Nullable
    public Refusal give(Side side, Order order) {
        return winner != null ? Refusal.NONSENSE : orders.give(side, order);
    }

    Building place(Side side, BuildingType type, int column, int row) {
        Building building = add(new Building(nextId++, side, type, column, row));
        building.life = 1;
        building.rallyX = building.x;
        building.rallyZ = building.z;
        buildings.add(building);
        plan.take(column, row, type.cells, type.cells, true);
        tell(Event.Kind.LAID, side, building.id, type.ordinal(), building.x, building.z);
        return building;
    }

    /** From now on it is in the way. */
    void raise(Building building) {
        building.stands = true;
        building.life = Math.max(1, building.type.life / 10);
        ground.take(building.column, building.row, building.cells, building.cells, true);
        for (Unit unit : units) {
            if (building.gap(unit.x, unit.z) < unit.type.radius) {
                motion.putOut(unit);
            }
        }
    }

    void finish(Building building) {
        if (!building.stands) {
            raise(building);
            building.life = building.type.life;
        }
        building.built = 2 * building.type.buildTicks;
        building.finished = true;
        tell(Event.Kind.BUILT, building.side, building.id, building.type.ordinal(), building.x, building.z);
    }

    /** Whether an enemy walks over what is only laid out: one that fights, or was sent to it. */
    private boolean isTrodden(Building building) {
        int count = crowd.near(building.x, building.z, building.half() * 1.42f + 0.2f);
        for (int i = 0; i < count; i++) {
            Unit unit = crowd.found[i];
            if (unit.side() != building.side && unit.life > 0 && (unit.type.role.fights() || unit.goalId == building.id)
                    && building.gap(unit.x, unit.z) < unit.type.radius) {
                return true;
            }
        }
        return false;
    }

    /** Pulls a building down. What was paid for what is not done yet is paid back. */
    void raze(Building building) {
        Purse purse = purse(building.side);
        if (!building.finished) {
            purse.pay(-building.type.buttons, -building.type.matches);
        }
        for (UnitType type : building.queue) {
            purse.pay(-type.buttons, -type.matches);
        }
        remove(building);
        tell(Event.Kind.RAZED, building.side, building.id, building.type.ordinal(), building.x, building.z);
    }

    /** Takes a building away: the workers on it find something else to do. */
    void remove(Building building) {
        buildings.remove(building);
        things.remove(building.id);
        plan.take(building.column, building.row, building.cells, building.cells, false);
        if (building.stands) {
            ground.take(building.column, building.row, building.cells, building.cells, false);
        }
    }

    /** A pile that is used up is no longer in the way. */
    void empty(Pile pile) {
        piles.remove(pile);
        things.remove(pile.id);
        ground.take(pile.column, pile.row, Pile.CELLS, Pile.CELLS, false);
        plan.take(pile.column, pile.row, Pile.CELLS, Pile.CELLS, false);
        tell(Event.Kind.EMPTIED, Side.TOYS, pile.id, pile.goods.ordinal(), pile.x, pile.z);
    }

    private void train(Building building) {
        if (building.queue.isEmpty()) {
            return;
        }
        UnitType type = building.queue.getFirst();
        Purse purse = purse(building.side);
        if (building.trained == 0) {
            if (purse.slept + type.beds > purse.beds) {
                if (!building.told) {
                    building.told = true;
                    tell(Event.Kind.NO_BEDS, building.side, building.id, type.ordinal(), building.x, building.z);
                }
                return;
            }
            building.told = false;
            purse.slept += type.beds;
        }
        building.trained++;
        if (building.trained >= type.trainTicks) {
            building.queue.removeFirst();
            building.trained = 0;
            Unit unit = come(type, building);
            purse.trained++;
            tell(Event.Kind.TRAINED, building.side, unit.id, type.ordinal(), unit.x, unit.z);
        }
    }

    /** Puts one somewhere without anybody paying for it: for tests and for scenes. */
    Unit put(UnitType type, float x, float z) {
        Unit unit = add(new Unit(nextId++, type, x, z));
        units.add(unit);
        return unit;
    }

    void takeAway(Unit unit) {
        units.remove(unit);
        things.remove(unit.id);
    }

    /** Someone new comes out of a building, on the side of where they are to go. */
    private Unit come(UnitType type, Building from) {
        boolean rallied = from.rallyId != 0 || from.gap(from.rallyX, from.rallyZ) > 0f;
        float toX = rallied ? from.rallyX : ground.width() / 2;
        float toZ = rallied ? from.rallyZ : ground.depth() / 2;
        float off = type.radius + (type.isBig() ? 0.2f : 0.05f);
        float x = Math.clamp(toX, from.x - from.half() - off, from.x + from.half() + off);
        float z = Math.clamp(toZ, from.z - from.half() - off, from.z + from.half() + off);
        int cell = ground.nearestOpen(x, z, type.isBig(), 0);
        // not two in one place: the crowd sorts out the rest
        Unit unit = add(new Unit(nextId++, type, ground.middleX(cell) + (dice.share() - 0.5f) * 0.1f,
                ground.middleZ(cell) + (dice.share() - 0.5f) * 0.1f));
        unit.face = (float) Math.atan2(toX - from.x, toZ - from.z);
        unit.faceTo = unit.face;
        units.add(unit);
        if (type.role == Role.WORKER && !rallied) {
            Pile pile = labour.wanted(unit);
            if (pile != null) {
                give(type.side, new Order.Gather(List.of(unit.id), pile.id));
            }
        } else if (rallied) {
            Thing target = things.get(from.rallyId);
            List<Integer> one = List.of(unit.id);
            if (target instanceof Pile && type.role == Role.WORKER) {
                give(type.side, new Order.Gather(one, target.id));
            } else {
                give(type.side, new Order.Advance(one, from.rallyX, from.rallyZ));
            }
        } else {
            give(type.side, new Order.Advance(List.of(unit.id), unit.x + (toX - from.x) * 0.06f, unit.z + (toZ - from.z) * 0.06f));
        }
        return unit;
    }

    private void holdCamps() {
        for (Camp camp : camps) {
            if (camp.owner != null && now % Camp.GIVES_EACH == 0) {
                purse(camp.owner).pay(-Camp.BUTTONS, -Camp.MATCHES);
            }
            boolean toys = false;
            boolean mice = false;
            int count = crowd.near(camp.x, camp.z, Camp.WIDE);
            for (int i = 0; i < count; i++) {
                Unit unit = crowd.found[i];
                if (unit.life > 0 && unit.type.role.fights()) {
                    toys |= unit.side() == Side.TOYS;
                    mice |= unit.side() == Side.MICE;
                }
            }
            if (toys && mice) {
                continue;
            }
            Side there = toys ? Side.TOYS : mice ? Side.MICE : null;
            if (there == null || there == camp.owner) {
                camp.taken = Math.max(0, camp.taken - 1);
            } else if (camp.taker != there && camp.taken > 0) {
                camp.taken = Math.max(0, camp.taken - 2);
            } else {
                camp.taker = there;
                camp.taken++;
                if (camp.taken >= Camp.TAKES) {
                    camp.owner = there;
                    camp.taken = 0;
                    tell(Event.Kind.TAKEN, there, camp.id, 0, camp.x, camp.z);
                }
            }
            if (camp.taken == 0) {
                camp.taker = null;
            }
        }
    }

    private void bury() {
        for (int i = units.size() - 1; i >= 0; i--) {
            Unit unit = units.get(i);
            if (unit.life <= 0) {
                units.remove(i);
                things.remove(unit.id);
                labour.letGo(unit);
                purse(unit.side()).lost++;
                purse(unit.side().other()).killed++;
                tell(Event.Kind.DIED, unit.side(), unit.id, unit.lastHurtBy, unit.x, unit.z);
            }
        }
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building building = buildings.get(i);
            if (building.life <= 0) {
                remove(building);
                purse(building.side.other()).razed++;
                tell(Event.Kind.RAZED, building.side, building.id, building.type.ordinal(), building.x, building.z);
            }
        }
        boolean toys = has(Side.TOYS, BuildingType.KEEP);
        boolean mice = has(Side.MICE, BuildingType.KEEP);
        if (!toys || !mice) {
            // both in the same step: whoever has more left
            winner = toys || !mice && left(Side.TOYS) >= left(Side.MICE) ? Side.TOYS : Side.MICE;
        }
    }

    /** What all of a side can still take. */
    private int left(Side side) {
        int left = 0;
        for (Thing thing : things.values()) {
            left += thing.side() == side ? thing.life : 0;
        }
        return left;
    }

    private void countBeds() {
        for (Side side : Side.values()) {
            int beds = 0;
            int slept = 0;
            for (Building building : buildings) {
                if (building.side == side && building.finished) {
                    beds += building.type.beds;
                    slept += building.trained > 0 ? building.queue.getFirst().beds : 0;
                }
            }
            for (Unit unit : units) {
                slept += unit.side() == side ? unit.type.beds : 0;
            }
            Purse purse = purse(side);
            purse.beds = Math.min(MOST_BEDS, beds);
            purse.slept = slept;
        }
    }

    /** Something of a side was hurt: it hears of it, but not at every blow. */
    void alarm(Thing thing) {
        Side side = thing.side();
        int weight = thing instanceof Building building ? building.type == BuildingType.KEEP ? 2 : 1 : 0;
        int since = now - alarmed[side.ordinal()];
        if (since > ALARM_EACH || weight > alarm[side.ordinal()]) {
            alarmed[side.ordinal()] = now;
            alarm[side.ordinal()] = weight;
            tell(Event.Kind.ALARM, side, thing.id, weight, thing.x, thing.z);
        }
    }

    void tell(Event.Kind kind, Side side, int id, int other, float x, float z) {
        events.add(new Event(kind, side, id, other, x, z));
    }

    /** What happened since the last time it was asked. */
    public List<Event> takeEvents() {
        List<Event> taken = events;
        events = new ArrayList<>();
        return taken;
    }

    /** Whether a finished one of these is there. */
    public boolean has(Side side, BuildingType type) {
        for (Building building : buildings) {
            if (building.side == side && building.type == type && building.finished) {
                return true;
            }
        }
        return false;
    }

    /** Gives a side the battle: the other one gave up. */
    public void giveUp(Side side) {
        if (winner == null) {
            winner = side.other();
        }
    }

    @Nullable
    public Thing thing(int id) {
        return things.get(id);
    }

    public Ground ground() {
        return ground;
    }

    /** The ground with all that stands or is laid out. */
    public Ground plan() {
        return plan;
    }

    public Layout layout() {
        return layout;
    }

    public List<Unit> units() {
        return Collections.unmodifiableList(units);
    }

    public List<Building> buildings() {
        return Collections.unmodifiableList(buildings);
    }

    public List<Pile> piles() {
        return Collections.unmodifiableList(piles);
    }

    public List<Camp> camps() {
        return Collections.unmodifiableList(camps);
    }

    public Purse purse(Side side) {
        return purses[side.ordinal()];
    }

    /** Steps since the beginning. */
    public int now() {
        return now;
    }

    @Nullable
    public Side winner() {
        return winner;
    }

    /** A number that two battles have in common only if they went the same way. */
    public long print() {
        long print = now;
        for (Unit unit : units) {
            print = print * 31 + unit.id;
            print = print * 31 + Float.floatToIntBits(unit.x);
            print = print * 31 + Float.floatToIntBits(unit.z);
            print = print * 31 + unit.life;
        }
        for (Building building : buildings) {
            print = print * 31 + building.id * 7919L + building.life;
        }
        return print * 31 + purses[0].buttons * 131L + purses[1].buttons;
    }
}
