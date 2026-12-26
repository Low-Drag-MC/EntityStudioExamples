package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardNews;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Camp;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Event;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Ground;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Layout;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Pile;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Refusal;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.World;
import com.lowdragmc.lowdraglib2.editor.resource.IResourcePath;
import com.lowdragmc.photon.client.postfx.PhotonPostFX;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * A board as this client shows it: everything that is told of the battle, as things that stand and go about on the floor.
 * While nobody plays, both sides stand there as they would begin.
 */
public final class Scene implements BoardComponent.View {

    /** The boards that are shown here now. */
    static final List<Scene> ALL = new ArrayList<>();

    /** The colours of the two sides, and of what is nobody's. */
    static final int TOYS = 0xE8503C;
    static final int MICE = 0xA060D0;
    static final int NOBODY = 0xE8E0D0;
    static final int GOOD = 0x70E080;
    static final int BAD = 0xFF5040;

    private static final IResourcePath EDGES = PhotonPostFX.parsePath("vignette");
    /** No news for so many ticks: the server has forgotten this client, or never heard of it. */
    private static final int SILENCE = 30;
    /** How long something is written on the screen. */
    private static final int READ = 20 * 7;

    /** Something that is said to who commands; {@code x} below 0 for what has no place. */
    record Notice(Component text, boolean bad, float x, float z, int tick) {}

    private static final class Lump {
        private final PrefabInstance tree;
        private final Picture.Heap heap;
        private float size = 1f;

        Lump(PrefabInstance tree, Picture.Heap heap) {
            this.tree = tree;
            this.heap = heap;
        }
    }

    private final BoardComponent board;
    private final Level level;
    private final Place place;
    private final Night night;
    private final Train train;
    private final Cat cat;
    private final Crane crane;
    private final Effects effects;
    private final Shots shots;
    private final Squares marks;
    private final Squares bars;
    private final Baton baton;
    private final Sounds sounds;

    private Picture picture;
    /** Whether {@link #picture} is a battle's, not how one begins. */
    private boolean told;
    private int round = -1;
    private int silent;
    private int ticks;
    private boolean ended;
    /** Ticks since. */
    private int over;
    /** Where a keep fell last, in the rules' x and z. */
    @Nullable
    private Vector3f fell;
    private final FxHandle air;
    private Ground plan;
    private final Map<Integer, Figurine> figurines = new HashMap<>();
    private final List<Figurine> fallen = new ArrayList<>();
    private final Map<Integer, Structure> structures = new HashMap<>();
    private final List<Structure> falling = new ArrayList<>();
    private final Map<Integer, Lump> lumps = new HashMap<>();
    private final List<PrefabInstance> flags = new ArrayList<>();
    private final Deque<Notice> notices = new ArrayDeque<>();
    @Nullable
    private Notice alarm;
    /** The camps one's own side had when last heard of. */
    private final Set<Integer> owned = new HashSet<>();

    Scene(BoardComponent board) {
        this.board = board;
        PrefabInstance tree = board.owner().root().tree();
        level = board.level();
        place = Place.of(tree);
        Mips.readAll();
        night = new Night(place);
        night.show(tree.root());
        train = new Train(level, place, night);
        cat = new Cat(level, place, night);
        crane = new Crane(level, place);
        effects = new Effects(tree, level, place, crane, night, cat);
        shots = new Shots(level, place, night);
        marks = new Squares(level, place, PropLook.MARK);
        bars = new Squares(level, place, PropLook.BAR);
        baton = new Baton(this);
        sounds = new Sounds(this);
        air = effects.airs();
        for (Layout.Spot camp : FloorPlan.LAYOUT.camps()) {
            PrefabInstance flag = LocalPrefabs.spawn(level, PropLook.prefab(PropLook.FLAG),
                    place.at(camp.column() * Ground.CELL, camp.row() * Ground.CELL, 0.33f), place.front(), null);
            night.show(flag.root());
            flags.add(flag);
        }
        setOut();
        ALL.add(this);
        ask(BoardAct.Action.LOOK, 0, 0, 0);
    }

