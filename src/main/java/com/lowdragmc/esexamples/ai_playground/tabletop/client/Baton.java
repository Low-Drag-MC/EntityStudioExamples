package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardOrder;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Order;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Pile;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Site;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What the player's hand does over the floor: whom it has chosen, what is under it, and what a click makes of the two. */
final class Baton {

    /** What the pointer is on: a unit, building or pile by its number, or 0 for the bare floor. */
    record Under(int id, float x, float z) {}

    /** What a click would do, which the pointer shows. */
    enum Deed {
        NONE,
        LOOK,
        MOVE,
        ATTACK,
        GATHER,
        BUILD,
        RALLY
    }

    private record Pulse(float x, float z, int rgb, float wide, float[] time) {}

    private static final float PULSES = 0.55f;
    /** The buildings one can choose from, in the order of their keys. */
    static final List<BuildingType> PLANS =
            List.of(BuildingType.SUPPLY, BuildingType.BARRACKS, BuildingType.WORKSHOP, BuildingType.TOWER, BuildingType.KEEP);

    private final Scene scene;
    /** One's own units that are chosen, or one other thing. */
    private final Set<Integer> units = new LinkedHashSet<>();
    private int thing;
    private final Map<Integer, List<Integer>> groups = new HashMap<>();
    private final List<Pulse> pulses = new ArrayList<>();

    /** The next click sends to fight. */
    private boolean aims;
    /** What is about to be built, and where the pointer has it. */
    @Nullable
    private BuildingType plans;
    @Nullable
    private Structure ghost;
    private int column;
    private int row;
    @Nullable
    private Under under;
    /** What it was on when the button went down. */
    @Nullable
    private Under touched;
    private int idleShown;

    Baton(Scene scene) {
        this.scene = scene;
    }

    // ---- what is chosen

    boolean isChosen(int id) {
        return id == thing || units.contains(id);
    }

    /** One's own units that are chosen, as they are now. */
    List<Picture.Figure> chosen() {
        List<Picture.Figure> chosen = new ArrayList<>();
        for (int id : units) {
            Picture.Figure figure = scene.picture().figure(id);
            if (figure != null) {
                chosen.add(figure);
            }
        }
        return chosen;
    }

    /** The one building, pile or stranger that is chosen, or 0. */
    int thing() {
        return thing;
    }

    /** One's own building that is chosen, or null. */
    @Nullable
    Picture.House house() {
        Picture.House house = thing == 0 ? null : scene.picture().house(thing);
        return house != null && house.side() == scene.mine() ? house : null;
    }

    boolean hasWorkers() {
        return chosen().stream().anyMatch(figure -> figure.type().role == Role.WORKER);
    }

    boolean hasUnits() {
        return !units.isEmpty();
    }

    /** Lets go of who is not there any more. */
    void forget() {
        units.removeIf(id -> scene.picture().figure(id) == null);
        groups.values().forEach(group -> group.removeIf(id -> scene.picture().figure(id) == null));
        if (thing != 0 && scene.picture().figure(thing) == null && scene.picture().house(thing) == null && scene.picture().heap(thing) == null) {
            thing = 0;
        }
        if (units.isEmpty()) {
            aims = false;
        }
        if (plans != null && !hasWorkers()) {
            plan(null);
        }
    }

    void clear() {
        units.clear();
        groups.clear();
        pulses.clear();
        thing = 0;
        aims = false;
        plan(null);
    }

    void choose(List<Integer> ids) {
        units.clear();
        units.addAll(ids);
        thing = 0;
        aims = false;
        plan(null);
    }

    private void look(int id) {
        choose(List.of());
        thing = id;
    }

    // ---- what is under the pointer

