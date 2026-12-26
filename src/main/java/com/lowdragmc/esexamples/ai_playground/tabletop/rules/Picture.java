package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What a player's game knows of a battle. The server keeps one as well, just as far as the last bytes it sent told: from
 * there it works out the next ones, so that whoever is told all of it once can go on with the same bytes as everybody else.
 * Places are in parts of a block small enough for the eye, and a unit that walks costs fifteen bits.
 */
public final class Picture {

    /** Steps from one sending to the next. */
    public static final int EACH = 2;

    /** Parts of a block, and the bits a place then takes. */
    private static final int PARTS = 256;
    private static final int PLACE = 12;
    /** A step to the side of so many bits is told as such. */
    private static final int NEAR = 6;
    /** Turns in a full round. */
    private static final int TURNS = 64;

    /** A unit as it is seen. */
    public static final class Figure {
        private int id;
        private UnitType type;
        private int x;
        private int z;
        private int face;
        private Unit.Act act = Unit.Act.STAND;
        private int life;
        /** 0 for nothing, else goods and one. */
        private int load;
        /** For a worker: it stands about. */
        private boolean idle;

        public int id() {
            return id;
        }

        public UnitType type() {
            return type;
        }

        public float x() {
            return (x + 0.5f) / PARTS;
        }

        public float z() {
            return (z + 0.5f) / PARTS;
        }

        /** In radians, 0 towards +z. While it walks the way it goes tells more. */
        public float face() {
            return face * (2 * (float) Math.PI / TURNS);
        }

        public Unit.Act act() {
            return act;
        }

        public int life() {
            return life;
        }

        @Nullable
        public Goods load() {
            return load == 0 ? null : Goods.ALL[load - 1];
        }

        public boolean isIdle() {
            return idle;
        }
    }

    /** A building as it is seen. */
    public static final class House {
        private int id;
        private Side side;
        private BuildingType type;
        private int column;
        private int row;
        private int life;
        /** Up to 127. */
        private int built;
        private boolean finished;
        private boolean stands;
        private List<UnitType> queue = List.of();
        private int trained;
        private int rallyX;
        private int rallyZ;

        public int id() {
            return id;
        }

        public Side side() {
            return side;
        }

        public BuildingType type() {
            return type;
        }

        public int column() {
            return column;
        }

        public int row() {
            return row;
        }

        public float x() {
            return (column + type.cells / 2f) * Ground.CELL;
        }

        public float z() {
            return (row + type.cells / 2f) * Ground.CELL;
        }

        public int life() {
            return life;
        }

        public float built() {
            return built / 127f;
        }

        public boolean isFinished() {
            return finished;
        }

        public boolean stands() {
            return stands;
        }

        public List<UnitType> queue() {
            return queue;
        }

        public float trained() {
            return trained / 127f;
        }

        public float rallyX() {
            return rallyX / 16f;
        }

        public float rallyZ() {
            return rallyZ / 16f;
        }

        private boolean equalsNow(House now) {
            return life == now.life && built == now.built && finished == now.finished && stands == now.stands && trained == now.trained
                    && rallyX == now.rallyX && rallyZ == now.rallyZ && queue.equals(now.queue);
        }
    }

    /** A pile as it is seen. */
    public static final class Heap {
        private int id;
        private Goods goods;
        private int column;
        private int row;
        private int whole;
        private int left;

        public int id() {
            return id;
        }

        public Goods goods() {
            return goods;
        }

        public int column() {
            return column;
        }

        public int row() {
            return row;
        }

        public float x() {
            return (column + Pile.CELLS / 2f) * Ground.CELL;
        }

        public float z() {
            return (row + Pile.CELLS / 2f) * Ground.CELL;
        }

        public int whole() {
            return whole;
        }

        public int left() {
            return left;
        }
    }

    /** A camp as it is seen: 0 for nobody, else the side and one. */
    public static final class Reel {
        private int owner;
        private int taker;
        private int taken;

        @Nullable
        public Side owner() {
            return owner == 0 ? null : Side.values()[owner - 1];
        }

        @Nullable
        public Side taker() {
            return taker == 0 ? null : Side.values()[taker - 1];
        }

        public float progress() {
            return taken / 31f;
        }

        private int all() {
            return owner | taker << 2 | taken << 4;
        }

        private void all(int all) {
            owner = all & 3;
            taker = all >> 2 & 3;
            taken = all >> 4;
        }
    }

    /** What a side owns. */
    public static final class Means {
        private int buttons;
        private int matches;
        private int slept;
        private int beds;