    /** The boards shown here now. */
    public static List<Scene> shown() {
        return List.copyOf(ALL);
    }

    // ---- for the screen, the baton and tests

    public BoardComponent board() {
        return board;
    }

    Place place() {
        return place;
    }

    Crane crane() {
        return crane;
    }

    Effects effects() {
        return effects;
    }

    Train train() {
        return train;
    }

    Cat cat() {
        return cat;
    }

    /** Whether the battle that is shown here has been won. */
    boolean isOver() {
        return ended;
    }

    Night night() {
        return night;
    }

    Squares marks() {
        return marks;
    }

    Baton baton() {
        return baton;
    }

    Level level() {
        return level;
    }

    int ticks() {
        return ticks;
    }

    public Picture picture() {
        return picture;
    }

    /** Where one may still build. */
    Ground plan() {
        return plan;
    }

    @Nullable
    Figurine figurine(int id) {
        return figurines.get(id);
    }

    /** Where in the level a place of the floor is, {@code high} blocks over it. */
    public Vec3 at(float x, float z, float high) {
        return place.at(x, z, high);
    }

    /** Where on the floor a unit is shown at this moment, or null. */
    @Nullable
    public float[] shownAt(int id) {
        Figurine one = figurines.get(id);
        return one == null ? null : new float[] {one.x(), one.z()};
    }

    Collection<Figurine> figurines() {
        return figurines.values();
    }

    /** How many cheer now. */
    public long cheering() {
        return figurines.values().stream().filter(Figurine::cheers).count();
    }

    /** The side this client's player commands, or null. */
    @Nullable
    Side mine() {
        return board.sideOf(Minecraft.getInstance().player);
    }

    /** The side this player sees the battle from. */
    Side seenFrom() {
        Side mine = mine();
        return mine == null ? Side.TOYS : mine;
    }

    static int colour(@Nullable Side side) {
        return side == null ? NOBODY : side == Side.TOYS ? TOYS : MICE;
    }

    void ask(BoardAct.Action action, int a, int b, int c) {
        PacketDistributor.sendToServer(new BoardAct(board.hostEntity().getId(), action, a, b, c));
    }

    Deque<Notice> notices() {
        return notices;
    }

    /** The last thing that cried for help. */
    @Nullable
    Notice alarm() {
        return alarm;
    }

    static Component text(String key, Object... with) {
        return Component.translatable(TabletopExample.NS + "." + key, with);
    }

    static Component name(UnitType type) {
        return text("unit." + type.name().toLowerCase(Locale.ROOT));
    }

    static Component name(Side side, BuildingType type) {
        return text("building." + PropLook.of(side, type));
    }

    Notice say(Component text, boolean bad, float x, float z) {
        Notice notice = new Notice(text, bad, x, z, ticks);
        // the same again only moves the old one down
        notices.removeIf(old -> old.text().equals(text));
        notices.addLast(notice);
        while (notices.size() > 5) {
            notices.removeFirst();
        }
        return notice;
    }

    // ---- what it is told

    /** Lets go of the battle that was shown: in the next one its numbers mean others. */
    private void sweep() {
        figurines.values().forEach(Figurine::remove);
        figurines.clear();
        structures.values().forEach(Structure::remove);
        structures.clear();
        ended = false;
        fell = null;
        alarm = null;
        notices.clear();
        owned.clear();
        night.clean();
        baton.clear();
    }

    /** The floor as a battle begins. */
    private void setOut() {
        sweep();
        picture = new Picture();
        picture.tell(new World(FloorPlan.LAYOUT, 0), List.of());
        told = false;
        show(true);
    }