    /** From the pointer's place in the picture, each 0 to 1 from its top left. */
    void point(double u, double v) {
        under = under(u, v);
        if (plans != null && under != null) {
            column = Math.clamp(Math.round(under.x / Ground.CELL - plans.cells / 2f), 0, FloorPlan.LAYOUT.wide() - plans.cells);
            row = Math.clamp(Math.round(under.z / Ground.CELL - plans.cells / 2f), 0, FloorPlan.LAYOUT.deep() - plans.cells);
        }
    }

    void touch() {
        touched = under;
    }

    void pointNowhere() {
        under = null;
    }

    @Nullable
    private Under under(double u, double v) {
        Vec3[] ends = GameSelection.ray(u, v);
        if (ends == null) {
            return null;
        }
        Place.Ray ray = scene.place().ray(ends[0], ends[1]);
        int id = thing(ray, 0.05f);
        if (id == 0) {
            // small as they are, and on their way: near by is good enough
            id = thing(ray, 0.18f);
        }
        Vector3f floor = ray.floor(0f);
        if (floor == null) {
            return null;
        }
        boolean outside = floor.x < 0 || floor.z < 0 || floor.x > FloorPlan.WIDE || floor.z > FloorPlan.DEEP;
        return id == 0 && outside ? null : new Under(id, floor.x, floor.z);
    }

    /** The first thing a line meets, units being so much wider than they are. */
    private int thing(Place.Ray ray, float wider) {
        float nearest = Float.POSITIVE_INFINITY;
        int id = 0;
        for (Figurine one : scene.figurines()) {
            float wide = one.type.radius + wider;
            float at = ray.into(one.x() - wide, one.z() - wide, one.x() + wide, one.z() + wide, one.height());
            if (at < nearest) {
                nearest = at;
                id = one.id;
            }
        }
        for (Picture.House house : scene.picture().houses()) {
            float half = house.type().cells * Ground.CELL / 2f;
            float high = house.stands() ? 0.7f * PropLook.height(house.type()) : 0.05f;
            float at = ray.into(house.x() - half, house.z() - half, house.x() + half, house.z() + half, high);
            if (at < nearest) {
                nearest = at;
                id = house.id();
            }
        }
        for (Picture.Heap heap : scene.picture().heaps()) {
            float half = Pile.CELLS * Ground.CELL / 2f;
            float at = ray.into(heap.x() - half, heap.z() - half, heap.x() + half, heap.z() + half, 0.2f);
            if (at < nearest) {
                nearest = at;
                id = heap.id();
            }
        }
        return id;
    }

    // ---- choosing

    /** @param more adds to what is chosen, or takes away from it @param all of its kind, as many as are in the picture */
    void click(boolean more, boolean all) {
        if (plans != null) {
            build(more);
            return;
        }
        if (aims) {
            aims = false;
            strike(touched);
            return;
        }
        if (touched == null || touched.id == 0) {
            if (!more) {
                choose(List.of());
            }
            return;
        }
        Picture.Figure figure = scene.picture().figure(touched.id);
        if (figure == null || figure.type().side != scene.mine()) {
            look(touched.id);
        } else if (all) {
            List<Integer> ids = ids(one -> one.type == figure.type() && isSeen(one, 0, 0, 1, 1));
            add(ids, more);
        } else if (more && units.contains(touched.id)) {
            units.remove(touched.id);
        } else {
            add(List.of(touched.id), more);
        }
        heard(false);
    }

    private void add(List<Integer> ids, boolean more) {
        List<Integer> now = new ArrayList<>(more ? units : Set.of());
        now.addAll(ids);
        choose(now);
    }

    /** Whoever of one's own is in a part of the picture. */
    void box(double u0, double v0, double u1, double v1, boolean more) {
        List<Integer> ids = ids(one -> isSeen(one, Math.min(u0, u1), Math.min(v0, v1), Math.max(u0, u1), Math.max(v0, v1)));
        if (!ids.isEmpty() || !more) {
            add(ids, more);
        }
        if (!ids.isEmpty()) {
            heard(false);
        }
    }

