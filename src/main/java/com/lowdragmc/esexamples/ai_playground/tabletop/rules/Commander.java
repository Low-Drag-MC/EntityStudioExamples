package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The computer as one of the two sides. It gives the same orders a player gives and pays the same for them; it looks at the
 * floor every now and then, as often as its level says.
 */
public final class Commander {

    private static final float DEFENDS = 3.2f;
    /** How far in front of the keep the troop gathers. */
    private static final float IN_FRONT = 2.6f;
    private static final float NEAR = 3f;
    /** What makes one soldier of a troop: the mice bring two for that. */
    private static final float SOLDIER = 85f;
    /** A few mice are weaker than as much of toys: many of them are not. */
    private static final float MICE_MORE = 1.4f;
    /** Seconds after which a battle should come to its end. */
    private static final int LATE = 600;

    private final World world;
    private final Side side;
    private final Level level;
    private final Dice dice;

    /** Who is out to attack. */
    private final Set<Integer> wave = new HashSet<>();
    private int waves;
    private int lastWave;
    private boolean attacks;
    /** Whom it sent to a camp. */
    private final Set<Integer> squad = new HashSet<>();
    private int squadCamp;
    /** Those who went last did not come back: nobody goes for a while. */
    private int campsAgainAt;
    private final int startsAt;
    /** Its taste, another in every battle: shooters to each fighter, and how many it takes to go. */
    private final float shooters;
    private int size;

    private final List<Unit> workers = new ArrayList<>();
    private final List<Unit> troop = new ArrayList<>();
    private final List<Building> own = new ArrayList<>();
    /** What it saves for; soldiers are paid from the rest. */
    private int savesButtons;
    private int savesMatches;
    /** What all of its own troop is worth, and all of the other's. */
    private float mine;
    private float theirs;

    public Commander(World world, Side side, Level level, long seed) {
        this.world = world;
        this.side = side;
        this.level = level;
        dice = new Dice(seed * 31 + side.ordinal());
        startsAt = dice.below(level.thinksEach);
        lastWave = (level.firstWave - level.waveEach - 25 + dice.below(60)) * World.STEPS;
        shooters = 0.55f + dice.share() * 0.6f;
        size = level.wave + dice.below(3);
    }

    public Side side() {
        return side;
    }

    /** To be called after every step. */
    public void think() {
        if ((world.now + startsAt) % level.thinksEach != 0 || world.winner() != null) {
            return;
        }
        look();
        Building keep = home();
        if (keep == null) {
            return;
        }
        employ();
        savesButtons = 0;
        savesMatches = 0;
        boolean dawdles = dice.share() < level.dawdles;
        if (!dawdles) {
            trainWorkers();
            build(keep);
            trainTroop();
        }
        lead(keep);
        if (level.minds) {
            aim();
        }
    }

    private void look() {
        workers.clear();
        troop.clear();
        own.clear();
        for (Unit unit : world.units) {
            if (unit.side() == side) {
                (unit.type.role.fights() ? troop : workers).add(unit);
            }
        }
        for (Building building : world.buildings) {
            if (building.side == side) {
                own.add(building);
            }
        }
        mine = worth(troop);
        theirs = 0f;
        for (Unit unit : world.units) {
            theirs += unit.side() != side && unit.type.role.fights() ? strength(unit) : 0f;
        }
        wave.removeIf(id -> world.thing(id) == null);
        int sent = squad.size();
        squad.removeIf(id -> world.thing(id) == null);
        if (sent > 0 && squad.isEmpty()) {
            campsAgainAt = world.now + level.rests * World.STEPS;
        }
    }

    /** The keep it began with, or whichever is left. */
    @Nullable
    private Building home() {
        Building best = null;
        for (Building building : own) {
            if (building.type == BuildingType.KEEP && (building.finished || best == null)) {
                if (best == null || !best.finished) {
                    best = building;
                }
            }
        }
        return best;
    }

    private Purse purse() {
        return world.purse(side);
    }

    @Nullable
    private Refusal give(Order order) {
        return world.give(side, order);
    }