    @Override
    public void hear(BoardNews news) {
        boolean begins = false;
        if (news.whole()) {
            picture = new Picture();
            told = true;
            if (news.round() != round) {
                round = news.round();
                sweep();
                begins = crane.isOpen();
            }
        } else if (!told || news.round() != round) {
            return;
        }
        silent = 0;
        List<Event> events = picture.hear(news.bytes());
        events.forEach(this::before);
        show(news.whole());
        events.forEach(this::after);
        baton.forget();
        if (begins) {
            effects.announce(Cue.BEGIN);
            Picture.House keep = keep(seenFrom());
            crane.swoop(keep.x(), keep.z());
        }
        if (picture.winner() != null && !ended) {
            ended = true;
            over = 0;
            // a keep that fell before is not what ended it
            fell = gaveUp() ? null : fell;
            figurines.values().stream().filter(one -> one.side() == picture.winner()).forEach(Figurine::cheer);
            if (crane.isOpen()) {
                effects.announce(picture.winner() == seenFrom() ? Cue.WON : Cue.LOST);
                if (fell != null) {
                    crane.glide(fell.x, fell.z, 6.5f, 0f);
                }
            }
        }
    }

    /** Whether who has lost still had a keep that would have let them go on. */
    boolean gaveUp() {
        return picture.winner() != null && picture.houses().stream().anyMatch(
                house -> house.side() != picture.winner() && house.type() == BuildingType.KEEP && house.isFinished());
    }

    /** The first of a side's keeps, or null. */
    @Nullable
    Picture.House keep(Side side) {
        for (Picture.House house : picture.houses()) {
            if (house.side() == side && house.type() == BuildingType.KEEP) {
                return house;
            }
        }
        return null;
    }

    /** Lets the view go to one's own keep. */
    void goHome() {
        Picture.House keep = keep(seenFrom());
        if (keep != null) {
            crane.look(keep.x(), keep.z());
        }
    }

    /** Where most fight with each other, as x and z and how many about there; null in peace. */
    @Nullable
    public float[] fight() {
        float best = 0f;
        float[] where = null;
        for (Figurine one : figurines.values()) {
            float foes = 0f;
            float all = 0f;
            for (Figurine other : figurines.values()) {
                float near = Math.max(0f, 2f - (float) Math.hypot(one.x() - other.x(), one.z() - other.z()));
                all += near;
                foes += other.side() == one.side() ? 0f : near;
            }
            if (foes * all > best) {
                best = foes * all;
                where = new float[] {one.x(), one.z(), foes};
            }
        }
        return where;
    }

    /** Lets the view go to a place slowly, as a film shows it: from how {@code far}, and turned how much to the left. */
    public void film(float x, float z, float far, float turn) {
        crane.glide(x, z, far, turn);
    }

    /** Brings what stands here in line with the picture. */
    private void show(boolean atOnce) {
        Set<Integer> there = new HashSet<>();
        for (Picture.Figure figure : picture.figures()) {
            there.add(figure.id());
            Figurine one = figurines.get(figure.id());
            if (one != null && one.type != figure.type()) {
                one.remove();
                one = null;
            }
            if (one == null) {
                figurines.put(figure.id(), new Figurine(level, place, night, effects, figure));
            } else {
                one.hear(figure);
            }
        }
        keep(figurines, there, Figurine::remove);

        there.clear();
        for (Picture.House house : picture.houses()) {
            there.add(house.id());
            Structure one = structures.get(house.id());
            boolean first = one == null;
            if (first) {
                one = new Structure(level, place, night, effects, house.side(), house.type(), house.x(), house.z(), false);
                structures.put(house.id(), one);
            }
            one.hear(house.life(), house.built(), house.isFinished(), house.stands(), first && atOnce);
        }
        keep(structures, there, Structure::remove);

        there.clear();
        for (Picture.Heap heap : picture.heaps()) {
            there.add(heap.id());
            Lump lump = lumps.computeIfAbsent(heap.id(), id -> {
                PrefabInstance pile = LocalPrefabs.spawn(
                        level, PropLook.prefab(PropLook.of(heap.goods())), place.at(heap.x(), heap.z(), 0f), place.front(), null);
                night.show(pile.root());
                return new Lump(pile, heap);
            });
            lump.size = 0.45f + 0.75f * heap.left() / heap.whole();
            lump.tree.root().transform().localScale(lump.size, lump.size, lump.size);
        }
        keep(lumps, there, lump -> LocalPrefabs.destroy(lump.tree));

        for (int i = 0; i < flags.size() && i < picture.reels().size(); i++) {
            int rgb = colour(picture.reels().get(i).owner());
            Vector4f tint = new Vector4f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
            for (MeshRendererBase mesh : flags.get(i).root().getComponentsInChildren(MeshRendererBase.class, new ArrayList<>())) {
                mesh.setCustomPrimitiveDataFloat(PropLook.DYED, 1f);
                mesh.setCustomPrimitiveDataVector4(PropLook.DYE, tint);
            }
        }
        plan = picture.plan(FloorPlan.LAYOUT);
    }