    private List<Integer> ids(Predicate<Figurine> which) {
        Side mine = scene.mine();
        return scene.figurines().stream().filter(one -> one.side() == mine && which.test(one)).map(one -> one.id).sorted().toList();
    }

    private static boolean isSeen(Figurine one, double u0, double v0, double u1, double v1) {
        double[] at = GameSelection.toPicture(one.at(one.height() / 2));
        return at != null && at[0] >= u0 && at[0] <= u1 && at[1] >= v0 && at[1] <= v1;
    }

    void group(int number) {
        if (!units.isEmpty()) {
            groups.put(number, new ArrayList<>(units));
            heard(false);
        }
    }

    int groupSize(int number) {
        return groups.getOrDefault(number, List.of()).size();
    }

    /** @param again it was just called: the view goes there */
    void call(int number, boolean more, boolean again) {
        List<Integer> group = groups.getOrDefault(number, List.of());
        if (group.isEmpty()) {
            return;
        }
        add(group, more);
        if (again) {
            lookAtChosen();
        }
        heard(false);
    }

    void lookAtChosen() {
        List<Picture.Figure> chosen = chosen();
        if (!chosen.isEmpty()) {
            float x = 0f;
            float z = 0f;
            for (Picture.Figure figure : chosen) {
                x += figure.x() / chosen.size();
                z += figure.z() / chosen.size();
            }
            scene.crane().look(x, z);
        }
    }

    /** One's own workers that stand about. */
    List<Picture.Figure> idle() {
        Side mine = scene.mine();
        return scene.picture().figures().stream().filter(figure -> figure.isIdle() && figure.type().side == mine).toList();
    }

    /** The next of them, and the view to it. */
    void nextIdle() {
        List<Picture.Figure> idle = idle();
        if (!idle.isEmpty()) {
            Picture.Figure figure = idle.get(idleShown++ % idle.size());
            choose(List.of(figure.id()));
            scene.crane().look(figure.x(), figure.z());
            heard(false);
        }
    }

    /** A click, and one of those who are chosen answers. */
    private void heard(boolean goes) {
        scene.effects().announce(goes ? Cue.ORDER : Cue.SELECT);
        List<Picture.Figure> chosen = chosen();
        if (!chosen.isEmpty()) {
            // a hero speaks for all of them, and a soldier before a worker
            Picture.Figure one = chosen.stream().max(Comparator.comparingInt(figure -> figure.type().role.ordinal())).get();
            scene.effects().answer(one.type(), goes);
        }
    }

    // ---- ordering

    private void ask(Order order) {
        PacketDistributor.sendToServer(new BoardOrder(scene.board().hostEntity().getId(), scene.board().round(), order));
    }

    private List<Integer> all() {
        return List.copyOf(units);
    }

    private void pulse(float x, float z, int rgb, float wide) {
        pulses.add(new Pulse(x, z, rgb, wide, new float[1]));
        heard(true);
    }

    void aim() {
        if (!units.isEmpty()) {
            aims = true;
            plan(null);
        }
    }

    boolean isAiming() {
        return aims;
    }

    boolean isPlanning() {
        return plans != null;
    }

    /** Whether there was something to let go of but the choice itself. */
    boolean cancel() {
        boolean had = aims || plans != null;
        aims = false;
        plan(null);
        return had;
    }

    void stop() {
        if (!units.isEmpty()) {
            ask(new Order.Stop(all()));
            heard(true);
        }
    }

    void hold() {
        if (!units.isEmpty()) {
            ask(new Order.Hold(all()));
            heard(true);
        }
    }