    private static List<Integer> ids(List<Unit> units) {
        return units.stream().map(Unit::id).toList();
    }

    // ---------------------------------------------------------------- workers

    /** Gives idle workers something to gather, and moves one now and then to what there is too little of. */
    private void employ() {
        int buttons = 0;
        int matches = 0;
        Unit someone = null;
        List<Unit> idle = new ArrayList<>();
        for (Unit worker : workers) {
            if (worker.task == Unit.Task.IDLE) {
                idle.add(worker);
            } else if (worker.isGathering()) {
                if (worker.wants == Goods.MATCHES) {
                    matches++;
                } else {
                    buttons++;
                }
            }
        }
        for (Unit worker : idle) {
            Goods goods = wants(buttons, matches);
            if (send(worker, goods)) {
                if (goods == Goods.BUTTONS) {
                    buttons++;
                } else {
                    matches++;
                }
            }
        }
        int many = buttons + matches;
        float wanted = many * matchShare();
        if (many >= 5 && Math.abs(matches - wanted) > 1.6f && world.now % (level.thinksEach * 4) < level.thinksEach) {
            Goods from = matches > wanted ? Goods.MATCHES : Goods.BUTTONS;
            for (Unit worker : workers) {
                if (worker.isGathering() && worker.wants == from && worker.carries == 0) {
                    someone = worker;
                    break;
                }
            }
            if (someone != null) {
                send(someone, from == Goods.MATCHES ? Goods.BUTTONS : Goods.MATCHES);
            }
        }
    }

    /** How many of all workers should be at the matches. */
    private float matchShare() {
        Purse purse = purse();
        float share = Math.clamp(0.42f + (purse.buttons - purse.matches) / 700f, 0.08f, 0.7f);
        return share;
    }

    private Goods wants(int buttons, int matches) {
        return matches < (buttons + matches + 1) * matchShare() - 0.5f ? Goods.MATCHES : Goods.BUTTONS;
    }

    /** To the nearest pile of these goods that is near a keep of its own. */
    private boolean send(Unit worker, Goods goods) {
        Pile best = null;
        float least = Float.MAX_VALUE;
        for (Pile pile : world.piles) {
            float home = Float.MAX_VALUE;
            for (Building building : own) {
                if (building.type == BuildingType.KEEP && building.finished) {
                    home = Math.min(home, building.gap(pile.x, pile.z));
                }
            }
            if (home > 4.5f) {
                continue;
            }
            int crowd = 0;
            for (Unit other : workers) {
                crowd += other.isGathering() && other.pileId == pile.id ? 1 : 0;
            }
            float score = home * 2f + 0.15f * pile.gap(worker.x, worker.z) + (pile.goods == goods ? 0f : 20f)
                    + Math.max(0, crowd - 5) * 0.7f;
            if (score < least) {
                least = score;
                best = pile;
            }
        }
        return best != null && give(new Order.Gather(List.of(worker.id), best.id)) == null;
    }

    private int keeps() {
        return (int) own.stream().filter(b -> b.type == BuildingType.KEEP && b.finished).count();
    }

    private void trainWorkers() {
        UnitType type = UnitType.of(side, Role.WORKER);
        int wanted = level.workers + (keeps() > 1 ? level.workers / 3 : 0);
        // the first dozen pay for themselves before anybody comes, the rest only later
        wanted = Math.min(wanted, 12 + Math.max(0, world.now / World.STEPS - level.firstWave) / 20);
        int coming = 0;
        for (Building building : own) {
            coming += (int) building.queue.stream().filter(t -> t == type).count();
        }
        for (Building building : own) {
            if (building.type == BuildingType.KEEP && building.finished && workers.size() + coming < wanted
                    && waits(building) < 6 * World.STEPS) {
                if (give(new Order.Train(building.id, type)) == null) {
                    coming++;
                } else {
                    savesButtons = type.buttons;
                }
            }
        }
    }

    /** For how long a building has something to train. */
    private static int waits(Building building) {
        int waits = -building.trained;
        for (UnitType type : building.queue) {
            waits += type.trainTicks;
        }
        return building.queue.size() >= Building.QUEUE ? Integer.MAX_VALUE : waits;
    }