        public int buttons() {
            return buttons;
        }

        public int matches() {
            return matches;
        }

        public int slept() {
            return slept;
        }

        public int beds() {
            return beds;
        }
    }

    private int now;
    @Nullable
    private Side winner;
    /** By number, the oldest first. */
    private final List<Figure> figures = new ArrayList<>();
    private final List<House> houses = new ArrayList<>();
    private final List<Heap> heaps = new ArrayList<>();
    private final List<Reel> reels = new ArrayList<>();
    private final Means[] means = {new Means(), new Means()};

    public int now() {
        return now;
    }

    @Nullable
    public Side winner() {
        return winner;
    }

    public List<Figure> figures() {
        return Collections.unmodifiableList(figures);
    }

    public List<House> houses() {
        return Collections.unmodifiableList(houses);
    }

    public List<Heap> heaps() {
        return Collections.unmodifiableList(heaps);
    }

    public List<Reel> reels() {
        return Collections.unmodifiableList(reels);
    }

    public Means means(Side side) {
        return means[side.ordinal()];
    }

    @Nullable
    public Figure figure(int id) {
        int at = find(id);
        return at < 0 ? null : figures.get(at);
    }

    @Nullable
    public House house(int id) {
        for (House house : houses) {
            if (house.id == id) {
                return house;
            }
        }
        return null;
    }

    @Nullable
    public Heap heap(int id) {
        for (Heap heap : heaps) {
            if (heap.id == id) {
                return heap;
            }
        }
        return null;
    }

    /** The floor with everything taken that stands or is laid out: where one may build, by {@link Site}. */
    public Ground plan(Layout layout) {
        Ground plan = new Ground(layout.wide(), layout.deep());
        for (Layout.Obstacle obstacle : layout.obstacles()) {
            plan.take(obstacle.column(), obstacle.row(), obstacle.what().across, obstacle.what().down, true);
        }
        for (Heap heap : heaps) {
            plan.take(heap.column, heap.row, Pile.CELLS, Pile.CELLS, true);
        }
        for (House house : houses) {
            plan.take(house.column, house.row, house.type.cells, house.type.cells, true);
        }
        return plan;
    }