    /** What the using button would do where the pointer is; {@code where} null for off the floor. */
    Deed deed(@Nullable Under where) {
        if (plans != null) {
            return Deed.BUILD;
        }
        if (aims) {
            return Deed.ATTACK;
        }
        Side mine = scene.mine();
        if (where == null || mine == null) {
            return Deed.NONE;
        }
        if (units.isEmpty()) {
            Picture.House house = house();
            return house != null && house.type().trains() ? Deed.RALLY : Deed.NONE;
        }
        if (isEnemy(where.id)) {
            return Deed.ATTACK;
        }
        if (hasWorkers()) {
            if (scene.picture().heap(where.id) != null) {
                return Deed.GATHER;
            }
            Picture.House house = scene.picture().house(where.id);
            if (house != null) {
                return brings(house) ? Deed.GATHER : needsHands(house) ? Deed.BUILD : Deed.MOVE;
            }
        }
        return Deed.MOVE;
    }

    /** What the pointer shows now. */
    Deed deed() {
        return deed(under);
    }

    private boolean isEnemy(int id) {
        Picture.Figure figure = scene.picture().figure(id);
        Picture.House house = scene.picture().house(id);
        Side side = figure != null ? figure.type().side : house != null ? house.side() : null;
        return side != null && side != scene.mine();
    }

    private boolean brings(Picture.House house) {
        return house.type() == BuildingType.KEEP && house.isFinished() && chosen().stream().anyMatch(figure -> figure.load() != null);
    }

    private static boolean needsHands(Picture.House house) {
        return !house.isFinished() || house.life() < house.type().life;
    }

    /** The other button: whatever makes sense there. */
    void use() {
        if (!cancel()) {
            use(under);
        }
    }

    void use(@Nullable Under where) {
        if (where == null) {
            return;
        }
        Picture.House house = scene.picture().house(where.id);
        switch (deed(where)) {
            case ATTACK -> strike(where);
            case GATHER -> {
                if (house != null) {
                    ask(new Order.Deliver(all()));
                    pulse(house.x(), house.z(), Scene.GOOD, 2.4f);
                } else {
                    Picture.Heap heap = scene.picture().heap(where.id);
                    ask(new Order.Gather(all(), where.id));
                    pulse(heap.x(), heap.z(), Scene.GOOD, 1.3f);
                }
            }
            case BUILD -> {
                ask(new Order.Help(all(), where.id));
                pulse(house.x(), house.z(), Scene.GOOD, 2.0f);
            }
            case MOVE -> {
                ask(new Order.Move(all(), where.x, where.z));
                pulse(where.x, where.z, Scene.GOOD, 0.9f);
            }
            case RALLY -> {
                Picture.Heap heap = scene.picture().heap(where.id);
                ask(new Order.Rally(thing, heap == null ? where.x : heap.x(), heap == null ? where.z : heap.z(), where.id));
                pulse(where.x, where.z, Scene.GOOD, 0.9f);
            }
            default -> {
            }
        }
    }

    /** At an enemy, or to a place fighting whoever is on the way. */
    private void strike(@Nullable Under where) {
        if (where == null) {
            return;
        }
        if (isEnemy(where.id)) {
            ask(new Order.Attack(all(), where.id));
        } else {
            ask(new Order.Advance(all(), where.x, where.z));
        }
        pulse(where.x, where.z, Scene.BAD, 0.9f);
    }

    void train(UnitType type) {
        if (house() != null) {
            ask(new Order.Train(thing, type));
        }
    }

    void cancelTraining(int index) {
        if (house() != null) {
            ask(new Order.Cancel(thing, index));
        }
    }

    void raze() {
        if (house() != null) {
            ask(new Order.Raze(thing));
        }
    }

    // ---- building

    /** Holds a building over the floor, or puts it away. */
    void plan(@Nullable BuildingType type) {
        if (plans == type) {
            return;
        }
        plans = type;
        if (ghost != null) {
            ghost.remove();
            ghost = null;
        }
        if (type != null) {
            aims = false;
            if (under != null) {
                column = Math.round(under.x / Ground.CELL - type.cells / 2f);
                row = Math.round(under.z / Ground.CELL - type.cells / 2f);
            }
        }
    }