    // ---------------------------------------------------------------- building

    private int count(BuildingType type) {
        return (int) own.stream().filter(b -> b.type == type).count();
    }

    private void build(Building keep) {
        // whom something fell to while it was being built: somebody else goes on with it
        int unfinished = 0;
        for (Building building : own) {
            if (!building.finished) {
                unfinished++;
                if (workers.stream().noneMatch(w -> w.task == Unit.Task.BUILD && w.goalId == building.id)) {
                    Unit worker = free(building.x, building.z);
                    if (worker != null) {
                        give(new Order.Help(List.of(worker.id), building.id));
                    }
                }
            }
        }
        for (Building building : own) {
            if (building.finished && building.life < building.type.life * 0.6f && world.now - building.lastHurt > 5 * World.STEPS
                    && workers.stream().noneMatch(w -> w.task == Unit.Task.BUILD)) {
                Unit worker = free(building.x, building.z);
                if (worker != null) {
                    give(new Order.Help(List.of(worker.id), building.id));
                }
            }
        }
        if (unfinished > (level == Level.HARD ? 1 : 0)) {
            return;
        }
        BuildingType wish = wish();
        if (wish == null) {
            return;
        }
        if (purse().lacks(wish.buttons, wish.matches) != null) {
            savesButtons = wish.buttons;
            savesMatches = wish.matches;
            return;
        }
        int[] site = wish == BuildingType.KEEP ? secondHome(keep) : site(keep, wish);
        if (site == null) {
            return;
        }
        float x = (site[0] + wish.cells / 2f) * Ground.CELL;
        float z = (site[1] + wish.cells / 2f) * Ground.CELL;
        Unit first = free(x, z);
        if (first == null) {
            return;
        }
        List<Integer> builders = new ArrayList<>(List.of(first.id));
        if (wish.cells > 3 && workers.size() > 6) {
            Unit second = workers.stream().filter(w -> w != first && w.isGathering() && w.carries == 0)
                    .min(Comparator.comparingDouble(w -> w.gap(x, z))).orElse(null);
            if (second != null) {
                builders.add(second.id);
            }
        }
        give(new Order.Build(builders, wish, site[0], site[1]));
    }

    @Nullable
    private BuildingType wish() {
        Purse purse = purse();
        int seconds = world.now / World.STEPS;
        int barracks = count(BuildingType.BARRACKS);
        int most = level.barracks + (seconds > LATE * 0.8f ? 1 : 0);
        int margin = 2 + 2 * barracks + (count(BuildingType.WORKSHOP) > 0 ? 2 : 0);
        boolean supplyComes = own.stream().anyMatch(b -> b.type == BuildingType.SUPPLY && !b.finished);
        if (!supplyComes && purse.beds < World.MOST_BEDS && purse.slept + margin > purse.beds) {
            return BuildingType.SUPPLY;
        }
        if (barracks == 0) {
            return workers.size() >= 6 ? BuildingType.BARRACKS : null;
        }
        if (!world.has(side, BuildingType.BARRACKS)) {
            return null;
        }
        // what one barracks cannot spend a second one can
        if (barracks < most && purse.buttons > 150 && purse.matches > 100
                && own.stream().allMatch(b -> b.type != BuildingType.BARRACKS || !b.queue.isEmpty())) {
            return BuildingType.BARRACKS;
        }
        if (count(BuildingType.KEEP) < 2 && homeRunsLow()) {
            return BuildingType.KEEP;
        }
        if (count(BuildingType.WORKSHOP) == 0 && seconds > level.firstWave && mine >= 4 * SOLDIER) {
            return BuildingType.WORKSHOP;
        }
        if (level.expands && count(BuildingType.KEEP) < 2 && seconds > level.firstWave * 1.9f && !attacks) {
            return BuildingType.KEEP;
        }
        if (barracks < most && seconds > level.firstWave * (0.45f + 0.7f * barracks) && workers.size() >= level.workers * 0.6f) {
            return BuildingType.BARRACKS;
        }
        if (count(BuildingType.TOWER) < level.towers && mine >= 5 * SOLDIER && seconds > level.firstWave * 1.2f) {
            return BuildingType.TOWER;
        }
        // a purse that fills up wants to be spent faster
        if (level == Level.HARD && barracks < 5 && purse.buttons > 420 && purse.matches > 320) {
            return BuildingType.BARRACKS;
        }
        return null;
    }