    private static <T> void keep(Map<Integer, T> things, Set<Integer> there, Consumer<T> remove) {
        for (Iterator<Map.Entry<Integer, T>> all = things.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<Integer, T> entry = all.next();
            if (!there.contains(entry.getKey())) {
                remove.accept(entry.getValue());
                all.remove();
            }
        }
    }

    /** What has to be seen while those it happened to are still here. */
    private void before(Event event) {
        switch (event.kind()) {
            case DIED -> {
                Figurine one = figurines.remove(event.id());
                if (one != null) {
                    one.fall();
                    fallen.add(one);
                }
            }
            case RAZED -> {
                Structure one = structures.remove(event.id());
                if (one != null) {
                    one.fall();
                    falling.add(one);
                    fell = one.type == BuildingType.KEEP ? new Vector3f(one.x, 0f, one.z) : fell;
                }
            }
            case SHOT -> shoot(event);
            default -> {
            }
        }
    }

    private void shoot(Event event) {
        Figurine by = figurines.get(event.id());
        Structure from = structures.get(event.id());
        if (by == null && from == null) {
            return;
        }
        Figurine whom = figurines.get(event.other());
        Structure what = structures.get(event.other());
        Vector3f to = whom != null ? new Vector3f(whom.x(), 0.6f * whom.height(), whom.z())
                : new Vector3f(event.x(), what == null ? 0.1f : 0.4f, event.z());
        if (by != null) {
            UnitType type = by.type;
            float high = type == UnitType.CANNON ? 0.24f : 0.7f * by.height();
            Vector3f muzzle = new Vector3f(by.x(), high, by.z());
            muzzle.lerp(to, Math.min(0.4f, 0.28f / Math.max(0.28f, muzzle.distance(to))));
            shots.fly(PropLook.shot(type.side, type.role), muzzle, to, type.throwsAt(),
                    type == UnitType.CANNON ? 0.55f : type == UnitType.SLINGER ? 0.18f : 0f);
            Cue cue = type == UnitType.CANNON ? Cue.CANNON : type == UnitType.SLINGER ? Cue.SLING : Cue.MUSKET;
            effects.play(cue, place.at(muzzle.x, muzzle.z, muzzle.y));
        } else {
            Vector3f muzzle = new Vector3f(from.x, PropLook.muzzle(from.type), from.z);
            shots.fly(PropLook.shot(from.side, null), muzzle, to, BuildingType.THROWS_AT, 0.05f);
            effects.play(Cue.TOWER, place.at(muzzle.x, muzzle.z, muzzle.y));
        }
    }