    boolean fits() {
        return plans != null && Site.fits(scene.plan(), plans, column, row);
    }

    private void build(boolean more) {
        if (touched == null) {
            return;
        }
        if (!fits()) {
            scene.refused(Refusal.NO_ROOM);
            return;
        }
        List<Integer> workers = chosen().stream().filter(figure -> figure.type().role == Role.WORKER).map(Picture.Figure::id).toList();
        ask(new Order.Build(workers, plans, column, row));
        pulse(Structure.middle(plans, column), Structure.middle(plans, row), Scene.GOOD, plans.cells * Ground.CELL * 1.5f);
        if (!more) {
            plan(null);
        }
    }

    // ---- every frame

    void frame(float seconds) {
        Squares marks = scene.marks();
        for (int id : units) {
            Figurine one = scene.figurine(id);
            if (one != null) {
                marks.mark(PropLook.Figure.RING, one.x(), one.z(), 2.9f * one.type.radius, Scene.GOOD, 0.95f, 1f);
            }
        }
        if (thing != 0) {
            markThing(marks);
        }
        for (Iterator<Pulse> all = pulses.iterator(); all.hasNext(); ) {
            Pulse pulse = all.next();
            pulse.time[0] += seconds;
            float part = pulse.time[0] / PULSES;
            if (part >= 1f) {
                all.remove();
            } else {
                marks.mark(PropLook.Figure.PULSE, pulse.x, pulse.z, pulse.wide, pulse.rgb, 1f, part);
            }
        }
        if (plans != null) {
            showPlan(seconds, marks);
        }
    }

    private void markThing(Squares marks) {
        Figurine stranger = scene.figurine(thing);
        Picture.House house = scene.picture().house(thing);
        Picture.Heap heap = scene.picture().heap(thing);
        if (stranger != null) {
            marks.mark(PropLook.Figure.RING, stranger.x(), stranger.z(), 2.9f * stranger.type.radius, Scene.BAD, 0.95f, 1f);
        } else if (heap != null) {
            marks.mark(PropLook.Figure.RING, heap.x(), heap.z(), Scene.heapWide(), Scene.NOBODY, 0.9f, 1f);
        } else if (house != null) {
            boolean own = house.side() == scene.mine();
            marks.mark(PropLook.Figure.FRAME, house.x(), house.z(), (house.type().cells + 1) * Ground.CELL, own ? Scene.GOOD : Scene.BAD, 0.95f, 1f);
            if (own && house.type().trains() && house.isFinished()) {
                marks.mark(PropLook.Figure.RING, house.rallyX(), house.rallyZ(), 0.45f, Scene.GOOD, 0.9f, 1f);
            }
            if (house.type().damage > 0) {
                reach(marks, house.type(), house.x(), house.z(), own ? Scene.GOOD : Scene.BAD);
            }
        }
    }

    private static void reach(Squares marks, BuildingType type, float x, float z, int rgb) {
        marks.mark(PropLook.Figure.REACH, x, z, 2f * (type.range + type.cells * Ground.CELL / 2f), rgb, 0.6f, 1f);
    }

    private void showPlan(float seconds, Squares marks) {
        float x = Structure.middle(plans, column);
        float z = Structure.middle(plans, row);
        if (ghost == null) {
            ghost = new Structure(scene.level(), scene.place(), scene.night(), scene.effects(), scene.seenFrom(), plans, x, z, true);
        }
        ghost.x = x;
        ghost.z = z;
        boolean fits = fits();
        ghost.allowed(fits);
        ghost.frame(seconds);
        marks.mark(PropLook.Figure.SITE, x, z, plans.cells * Ground.CELL, fits ? Scene.GOOD : Scene.BAD, 0.9f, plans.cells);
        if (plans.damage > 0) {
            reach(marks, plans, x, z, fits ? Scene.GOOD : Scene.BAD);
        }
    }
}