    private boolean homeRunsLow() {
        int left = 0;
        for (Pile pile : world.piles) {
            if (pile.goods == Goods.BUTTONS && own.stream().anyMatch(b -> b.type == BuildingType.KEEP && b.gap(pile.x, pile.z) < 3f)) {
                left += pile.left;
            }
        }
        return left < 900;
    }

    /** A worker with empty hands, near a place. */
    @Nullable
    private Unit free(float x, float z) {
        return workers.stream().filter(w -> w.task != Unit.Task.BUILD)
                .min(Comparator.comparingDouble(w -> w.gap(x, z) + (w.carries > 0 ? 1.5f : 0f) + (w.workSince >= 0 ? 0.5f : 0f))).orElse(null);
    }

    /** Round the keep: what shoots towards the others, what trains beside it, beds behind it. */
    @Nullable
    private int[] site(Building keep, BuildingType type) {
        float middleX = world.ground.width() / 2;
        float middleZ = world.ground.depth() / 2;
        float toX = middleX - keep.x;
        float toZ = middleZ - keep.z;
        float far = (float) Math.hypot(toX, toZ);
        toX /= far;
        toZ /= far;
        int[] best = null;
        float least = Float.MAX_VALUE;
        for (int row = 0; row <= world.ground.deep - type.cells; row++) {
            for (int column = 0; column <= world.ground.wide - type.cells; column++) {
                float x = (column + type.cells / 2f) * Ground.CELL - keep.x;
                float z = (row + type.cells / 2f) * Ground.CELL - keep.z;
                float away = (float) Math.hypot(x, z);
                if (away > 5.5f) {
                    continue;
                }
                float ahead = x * toX + z * toZ;
                float score = switch (type) {
                    case TOWER -> Math.abs(ahead - 2.2f) + 0.4f * Math.abs(away - 2.4f);
                    case SUPPLY -> away + 0.5f * ahead;
                    default -> Math.abs(ahead - 1.2f) * 0.6f + away;
                };
                score += onTheWay(keep, x + keep.x, z + keep.z, type.cells * Ground.CELL / 2) ? 2.5f : 0f;
                score += dice.share() * 0.35f;
                if (score < least && Site.fits(world.plan, type, column, row)) {
                    least = score;
                    best = new int[] {column, row};
                }
            }
        }
        return best;
    }