    /** What is said of it, and what is seen where nothing was before. */
    private void after(Event event) {
        Side mine = mine();
        boolean own = event.side() == mine;
        switch (event.kind()) {
            case BURST -> {
                effects.play(Cue.BURST, place.at(event.x(), event.z(), 0.15f));
                effects.shake(place.at(event.x(), event.z(), 0f), 0.5f);
            }
            case LAID -> effects.play(Cue.LAID, place.at(event.x(), event.z(), 0.1f));
            case BUILT -> {
                effects.play(Cue.BUILT, place.at(event.x(), event.z(), 0.5f));
                Picture.House house = picture.house(event.id());
                if (own && house != null) {
                    say(text("says.built", name(house.side(), house.type())), false, event.x(), event.z());
                }
            }
            case TRAINED -> {
                effects.play(Cue.TRAINED, place.at(event.x(), event.z(), 0.2f));
                if (UnitType.at(event.other()).role == Role.HERO && (own || mine == null) && crane.isOpen()) {
                    effects.hero(event.side());
                }
                if (own && UnitType.at(event.other()).role == Role.HERO) {
                    say(text("says.hero", name(UnitType.at(event.other()))), false, event.x(), event.z());
                }
            }
            case EMPTIED -> {
                // a pile is nobody's: only those near one's own keep are missed
                Picture.House keep = mine == null ? null : keep(mine);
                if (keep != null && Math.hypot(keep.x() - event.x(), keep.z() - event.z()) < 6) {
                    say(text("says.emptied"), true, event.x(), event.z());
                }
            }
            case TAKEN -> {
                effects.play(Cue.CAMP, place.at(event.x(), event.z(), 0.5f));
                if (mine != null && (own || owned.contains(event.id()))) {
                    say(text(own ? "says.taken" : "says.lost_camp"), !own, event.x(), event.z());
                }
                owned.remove(event.id());
                if (own) {
                    owned.add(event.id());
                }
            }
            case ALARM -> {
                if (own) {
                    String what = event.other() == 2 ? "keep" : event.other() == 1 ? "building" : "units";
                    alarm = say(text("says.attacked_" + what), true, event.x(), event.z());
                    if (crane.isOpen()) {
                        effects.announce(Cue.ALARM);
                    }
                }
            }
            case NO_BEDS -> {
                if (own) {
                    say(text("says.no_beds", name(mine, BuildingType.SUPPLY)), true, -1f, -1f);
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void refused(Refusal refusal) {
        Side side = seenFrom();
        Component why = switch (refusal) {
            case NEEDS_BARRACKS -> text("refused.needs", name(side, BuildingType.BARRACKS));
            case NEEDS_WORKSHOP -> text("refused.needs", name(side, BuildingType.WORKSHOP));
            default -> text("refused." + refusal.name().toLowerCase(Locale.ROOT));
        };
        refuse(why);
    }

    void refuse(Component why) {
        say(why, true, -1f, -1f);
        effects.announce(Cue.REFUSED);
    }

    // ---- as time goes by

    /** Whether everything there was to see of the end has been seen. */
    boolean isShown() {
        return ended && board.round() == round && over > (fell == null ? 40 : 95);
    }

    /** First what fell is looked at, then who stands. */
    private void celebrate() {
        int since = over - (fell == null ? 5 : 58);
        Picture.House keep = picture.winner() == null ? null : keep(picture.winner());
        if (keep == null || since < 0) {
            return;
        }
        if (since == 0 && crane.isOpen()) {
            crane.glide(keep.x(), keep.z(), 7.5f, 0f);
        }
        if (since % 34 == 14 && since < 34 * 5) {
            effects.show("won", place.at(keep.x() + 1.6f * (since / 34 % 3 - 1), keep.z() + 0.9f, 0.3f));
        }
    }

    @Override
    public void tick() {
        ticks++;
        effects.tick();
        if (ended) {
            over++;
            celebrate();
        }
        sounds.heat(effects.takeHeat());
        sounds.tick();
        notices.removeIf(notice -> ticks - notice.tick() > READ);
        silent++;
        if (board.isRunning() && silent > SILENCE) {
            silent = 0;
            ask(BoardAct.Action.LOOK, 0, 0, 0);
        }
        // a battle's first news may be here before the board says that it runs
        boolean left = board.round() == round && board.seats().isEmpty() && !ended;
        if (told && !board.isRunning() && (left || board.round() > round)) {
            // they left in the middle of it, or somebody waits for the next one
            setOut();
        }
    }

    @Override
    public void frame(float seconds) {
        crane.frame(seconds);
        if (crane.commands() > 0f) {
            PhotonPostFX.submit(EDGES, Map.of("Offset", 1.0f, "Darkness", 1.15f), 0.5f * crane.commands());
        }
        figurines.values().forEach(one -> one.frame(seconds));
        structures.values().forEach(one -> one.frame(seconds));
        fallen.removeIf(one -> {
            one.frame(seconds);
            if (one.isGone()) {
                one.remove();
            }
            return one.isGone();
        });
        falling.removeIf(one -> {
            one.frame(seconds);
            if (one.isGone()) {
                one.remove();
            }
            return one.isGone();
        });
        shots.frame(seconds);
        shade(seconds);
        markCamps();
        for (Figurine one : figurines.values()) {
            marks.mark(PropLook.Figure.BASE, one.x(), one.z(), 2.3f * one.type.radius, colour(one.side()), 0.8f, 1f);
        }
        baton.frame(seconds);
        marks.done();
        float near = (float) Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(place.origin());
        if (near < 26f) {
            drawBars();
        }
        bars.done();
    }

    /** Tells the shaders where everything stands now. */
    private void shade(float seconds) {
        Relief relief = night.relief;
        relief.begin();
        for (Lump lump : lumps.values()) {
            relief.put(PropLook.of(lump.heap.goods()), lump.heap.x() - FloorPlan.WIDE / 2, lump.heap.z() - FloorPlan.DEEP / 2,
                    (float) Math.PI, lump.size, 1f, 0f);
        }
        train.frame(seconds, relief, effects);
        cat.frame(seconds, effects);
        structures.values().forEach(one -> one.stand(relief));
        falling.forEach(one -> one.stand(relief));
        figurines.values().forEach(one -> one.stand(relief));
        fallen.forEach(one -> one.stand(relief));
        night.frame(seconds, crane.commands());
    }

    private void markCamps() {
        List<Layout.Spot> camps = FloorPlan.LAYOUT.camps();
        for (int i = 0; i < camps.size() && i < picture.reels().size(); i++) {
            Picture.Reel reel = picture.reels().get(i);
            boolean changes = reel.taker() != null && reel.taker() != reel.owner() && reel.progress() > 0f;
            marks.mark(PropLook.Figure.CAMP, camps.get(i).column() * Ground.CELL, camps.get(i).row() * Ground.CELL, 2.1f * Camp.WIDE,
                    colour(changes ? reel.taker() : reel.owner()), 0.9f, changes ? reel.progress() : reel.owner() == null ? 0f : 1f);
        }
    }

    /** Over who is hurt, and who is selected. */
    private void drawBars() {
        Quaternionf facing = new Quaternionf(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        Side from = seenFrom();
        for (Figurine one : figurines.values()) {
            if (one.life() < one.type.life || baton.isChosen(one.id)) {
                float part = (float) one.life() / one.type.life;
                float wide = 0.2f + 0.9f * one.type.radius;
                bars.bar(one.at(one.height() + 0.09f), facing, wide, 0.045f, health(one.side() == from, part), part);
            }
        }
        for (Picture.House house : picture.houses()) {
            Structure one = structures.get(house.id());
            boolean chosen = baton.isChosen(house.id());
            if (!house.isFinished()) {
                bars.bar(one.top(), facing, 0.9f, 0.07f, 0x60C0FF, house.built());
            } else if (chosen || house.life() < house.type().life) {
                float part = (float) house.life() / house.type().life;
                bars.bar(one.top(), facing, 0.3f + 0.16f * house.type().cells, 0.08f, health(house.side() == from, part), part);
            }
        }
    }

    private static int health(boolean own, float part) {
        return own ? part > 0.6f ? 0x58D060 : part > 0.3f ? 0xE8C040 : 0xF05030 : 0xE04838;
    }

    /** How large a pile's mark has to be. */
    static float heapWide() {
        return Pile.CELLS * Ground.CELL * 1.5f;
    }

    @Override
    public void close() {
        ALL.remove(this);
        sounds.end();
        if (air != null) {
            air.stop(true);
        }
        crane.drop();
        shots.clear();
        marks.clear();
        bars.clear();
        baton.clear();
        figurines.values().forEach(Figurine::remove);
        fallen.forEach(Figurine::remove);
        structures.values().forEach(Structure::remove);
        falling.forEach(Structure::remove);
        lumps.values().forEach(lump -> LocalPrefabs.destroy(lump.tree));
        flags.forEach(LocalPrefabs::destroy);
        train.remove();
        cat.remove();
        night.gone();
    }}