    private int find(int id) {
        int low = 0;
        int high = figures.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int there = figures.get(middle).id;
            if (there == id) {
                return middle;
            }
            if (there < id) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- on the server

    /** What has to be told to who knows this picture, for them to know how the world is now; it is that way itself then. */
    public byte[] tell(World world, List<Event> events) {
        Bits bits = new Bits();
        now = world.now();
        bits.putAny(now);
        winner = world.winner();
        bits.put(winner == null ? 0 : winner.ordinal() + 1, 2);
        tellFigures(bits, world);
        tellHouses(bits, world);
        tellRest(bits, world);
        for (Event event : events) {
            if (event.kind().isTold()) {
                bits.put(true);
                bits.put(event.kind().ordinal(), 4);
                bits.put(event.side().ordinal(), 1);
                bits.putAny(event.id());
                bits.putAny(event.other());
                bits.put(place(event.x()), PLACE);
                bits.put(place(event.z()), PLACE);
            }
        }
        bits.put(false);
        return bits.take();
    }

    /** All of it, for somebody who knows nothing yet. */
    public byte[] all() {
        Bits bits = new Bits();
        bits.putAny(now);
        bits.put(winner == null ? 0 : winner.ordinal() + 1, 2);
        bits.putAny(figures.size());
        for (Figure figure : figures) {
            putNew(bits, figure);
        }
        for (House house : houses) {
            bits.put(true);
            putHouse(bits, house, true);
        }
        bits.put(false);
        bits.putAny(0);
        for (Heap heap : heaps) {
            bits.put(true);
            putHeap(bits, heap);
        }
        bits.put(false);
        for (Reel reel : reels) {
            bits.put(true);
            bits.put(true);
            bits.put(reel.all(), 9);
        }
        bits.put(false);
        for (Means mean : means) {
            bits.put(true);
            putMeans(bits, mean);
        }
        bits.put(false);
        return bits.take();
    }

    private void tellFigures(Bits bits, World world) {
        // a unit that was known: gone, as it was, or changed
        List<Unit> units = world.units();
        int at = 0;
        List<Figure> left = new ArrayList<>(units.size());
        for (Figure figure : figures) {
            while (at < units.size() && units.get(at).id() < figure.id) {
                at++;
            }
            Unit unit = at < units.size() && units.get(at).id() == figure.id ? units.get(at) : null;
            if (unit == null) {
                bits.put(true);
                bits.put(false);
                bits.put(false);
                continue;
            }
            left.add(figure);
            int x = place(unit.x());
            int z = place(unit.z());
            boolean moved = x != figure.x || z != figure.z;
            boolean walks = unit.act() == Unit.Act.WALK;
            // who walks looks where it goes: that needs no telling
            int face = walks ? figure.face : turn(unit.face());
            int load = unit.load() == null ? 0 : unit.load().ordinal() + 1;
            boolean idle = unit.type().role == Role.WORKER && unit.isIdle();
            boolean changed = face != figure.face || unit.act() != figure.act || unit.life() != figure.life || load != figure.load || idle != figure.idle;
            if (!moved && !changed) {
                bits.put(false);
                continue;
            }
            bits.put(true);
            bits.put(moved);
            bits.put(changed);
            if (moved) {
                int dx = x - figure.x;
                int dz = z - figure.z;
                int most = 1 << NEAR - 1;
                boolean near = dx >= -most && dx < most && dz >= -most && dz < most;
                bits.put(near);
                if (near) {
                    bits.put(dx, NEAR);
                    bits.put(dz, NEAR);
                } else {
                    bits.put(x, PLACE);
                    bits.put(z, PLACE);
                }
                figure.x = x;
                figure.z = z;
            }
            if (changed) {
                figure.face = face;
                figure.act = unit.act();
                figure.life = Math.max(0, unit.life());
                figure.load = load;
                figure.idle = idle;
                putState(bits, figure);
            }
        }
        int known = figures.isEmpty() ? 0 : figures.getLast().id;
        figures.clear();
        figures.addAll(left);
        List<Unit> fresh = new ArrayList<>();
        for (int i = units.size() - 1; i >= 0 && units.get(i).id() > known; i--) {
            fresh.addFirst(units.get(i));
        }
        bits.putAny(fresh.size());
        for (Unit unit : fresh) {
            Figure figure = new Figure();
            figure.id = unit.id();
            figure.type = unit.type();
            figure.x = place(unit.x());
            figure.z = place(unit.z());
            figure.face = turn(unit.face());
            figure.act = unit.act();
            figure.life = unit.life();
            figure.load = unit.load() == null ? 0 : unit.load().ordinal() + 1;
            figure.idle = unit.type().role == Role.WORKER && unit.isIdle();
            figures.add(figure);
            putNew(bits, figure);
        }
    }

    private static void putNew(Bits bits, Figure figure) {
        bits.putAny(figure.id);
        bits.put(figure.type.ordinal(), 4);
        bits.put(figure.x, PLACE);
        bits.put(figure.z, PLACE);
        putState(bits, figure);
    }

    private static void putState(Bits bits, Figure figure) {
        bits.put(figure.face, 6);
        bits.put(figure.act.ordinal(), 3);
        bits.put(figure.life, 10);
        bits.put(figure.load, 2);
        bits.put(figure.idle);
    }

    private void tellHouses(Bits bits, World world) {
        List<Integer> gone = new ArrayList<>();
        for (House house : houses) {
            if (!(world.thing(house.id) instanceof Building)) {
                gone.add(house.id);
            }
        }
        houses.removeIf(h -> gone.contains(h.id));
        for (Building building : world.buildings()) {
            House is = see(building);
            House known = house(building.id());
            if (known == null || !known.equalsNow(is)) {
                bits.put(true);
                putHouse(bits, is, known == null);
                if (known == null) {
                    houses.add(is);
                } else {
                    houses.set(houses.indexOf(known), is);
                }
            }
        }
        bits.put(false);
        bits.putAny(gone.size());
        gone.forEach(bits::putAny);
    }

    private static House see(Building building) {
        House house = new House();
        house.id = building.id();
        house.side = building.side();
        house.type = building.type();
        house.column = building.column();
        house.row = building.row();
        house.life = Math.max(0, building.life());
        house.built = Math.round(building.progress() * 127);
        house.finished = building.isFinished();
        house.stands = building.stands();
        house.queue = List.copyOf(building.queue());
        house.trained = Math.round(building.trained() * 127);
        house.rallyX = Math.round(building.rallyX() * 16);
        house.rallyZ = Math.round(building.rallyZ() * 16);
        return house;
    }

    private static void putHouse(Bits bits, House house, boolean fresh) {
        bits.putAny(house.id);
        bits.put(fresh);
        if (fresh) {
            bits.put(house.side.ordinal(), 1);
            bits.put(house.type.ordinal(), 3);
            bits.put(house.column, 7);
            bits.put(house.row, 7);
        }
        bits.put(house.life, 12);
        bits.put(house.finished);
        bits.put(house.stands);
        if (!house.finished) {
            bits.put(house.built, 7);
        }
        bits.put(house.queue.size(), 3);
        for (UnitType type : house.queue) {
            bits.put(type.ordinal(), 4);
        }
        if (!house.queue.isEmpty()) {
            bits.put(house.trained, 7);
        }
        bits.put(house.rallyX, 9);
        bits.put(house.rallyZ, 9);
    }

    private static void putHeap(Bits bits, Heap heap) {
        bits.putAny(heap.id);
        bits.put(heap.goods.ordinal(), 1);
        bits.put(heap.column, 7);
        bits.put(heap.row, 7);
        bits.put(heap.whole, 12);
        bits.put(heap.left, 12);
    }

    private static void putMeans(Bits bits, Means means) {
        bits.putAny(means.buttons);
        bits.putAny(means.matches);
        bits.put(means.slept, 8);
        bits.put(means.beds, 8);
    }

    private void tellRest(Bits bits, World world) {
        for (int i = heaps.size() - 1; i >= 0; i--) {
            if (world.thing(heaps.get(i).id) == null) {
                Heap heap = heaps.remove(i);
                heap.left = 0;
                bits.put(true);
                putHeap(bits, heap);
            }
        }
        for (Pile pile : world.piles()) {
            Heap heap = heap(pile.id());
            if (heap == null) {
                heap = new Heap();
                heap.id = pile.id();
                heap.goods = pile.goods();
                heap.column = pile.column();
                heap.row = pile.row();
                heap.whole = pile.whole();
                heap.left = -1;
                heaps.add(heap);
            }
            if (heap.left != pile.left()) {
                heap.left = pile.left();
                bits.put(true);
                putHeap(bits, heap);
            }
        }
        bits.put(false);
        for (int i = 0; i < world.camps().size(); i++) {
            Camp camp = world.camps().get(i);
            if (reels.size() <= i) {
                reels.add(new Reel());
            }
            Reel reel = reels.get(i);
            int before = reel.all();
            reel.owner = camp.owner() == null ? 0 : camp.owner().ordinal() + 1;
            reel.taker = camp.taker() == null ? 0 : camp.taker().ordinal() + 1;
            reel.taken = Math.round(camp.progress() * 31);
            bits.put(true);
            bits.put(reel.all() != before);
            if (reel.all() != before) {
                bits.put(reel.all(), 9);
            }
        }
        bits.put(false);
        for (Side side : Side.values()) {
            Purse purse = world.purse(side);
            Means known = means[side.ordinal()];
            boolean changed = known.buttons != purse.buttons() || known.matches != purse.matches() || known.slept != purse.slept()
                    || known.beds != purse.beds();
            bits.put(changed);
            if (changed) {
                known.buttons = purse.buttons();
                known.matches = purse.matches();
                known.slept = purse.slept();
                known.beds = purse.beds();
                putMeans(bits, known);
            }
        }
    }

    private static int place(float at) {
        return Math.clamp((int) (at * PARTS), 0, (1 << PLACE) - 1);
    }

    private static int turn(float angle) {
        return Math.round(angle / (2 * (float) Math.PI) * TURNS) & TURNS - 1;
    }

    // ---------------------------------------------------------------- on the client

    /** Learns what {@link #tell} or {@link #all} told; the picture has to be the one they went on from. */
    public List<Event> hear(byte[] bytes) {
        Bits bits = new Bits(bytes);
        now = bits.getAny();
        int won = bits.get(2);
        winner = won == 0 ? null : Side.values()[won - 1];
        hearFigures(bits);
        while (bits.get()) {
            hearHouse(bits);
        }
        for (int i = bits.getAny(); i > 0; i--) {
            int id = bits.getAny();
            houses.removeIf(h -> h.id == id);
        }
        while (bits.get()) {
            hearHeap(bits);
        }
        for (int i = 0; bits.get(); i++) {
            if (reels.size() <= i) {
                reels.add(new Reel());
            }
            if (bits.get()) {
                reels.get(i).all(bits.get(9));
            }
        }
        for (Means mean : means) {
            if (bits.get()) {
                mean.buttons = bits.getAny();
                mean.matches = bits.getAny();
                mean.slept = bits.get(8);
                mean.beds = bits.get(8);
            }
        }
        List<Event> events = new ArrayList<>();
        while (bits.get()) {
            Event.Kind kind = Event.Kind.values()[bits.get(4)];
            Side side = Side.values()[bits.get(1)];
            int id = bits.getAny();
            int other = bits.getAny();
            events.add(new Event(kind, side, id, other, (bits.get(PLACE) + 0.5f) / PARTS, (bits.get(PLACE) + 0.5f) / PARTS));
        }
        return events;
    }

    private void hearFigures(Bits bits) {
        List<Figure> left = new ArrayList<>(figures.size());
        for (Figure figure : figures) {
            if (!bits.get()) {
                left.add(figure);
                continue;
            }
            boolean moved = bits.get();
            boolean changed = bits.get();
            if (!moved && !changed) {
                continue;
            }
            left.add(figure);
            if (moved) {
                if (bits.get()) {
                    figure.x += signed(bits.get(NEAR));
                    figure.z += signed(bits.get(NEAR));
                } else {
                    figure.x = bits.get(PLACE);
                    figure.z = bits.get(PLACE);
                }
            }
            if (changed) {
                hearState(bits, figure);
            }
        }
        figures.clear();
        figures.addAll(left);
        for (int i = bits.getAny(); i > 0; i--) {
            Figure figure = new Figure();
            figure.id = bits.getAny();
            figure.type = UnitType.at(bits.get(4));
            figure.x = bits.get(PLACE);
            figure.z = bits.get(PLACE);
            hearState(bits, figure);
            figures.add(figure);
        }
    }

    private static int signed(int value) {
        return value >= 1 << NEAR - 1 ? value - (1 << NEAR) : value;
    }

    private static void hearState(Bits bits, Figure figure) {
        figure.face = bits.get(6);
        figure.act = Unit.Act.values()[bits.get(3)];
        figure.life = bits.get(10);
        figure.load = bits.get(2);
        figure.idle = bits.get();
    }

    private void hearHouse(Bits bits) {
        int id = bits.getAny();
        House house;
        if (bits.get()) {
            house = new House();
            house.id = id;
            house.side = Side.values()[bits.get(1)];
            house.type = BuildingType.at(bits.get(3));
            house.column = bits.get(7);
            house.row = bits.get(7);
            houses.add(house);
        } else {
            house = house(id);
        }
        house.life = bits.get(12);
        house.finished = bits.get();
        house.stands = bits.get();
        house.built = house.finished ? 127 : bits.get(7);
        List<UnitType> queue = new ArrayList<>();
        for (int i = bits.get(3); i > 0; i--) {
            queue.add(UnitType.at(bits.get(4)));
        }
        house.queue = queue;
        house.trained = queue.isEmpty() ? 0 : bits.get(7);
        house.rallyX = bits.get(9);
        house.rallyZ = bits.get(9);
    }

    private void hearHeap(Bits bits) {
        int id = bits.getAny();
        Goods goods = Goods.ALL[bits.get(1)];
        int column = bits.get(7);
        int row = bits.get(7);
        int whole = bits.get(12);
        int left = bits.get(12);
        Heap heap = heap(id);
        if (left == 0) {
            heaps.remove(heap);
            return;
        }
        if (heap == null) {
            heap = new Heap();
            heap.id = id;
            heaps.add(heap);
        }
        heap.goods = goods;
        heap.column = column;
        heap.row = row;
        heap.whole = whole;
        heap.left = left;
    }

    /** All of it in one line, to compare two of them. */
    String line() {
        StringBuilder line = new StringBuilder().append(now).append(' ').append(winner);
        figures.forEach(f -> line.append(" f").append(f.id).append(',').append(f.type).append(',').append(f.x).append(',').append(f.z)
                .append(',').append(f.face).append(',').append(f.act).append(',').append(f.life).append(',').append(f.load).append(f.idle));
        houses.forEach(h -> line.append(" h").append(h.id).append(',').append(h.type).append(',').append(h.column).append(',').append(h.row)
                .append(',').append(h.life).append(',').append(h.built).append(',').append(h.queue).append(h.trained).append(h.finished)
                .append(h.stands).append(h.rallyX).append(',').append(h.rallyZ));
        heaps.forEach(h -> line.append(" p").append(h.id).append(',').append(h.left));
        reels.forEach(r -> line.append(" r").append(r.all()));
        for (Means m : means) {
            line.append(" m").append(m.buttons).append(',').append(m.matches).append(',').append(m.slept).append(',').append(m.beds);
        }
        return line.toString();
    }
}