    /** Whether something there would stand between the keep and a pile. */
    private boolean onTheWay(Building keep, float x, float z, float half) {
        for (Pile pile : world.piles) {
            if (keep.gap(pile.x, pile.z) < 3f) {
                float dx = pile.x - keep.x;
                float dz = pile.z - keep.z;
                float at = Math.clamp(((x - keep.x) * dx + (z - keep.z) * dz) / (dx * dx + dz * dz), 0f, 1f);
                if (Math.hypot(keep.x + dx * at - x, keep.z + dz * at - z) < half + 0.35f) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Between the piles nobody gathers from yet, on its own half of the floor. */
    @Nullable
    private int[] secondHome(Building keep) {
        int[] best = null;
        float least = 60f;
        BuildingType type = BuildingType.KEEP;
        for (int row = 0; row <= world.ground.deep - type.cells; row += 1) {
            for (int column = 0; column <= world.ground.wide - type.cells; column += 1) {
                float x = (column + type.cells / 2f) * Ground.CELL;
                float z = (row + type.cells / 2f) * Ground.CELL;
                float buttons = Float.MAX_VALUE;
                float matches = Float.MAX_VALUE;
                for (Pile pile : world.piles) {
                    if (keep.gap(pile.x, pile.z) < 3f) {
                        continue;
                    }
                    float far = (float) Math.hypot(pile.x - x, pile.z - z);
                    if (pile.goods == Goods.BUTTONS) {
                        buttons = Math.min(buttons, far);
                    } else {
                        matches = Math.min(matches, far);
                    }
                }
                float score = buttons + matches + 0.5f * (float) Math.hypot(keep.x - x, keep.z - z);
                if (score < least && Site.fits(world.plan, type, column, row)) {
                    least = score;
                    best = new int[] {column, row};
                }
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- the troop

    private void trainTroop() {
        // the first two waves on the easiest level are small: whoever plays for the first time needs the time
        if (level == Level.EASY && waves < 2 && mine > (size + 1) * SOLDIER * (side == Side.MICE ? MICE_MORE : 1f)) {
            return;
        }
        Purse purse = purse();
        // those who are being trained count as well
        int[] count = new int[Role.values().length];
        for (Unit unit : troop) {
            count[unit.type.role.ordinal()]++;
        }
        for (Building building : own) {
            building.queue.forEach(type -> count[type.role.ordinal()]++);
        }
        UnitType king = UnitType.of(side, Role.HERO);
        boolean wantsHero = level != Level.EASY && count[Role.HERO.ordinal()] == 0 && world.has(side, BuildingType.WORKSHOP)
                && mine >= 5 * SOLDIER && theirs < mine * 1.6f;
        if (wantsHero && savesButtons == 0 && purse.lacks(king.buttons, king.matches) != null) {
            savesButtons = king.buttons;
            savesMatches = king.matches;
        }
        for (Building building : own) {
            if (!building.finished || !building.type.trains() || waits(building) > 9 * World.STEPS) {
                continue;
            }
            Role role = switch (building.type) {
                case BARRACKS -> count[Role.SHOOTER.ordinal()] < count[Role.FIGHTER.ordinal()] * shooters ? Role.SHOOTER : Role.FIGHTER;
                case WORKSHOP -> count[Role.SIEGE.ordinal()] < 1 + (int) (mine / SOLDIER / 9) ? Role.SIEGE : null;
                case KEEP -> wantsHero && !building.queue.contains(king) ? Role.HERO : null;
                default -> null;
            };
            if (role == null) {
                continue;
            }
            UnitType type = UnitType.of(side, role);
            // somebody has to be there first, whatever else is wished for
            boolean first = mine < 3 * SOLDIER || role == Role.HERO;
            int leftButtons = purse.buttons - (first ? 0 : savesButtons);
            int leftMatches = purse.matches - (first ? 0 : savesMatches);
            if (role == Role.SHOOTER && leftMatches < type.matches && leftButtons >= 90) {
                type = UnitType.of(side, Role.FIGHTER);
            }
            if (leftButtons >= type.buttons && leftMatches >= type.matches && give(new Order.Train(building.id, type)) == null) {
                count[type.role.ordinal()]++;
            }
        }
    }

    private static float strength(Unit unit) {
        return unit.type.worth() * (0.3f + 0.7f * unit.life / unit.type.life);
    }

    /** What stands against each other round a place: its own over the enemy's. */
    private float ratio(float x, float z, float within) {
        float mine = 1f;
        float theirs = 1f;
        for (Unit unit : world.units) {
            if (unit.type.role.fights() && unit.gap(x, z) < within) {
                if (unit.side() == side) {
                    mine += strength(unit);
                } else {
                    theirs += strength(unit);
                }
            }
        }
        for (Building building : world.buildings) {
            if (building.finished && building.type.damage > 0 && building.gap(x, z) < within) {
                float worth = building.type == BuildingType.TOWER ? 130f : 90f;
                if (building.side == side) {
                    mine += worth;
                } else {
                    theirs += worth;
                }
            }
        }
        return mine / theirs;
    }

    private void lead(Building keep) {
        float toX = world.ground.width() / 2 - keep.x;
        float toZ = world.ground.depth() / 2 - keep.z;
        float far = (float) Math.hypot(toX, toZ);
        float rallyX = keep.x + toX / far * IN_FRONT;
        float rallyZ = keep.z + toZ / far * IN_FRONT;
        for (Building building : own) {
            if (building.finished && (building.type == BuildingType.BARRACKS || building.type == BuildingType.WORKSHOP)
                    && Math.hypot(building.rallyX - rallyX, building.rallyZ - rallyZ) > 0.3) {
                give(new Order.Rally(building.id, rallyX, rallyZ, 0));
            }
        }
        List<Unit> home = new ArrayList<>();
        List<Unit> out = new ArrayList<>();
        List<Unit> away = new ArrayList<>();
        for (Unit unit : troop) {
            (wave.contains(unit.id) ? out : squad.contains(unit.id) ? away : home).add(unit);
        }
        Unit threat = threat();
        if (threat != null) {
            float near = ratio(threat.x, threat.z, NEAR);
            List<Unit> defenders = new ArrayList<>(home);
            defenders.addAll(away);
            squad.clear();
            if (attacks && near < 0.8f && level != Level.EASY && worth(out) < worth(home) * 3f + 400f) {
                defenders.addAll(out);
                endWave();
            }
            defenders.removeIf(u -> u.target != 0 || u.task == Unit.Task.ADVANCE && Math.hypot(u.goalX - threat.x, u.goalZ - threat.z) < 1.5);
            if (!defenders.isEmpty()) {
                give(new Order.Advance(ids(defenders), threat.x, threat.z));
            }
            if (attacks) {
                press(keep, out, rallyX, rallyZ);
            }
            return;
        }
        if (attacks) {
            press(keep, out, rallyX, rallyZ);
        } else {
            wave.clear();
            home.addAll(out);
        }
        camps(home, away);
        int beds = purse().beds;
        boolean full = purse().slept >= World.MOST_BEDS - 6 && beds >= World.MOST_BEDS;
        int since = (world.now - lastWave) / World.STEPS;
        float here = 0f;
        for (Unit unit : home) {
            here += Math.hypot(unit.x - rallyX, unit.z - rallyZ) < 2.6 ? strength(unit) / SOLDIER : 0f;
        }
        // a purse full of beds goes whatever it finds
        boolean dares = !level.minds || full || mine > theirs * 1.05f;
        boolean waited = since > level.waveEach * 2;
        // those who are still out after so long do not get any further by themselves: the next go after them
        if (dares && (waited || !attacks && since > level.waveEach) && (here >= size || full || waited && here >= Math.clamp(size / 2f, 3f, 8f))) {
            home.removeIf(u -> Math.hypot(u.x - rallyX, u.z - rallyZ) >= 2.6);
            home.addAll(away);
            squad.clear();
            home.forEach(u -> wave.add(u.id));
            waves++;
            size = Math.min(world.now > LATE * World.STEPS ? World.MOST_BEDS : level.most, size + level.grows + dice.below(3) - 1);
            lastWave = world.now;
            if (attacks) {
                home.addAll(out);
            }
            attacks = true;
            press(keep, home, rallyX, rallyZ);
            return;
        }
        // whoever stands about elsewhere comes to where the others are
        home.removeIf(u -> u.task != Unit.Task.IDLE || Math.hypot(u.x - rallyX, u.z - rallyZ) < 1.8);
        if (!home.isEmpty()) {
            give(new Order.Advance(ids(home), rallyX, rallyZ));
        }
    }

    /** Lets its shooters finish off whoever is nearly done for, instead of each the one next to them. */
    private void aim() {
        for (Unit unit : troop) {
            if (!unit.type.shoots() || unit.type.role != Role.SHOOTER || unit.target == 0 || unit.strikeAt >= 0) {
                continue;
            }
            Unit weakest = null;
            int count = world.crowd.near(unit.x, unit.z, unit.type.range + 0.2f);
            for (int i = 0; i < count; i++) {
                Unit other = world.crowd.found[i];
                if (other.side() != side && other.life > 0 && other.type.role.fights() && (weakest == null || other.life < weakest.life)) {
                    weakest = other;
                }
            }
            if (weakest != null && weakest.id != unit.target && world.thing(unit.target) instanceof Thing now && weakest.life < now.life * 0.75f) {
                give(new Order.Attack(List.of(unit.id), weakest.id));
            }
        }
    }

    private void endWave() {
        wave.clear();
        attacks = false;
        lastWave = world.now + (dice.below(30) - 15) * World.STEPS;
    }

    private static float worth(List<Unit> units) {
        float worth = 0f;
        for (Unit unit : units) {
            worth += strength(unit);
        }
        return worth;
    }

    /** An enemy that fights near something of its own. */
    @Nullable
    private Unit threat() {
        Unit worst = null;
        float least = DEFENDS;
        for (Unit unit : world.units) {
            if (unit.side() == side || !unit.type.role.fights()) {
                continue;
            }
            for (Building building : own) {
                float far = building.gap(unit.x, unit.z);
                if (far < least) {
                    least = far;
                    worst = unit;
                }
            }
        }
        return worst;
    }

    /** Leads those who are out: on to the next building, or home. */
    private void press(Building keep, List<Unit> out, float rallyX, float rallyZ) {
        if (out.isEmpty()) {
            endWave();
            return;
        }
        float x = 0f;
        float z = 0f;
        for (Unit unit : out) {
            x += unit.x;
            z += unit.z;
        }
        x /= out.size();
        z /= out.size();
        // the longer it takes, the more it stakes
        float late = Math.clamp((world.now / World.STEPS - LATE) / 300f, 0f, 1f);
        if (keep.gap(x, z) > 4f && ratio(x, z, NEAR + 0.6f) < level.retreats * (1f - late)) {
            give(new Order.Move(ids(out), rallyX, rallyZ));
            endWave();
            return;
        }
        Building target = null;
        float least = Float.MAX_VALUE;
        for (Building building : world.buildings) {
            if (building.side != side && building.stands) {
                float score = building.gap(x, z) + switch (building.type) {
                    case KEEP -> -1.5f;
                    case TOWER -> 0f;
                    case BARRACKS, WORKSHOP -> 0.5f;
                    case SUPPLY -> 2f;
                };
                if (score < least) {
                    least = score;
                    target = building;
                }
            }
        }
        if (target == null) {
            return;
        }
        float tx = target.x;
        float tz = target.z;
        List<Unit> idle = new ArrayList<>(out);
        idle.removeIf(u -> u.target != 0 || u.task == Unit.Task.ADVANCE && Math.hypot(u.goalX - tx, u.goalZ - tz) < 2.2);
        if (!idle.isEmpty()) {
            // those who fall behind are not waited for by themselves: the head of the troop is
            give(new Order.Advance(ids(idle), target.nearX(x), target.nearZ(z)));
        }
    }

    /** Keeps a few at the reels in the middle: at the nearest that is not its own. */
    private void camps(List<Unit> home, List<Unit> away) {
        if (level == Level.EASY && waves < 1) {
            return;
        }
        Camp goal = null;
        float least = Float.MAX_VALUE;
        Building keep = home();
        for (Camp camp : world.camps) {
            float far = camp.owner == side ? Float.MAX_VALUE : keep.gap(camp.x, camp.z) + (camp.id == squadCamp ? -1f : 0f);
            if (far < least) {
                least = far;
                goal = camp;
            }
        }
        if (goal == null) {
            home.addAll(away);
            squad.clear();
            return;
        }
        Camp camp = goal;
        if (away.isEmpty() && world.now >= campsAgainAt && worth(home) >= 4 * SOLDIER && ratio(camp.x, camp.z, 2.2f) >= 0.99f) {
            home.sort(Comparator.comparingDouble(u -> u.gap(camp.x, camp.z) + (u.type.isBig() ? 50f : 0f)));
            while (worth(away) < 1.9f * SOLDIER) {
                away.add(home.removeFirst());
            }
            away.forEach(u -> squad.add(u.id));
        }
        squadCamp = camp.id;
        away.removeIf(u -> u.target != 0 || u.task == Unit.Task.ADVANCE && Math.hypot(u.goalX - camp.x, u.goalZ - camp.z) < 1
                || Math.hypot(u.x - camp.x, u.z - camp.z) < 0.8);
        if (!away.isEmpty()) {
            give(new Order.Advance(ids(away), camp.x, camp.z));
        }
    }
}
