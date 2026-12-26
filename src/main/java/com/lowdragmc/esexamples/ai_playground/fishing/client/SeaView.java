package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct;
import com.lowdragmc.esexamples.ai_playground.fishing.Parts;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.SeaLook;
import com.lowdragmc.esexamples.ai_playground.fishing.client.Effects.Cue;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Sea;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Water;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A bottle as this client shows it: all that moves in it, by the news of the server and the time they are shown at. */
public final class SeaView implements BottleComponent.View {

    private static final List<SeaView> ALL = new ArrayList<>();
    /** From so far away the bottle is worth asking about. */
    private static final double SEES = 110;
    private static final float DAWNS = 24f;
    /** How fast the Old One's light goes round, radians a second. */
    private static final float ROUND = 0.55f;
    /** So far from the glass one hears what goes on in there. */
    private static final float NEAR = 12f;
    /** Radians a second a reel goes round as its sound was made: fifteen clicks in one and a quarter seconds. */
    private static final float WINDS = 5.03f;

    /** How a voyage begins. */
    private static final Voyage MOORED = new Voyage(0);

    private record Said(int tick, Report.Line line) {}

    private record Due(int tick, Moment moment) {}

    /** What is shown of one of the crew: the rod, the line, and what is said of them. */
    private final class Other {
        final RodLook rod = new RodLook(level, place);
        final LineLook line = new LineLook(level, place);
        final Arms arms = new Arms(SeaView.this);
        final ArrayDeque<Said> said = new ArrayDeque<>();
        /** Ticks since a bite, by the voyage's time; far away when there is none. */
        double bit = -1e9;
        double nibbled = -1e9;
        int holds;
        double plopped = -1e9;
        double cast = -1e9;
        Winding winding = new Winding(0f, 0f);
        float out;
        boolean wasFast;
        /** How far the rod is swung back, as others see it. */
        float back;
        @Nullable
        Trophy trophy;

        Other() {
            rod.dress(board);
            line.dress(board);
        }

        void forget() {
            said.clear();
            bit = nibbled = plopped = cast = -1e9;
        }

        void close() {
            rod.close();
            line.close();
            if (trophy != null) {
                trophy.close();
            }
        }
    }

    private final BottleComponent bottle;
    private final Level level;
    private final Place place;
    final Clock clock = new Clock();
    final BoatLook[] boats;
    private final FishLook[] fish = new FishLook[Sea.count()];
    private final Other[] others = new Other[Voyage.FISHERS];
    final OldLook old;
    final LeapEye leapEye;
    final Effects effects;
    private final Sounds sounds = new Sounds(this);
    private final Board board;
    /** What is seen from within only, from outside only, and while the Old One's lamp burns. */
    private final ESObject sky;
    private final ESObject depth;
    private final ESObject beam;
    private final ESObject rain;
    private final ArrayDeque<Due> due = new ArrayDeque<>();
    final Notices notices = new Notices();
    private final Air air;

    /** The voyage the notices are of. */
    private int noticed;
    private int voyage;
    private int silent;
    private float flash;
    /** Which way the last lightning was, seen from the middle. */
    private float struck;
    private float dawn;
    private float weather;
    private float boatYaw;
    private boolean inBoat;
    @Nullable
    private Voyage.Phase phase;
    private boolean leapt;
    private long told;
    private int heardFish;
    private boolean hidesFish;

    SeaView(BottleComponent bottle) {
        this.bottle = bottle;
        level = bottle.level();
        place = bottle.place();
        boats = new BoatLook[] {new BoatLook(level, place), new BoatLook(level, place)};
        old = new OldLook(level, place);
        leapEye = new LeapEye(level, this);
        effects = new Effects(this, level, place);
        board = new Board(bottle.hostEntity().getId());
        board.show(bottle.owner().root());
        for (BoatLook boat : boats) {
            boat.dress(board);
        }
        old.dress(board);
        sky = bottle.owner().root().findByName(Parts.SKY);
        depth = bottle.owner().root().findByName(Parts.DEPTH);
        beam = bottle.owner().root().findByName(Parts.BEAM);
        rain = bottle.owner().root().findByName(Parts.RAIN);
        beam.setVisible(false);
        rain.setVisible(false);
        air = new Air(bottle.owner().root());
        Mips.readAll();
        ALL.add(this);
    }

    /** Those this client shows. */
    static List<SeaView> shown() {
        return ALL;
    }

    /** One this client shows, whoever sails in it, or null. */
    @Nullable
    public static SeaView any() {
        return ALL.isEmpty() ? null : ALL.getFirst();
    }

    /** Whether it has heard how things stand in there. */
    public boolean knows() {
        return clock.isSet();
    }

    /** The bottle this client's player sails in, or null. */
    @Nullable
    public static SeaView mine() {
        Player player = Minecraft.getInstance().player;
        for (SeaView view : ALL) {
            if (player != null && view.chart().sailor(player) != null) {
                return view;
            }
        }
        return null;
    }

    public Place place() {
        return place;
    }

    public Chart chart() {
        return bottle.chart();
    }

    public BottleComponent bottle() {
        return bottle;
    }

    /** This client's player among the crew. */
    @Nullable
    public Chart.Sailor me() {
        Player player = Minecraft.getInstance().player;
        return player == null ? null : chart().sailor(player);
    }

    void ask(FishingAct.Action action, int number, float much) {
        Entity host = bottle.hostEntity();
        // a screen may still be open for a moment when the bottle is gone
        if (host != null) {
            PacketDistributor.sendToServer(new FishingAct(host.getId(), action, number, much));
        }
    }

    float weather() {
        return weather;
    }

    float dawn() {
        return dawn;
    }

    float flash() {
        return flash;
    }

    /** The voyage's tick that is shown in this frame. */
    double show(float partial) {
        return clock.at(partial);
    }

    static float partial() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    /** How much this client's player hears of what is in there: 1 within, a little close to the glass, 0 farther off. */
    float hears() {
        if (me() != null) {
            return 1f;
        }
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return place.isInside(ear, 0.3f) ? 1f : place.isInside(ear, NEAR) ? 0.35f : 0f;
    }

    /** What the hands of one of the crew do: at once for this client's player, else as it was told. */
    @Nullable
    Report.Line hand(int who) {
        Report.Line line = clock.isSet() ? line(who, clock.now()) : null;
        Chart.Sailor me = me();
        Angling mine = Angling.mine();
        return line == null || me == null || me.who() != who || mine == null ? line : line.with(mine.reels(), mine.gives());
    }

    /**
     * How a reel goes round.
     *
     * @param in as it is wound: how fast, 1 is as its sound was made; 0 while it is not
     * @param out blocks a second of line that run off it
     */
    record Winding(float in, float out) {}

    Winding winding(int who) {
        return others[who] == null ? new Winding(0f, 0f) : others[who].winding;
    }

    private void winds(int who) {
        Other other = others[who];
        Report.Line line = other == null ? null : hand(who);
        if (line == null) {
            return;
        }
        boolean fast = line.state() == Tackle.State.FAST;
        float runs = fast && other.wasFast ? (line.out() - other.out) * 20f : 0f;
        other.out = line.out();
        other.wasFast = fast;
        float out = other.winding.out + (runs - other.winding.out) * 0.3f;
        boolean winds = line.reels() && line.state() != Tackle.State.HOME && line.state() != Tackle.State.GONE;
        // a better reel is a faster one, and line that is torn off it holds it up
        float in = winds ? Math.clamp(0.85f + 0.13f * chart().step(Voyage.Ware.REEL) - 0.12f * Math.max(0f, out), 0.7f, 1.4f) : 0f;
        other.winding = new Winding(in, Math.max(0f, out));
    }

    /** Where the reel of one of the crew is, in the rules' places. */
    Vector3f reel(int who) {
        return others[who] == null ? new Vector3f() : others[who].rod.on(Parts.ROD_GRIP);
    }

    // ---- the news

    @Override
    public void hear(Report report) {
        silent = 0;
        if (report.whole) {
            // maybe of another voyage, whose ticks count from its own beginning
            clock.reset();
            due.clear();
            for (BoatLook boat : boats) {
                boat.forget();
            }
            for (Other other : others) {
                if (other != null) {
                    other.forget();
                }
            }
        }
        clock.hear(report.tick);
        for (Report.Boat boat : report.boats) {
            boats[boat.number()].hear(report.tick, boat, boats[1 - boat.number()].now);
        }
        for (int i = 0; i < others.length; i++) {
            Report.Line line = null;
            for (Report.Line each : report.lines) {
                line = each.who() == i ? each : line;
            }
            if (line == null) {
                if (others[i] != null) {
                    others[i].close();
                    others[i] = null;
                }
                continue;
            }
            if (others[i] == null) {
                others[i] = new Other();
            }
            others[i].said.addLast(new Said(report.tick, line));
            while (others[i].said.size() > 12) {
                others[i].said.removeFirst();
            }
        }
        double show = clock.at(partial());
        for (Report.Told one : report.fish) {
            if (one.fish() < 0 || one.fish() >= fish.length) {
                continue;
            }
            if (fish[one.fish()] == null) {
                fish[one.fish()] = new FishLook(level, place, Sea.kindOf(one.fish()), one.fish());
                fish[one.fish()].dress(board);
            }
            fish[one.fish()].hear(one, show);
            heardFish++;
        }
        old.hear(report.tick, report.old);
        for (Moment moment : report.moments) {
            due.addLast(new Due(report.tick, moment));
        }
        told++;
    }

    /** The last one is out: their rods and their catch go, and the Old One and the fish swim off. */
    private void nobody() {
        for (int i = 0; i < others.length; i++) {
            if (others[i] != null) {
                others[i].close();
                others[i] = null;
            }
        }
        if (old.now() != null) {
            old.hear(0, null);
        }
        for (int i = 0; i < fish.length; i++) {
            if (fish[i] != null) {
                fish[i].close();
                fish[i] = null;
            }
        }
    }

    // ---- every tick

    @Override
    public void tick() {
        clock.tick();
        effects.tick();
        sounds.tick();
        Chart chart = chart();
        LocalPlayer player = Minecraft.getInstance().player;
        silent++;
        if (chart.number() != voyage && !chart.crew().isEmpty() || silent > 100 && silent % 100 == 0) {
            if (player != null && player.distanceToSqr(bottle.hostEntity()) < SEES * SEES) {
                voyage = chart.number();
                ask(FishingAct.Action.LOOK, 0, 0f);
            }
        }
        if (chart.crew().isEmpty()) {
            nobody();
        }
        if (me() == null || chart.number() != noticed) {
            notices.again();
            noticed = chart.number();
        }
        if (!clock.isSet()) {
            // nobody sails: the boats lie where a voyage begins
            for (int i = 0; i < 2; i++) {
                boats[i].moored(MOORED.boats[i], level.getGameTime() % 72000);
            }
            air.tick(0f, 0f);
            return;
        }
        double now = clock.now();
        weather = chart.weather().at(now);
        dawn = chart.phase() == Voyage.Phase.DAWN ? (float) Math.clamp((now - chart.since()) / 20.0 / DAWNS, 0, 1) : 0f;
        flash = Math.max(0f, flash - 0.22f);
        air.tick(weather, dawn);
        Chart.Sailor me = me();
        for (int i = 0; i < 2; i++) {
            boolean mine = me != null && me.boat() == i && me.seat() == 0;
            boats[i].rows(mine);
            if (chart.crew().isEmpty()) {
                boats[i].moored(MOORED.boats[i], now);
                continue;
            }
            if (mine && boats[i].rower.knows()) {
                Oars.row(this, boats[i], boats[1 - i].now);
            }
            boats[i].tick(now, weather, chart.planks().get(i));
        }
        if (me != null) {
            Oars.tell(this, me);
        }
        for (int i = 0; i < others.length; i++) {
            winds(i);
        }
        turns(chart);
        while (!due.isEmpty() && due.peekFirst().tick <= now) {
            Due next = due.removeFirst();
            happens(next.moment, next.tick);
        }
    }

    /** What is heard as the voyage goes over into its next part, by who was there before. */
    private void turns(Chart chart) {
        Voyage.Phase now = chart.phase();
        if (phase == Voyage.Phase.FISHING && now == Voyage.Phase.STORM) {
            effects.sound(Cue.STORM_COMES, new Vector3f());
            notices.say("storm", 1);
        }
        phase = now;
        Report.Old it = old.now();
        // its leap is heard from before it is out of the water, and ends as it falls back
        boolean leaps = it != null && it.phase() == OldOne.Phase.LEAPS;
        if (leaps && !leapt && it.since() < 10) {
            effects.sound(Cue.BREACH, old.at);
        }
        leapt = leaps;
    }

    /** At the end of a client's tick, after its player has had theirs: whoever sits in a boat looks round with it. */
    void afterTick() {
        LocalPlayer player = Minecraft.getInstance().player;
        Chart.Sailor me = me();
        boolean sits = me != null && me.boat() >= 0 && player.getVehicle() == bottle.hostEntity() && boats[me.boat()].isKnown();
        if (sits) {
            float yaw = place.yaw(boats[me.boat()].now.yaw);
            if (inBoat) {
                player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw - boatYaw));
            }
            boatYaw = yaw;
            if (!inBoat) {
                // Minecraft's advice on how to get off its own boats
                Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
            }
        }
        inBoat = sits;
    }

    @Override
    @Nullable
    public Vector3f eye(int boat, int seat) {
        return boats[boat].isKnown() ? boats[boat].eye(seat) : null;
    }

    @Override
    public float yaw(int boat) {
        return boats[boat].now.yaw;
    }

    /** The eye of {@code sailor} in this frame, in the rules' places. */
    @Nullable
    Vector3f eye(Chart.Sailor sailor, float partial) {
        Player player = level.getPlayerByUUID(sailor.player());
        return player == null ? null : place.rules(player.getEyePosition(partial));
    }

    // ---- what happens

    private void happens(Moment moment, int tick) {
        Chart.Sailor me = me();
        boolean mine = me != null && moment.who() == me.who();
        boolean myBoat = me != null && me.boat() >= 0 && moment.who() == me.boat();
        Other other = moment.who() >= 0 && moment.who() < others.length ? others[moment.who()] : null;
        switch (moment.type()) {
            case CAST -> {
                if (other != null) {
                    other.cast = tick;
                }
                if (!mine) {
                    effects.play(Cue.CAST, moment.at());
                }
            }
            case PLOP -> {
                if (other != null) {
                    other.plopped = tick;
                }
                if (!mine) {
                    effects.play(Cue.PLOP, moment.at());
                }
            }
            case NIBBLE -> {
                if (other != null) {
                    other.nibbled = tick;
                }
                effects.show(Cue.NIBBLE, moment.at(), 1f);
                effects.sound(Cue.NIBBLE, atRod(other, moment));
                if (mine) {
                    notices.say("nibbles", 0);
                }
            }
            case BITE -> {
                if (other != null) {
                    other.bit = tick;
                    other.holds = (int) moment.much();
                }
                // it is the bell at the rod's tip that rings
                effects.show(Cue.BITE, moment.at(), 1f);
                effects.sound(Cue.BITE, atRod(other, moment));
                if (mine) {
                    notices.bites();
                }
            }
            case SCARED, SPAT -> {
                effects.play(moment.type() == Moment.Type.SPAT ? Cue.SPAT : Cue.SCARED, moment.at());
                if (mine) {
                    notices.say(moment.type() == Moment.Type.SPAT ? "too_late" : "too_early", 1);
                }
            }
            case HOOKED -> {
                effects.show(Cue.HOOKED, moment.at(), 1f);
                effects.sound(Cue.HOOKED, atRod(other, moment));
                if (mine) {
                    Lessons.did(Lessons.Lesson.WAIT);
                    notices.say("hooked", 2);
                }
            }
            case LEAPS, FALLS -> effects.play(moment.type() == Moment.Type.LEAPS ? Cue.LEAPS : Cue.FALLS, moment.at(), moment.much(), 1f);
            case LOST -> {
                effects.play(Cue.SNAPS, atRod(other, moment));
                if (mine) {
                    notices.say("lost." + Fight.End.values()[Math.clamp(moment.what(), 0, 5)].name().toLowerCase(java.util.Locale.ROOT), 1);
                }
            }
            case CATCH -> caught(moment, other, mine);
            case STROKE -> {
                // who rows here has heard it already
                if (!boats[moment.who() & 1].rower.knows()) {
                    strokes(boats[moment.who() & 1]);
                }
            }
            case BUMP -> {
                effects.play(Cue.BUMP, moment.at(), Math.min(1f, moment.much() / 3f), 0.8f);
                BoatLook boat = boats[moment.who() & 1];
                boat.rocked.knock(0.3f * moment.much(), 0.25f * moment.much(), 0.2f * moment.much());
                if (myBoat) {
                    Effects.shake(Math.min(0.5f, moment.much() * 0.15f));
                }
            }
            case SPLASH -> {
                effects.play(Cue.SPLASH, moment.at());
                if (mine) {
                    notices.wet();
                }
            }
            case INKS -> {
                effects.play(Cue.INKS, moment.at());
                Chart.Sailor by = chart().sailor(moment.who());
                // whoever sits in the same boat has it in the eyes
                if (me != null && by != null && by.boat() == me.boat()) {
                    notices.inks();
                }
            }
            case WEIGHED -> {
                effects.play(Cue.WEIGHED, moment.at());
                if (mine) {
                    notices.say("weighed", 2, moment.what());
                }
            }
            case BOUGHT -> effects.play(Cue.BOUGHT, moment.at());
            case ROARS -> {
                effects.play(Cue.ROARS, moment.at());
                notices.say("old.takes", 2);
                shake(0.6f);
            }
            case AIMS -> {
                effects.play(Cue.AIMS, moment.at());
                if (myBoat) {
                    notices.say("old.aims", 1);
                }
            }
            case RAMS -> {
                effects.play(Cue.RAMS, moment.at());
                boats[moment.who() & 1].rocked.knock(1.6f, 1.1f, 1.9f);
                if (myBoat) {
                    notices.say("old.rams", 1);
                    shake(1f);
                }
            }
            case MISSES -> {
                effects.play(Cue.MISSES, moment.at());
                if (myBoat) {
                    notices.say("old.misses", 2);
                }
            }
            case DIVES -> {
                effects.play(Cue.DIVES, moment.at());
                if (myBoat) {
                    notices.say("old.dives", 1);
                }
            }
            case BREACH -> effects.show(Cue.BREACH, moment.at(), 1f);
            case CRASH -> {
                effects.play(Cue.CRASH, moment.at());
                boats[Math.floorMod(moment.who(), 2)].rocked.knock(1.3f, 0.5f, 1.4f);
                shake(1f);
            }
            case SINKS -> {
                effects.play(Cue.SINKS, moment.at());
                if (myBoat || inBoat) {
                    notices.say("old.sinks", 1);
                    effects.after(35, () -> effects.sound(Cue.BROKE, moment.at()));
                }
            }
            case PLUCKED -> {
                effects.play(Cue.PLUCKED, moment.at());
                effects.after(26, () -> effects.play(Cue.GIVES, old.at));
                effects.after(Sounds.DAWN_AFTER, () -> effects.play(Cue.DAWN, moment.at()));
                notices.won();
            }
            case THUNDER -> {
                flash = 1f;
                struck = (float) Math.atan2(moment.at().x, moment.at().z - Place.MIDDLE);
                effects.after(5 + effects.random.nextInt(18), () -> effects.sound(Cue.THUNDER, moment.at(), moment.much(), 1f));
            }
        }
    }

    private static Vector3f atRod(@Nullable Other other, Moment moment) {
        return other == null ? moment.at() : other.rod.tip;
    }

    /** Only for who is in the bottle: the ground outside stands still. */
    private void shake(float much) {
        if (me() != null) {
            Effects.shake(much);
        }
    }

    /** The oars of a boat go in: heard once, seen at each blade that does. */
    void strokes(BoatLook boat) {
        effects.sound(Cue.STROKE, boat.at(1f));
        for (int side = -1; side <= 1; side += 2) {
            effects.show(Cue.STROKE, boat.blade(side, 1f), 1f);
        }
    }

    private void caught(Moment moment, @Nullable Other other, boolean mine) {
        Kind kind = Kind.at(moment.what() & 255);
        effects.show(Cue.CATCH, moment.at(), 1f);
        effects.sound(Cue.CATCH, atRod(other, moment));
        boolean isNew = (moment.what() & 256) != 0;
        boolean record = (moment.what() & 512) != 0;
        if (isNew) {
            effects.sound(Cue.NEW_KIND, atRod(other, moment));
            AlbumScreen.marks(kind);
        } else if (record) {
            effects.after(10, () -> effects.sound(Cue.RECORD, atRod(other, moment)));
        }
        if (other != null) {
            if (other.trophy != null) {
                other.trophy.close();
            }
            other.trophy = new Trophy(level, place, moment.who(), kind, moment.much(), moment.at(), isNew ? Cue.NEW_KIND : record ? Cue.RECORD : null);
            other.trophy.dress(board);
        }
        Chart.Sailor by = chart().sailor(moment.who());
        notices.caught(new Notices.Card(kind, moment.much(), by == null ? "" : by.name(), mine, isNew, record));
    }

    // ---- every frame

    @Override
    public void frame(float seconds) {
        float partial = partial();
        boolean within = Night.inside() == this;
        show(sky, within);
        show(depth, !within);
        // while nobody sails, the water goes on by the level's own time
        double show = clock.isSet() ? clock.at(partial) : level.getGameTime() % 72000 + partial;
        for (BoatLook boat : boats) {
            boat.frame(seconds, partial);
        }
        if (!clock.isSet()) {
            write(show, within);
            return;
        }
        for (FishLook one : fish) {
            if (one != null && hidesFish) {
                one.hide();
            } else if (one != null) {
                one.frame(show, seconds);
            }
        }
        old.frame(show, seconds);
        leapEye.frame(seconds, partial);
        Chart.Sailor me = me();
        for (int i = 0; i < others.length; i++) {
            // one's own is drawn with the eye, when that is known, unless one looks from elsewhere
            if (others[i] != null && (me == null || me.who() != i || isOutside())) {
                seen(i, me, show, seconds, partial);
            }
        }
        write(show, within);
    }

    /** Whether this client's player looks at themselves from outside. */
    boolean isOutside() {
        return leapEye.isSeen() || SequenceEye.isHeld() || !Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    /** One of the crew as others see them, with the rod or the oars in their hands. */
    private void seen(int who, @Nullable Chart.Sailor me, double show, float seconds, float partial) {
        Other other = others[who];
        Chart.Sailor sailor = chart().sailor(who);
        Player player = sailor == null ? null : level.getPlayerByUUID(sailor.player());
        Said said = said(other, show);
        if (player == null || said == null || !other.arms.holds(player, sailor, said.line, seconds, partial)) {
            other.rod.show(false);
            other.line.hide();
            return;
        }
        boolean swings = said.line.state() == Tackle.State.HOME && said.line.reels();
        float threw = (float) (show - other.cast) / 20f;
        other.back = threw >= 0f && threw < Angling.THROWS ? Angling.throwing(threw) : other.back + ((swings ? 0.85f : 0f) - other.back) * (1f - (float) Math.exp(-6f * seconds));
        boolean mine = me != null && me.who() == who && Angling.mine() != null;
        draw(who, place.rules(player.getEyePosition(partial)), said.line.yaw(), said.line.pitch(), other.back, mine ? Angling.mine().tackle() : null, other.arms, show, seconds);
        other.arms.reach(sailor, said.line, other.rod, other.trophy != null && other.trophy.isHeld() ? other.trophy.mouth() : null, seconds, partial);
    }

    /** The latest said of that line by then. */
    @Nullable
    private static Said said(Other other, double show) {
        Said last = other.said.peekFirst();
        for (Said one : other.said) {
            if (one.tick <= show) {
                last = one;
            }
        }
        return last;
    }

    @Nullable
    Report.Line line(int who, double show) {
        Said said = others[who] == null ? null : said(others[who], show);
        return said == null ? null : said.line;
    }

    /** The newest there is, shown or not. */
    @Nullable
    Report.Line latest(int who) {
        return others[who] == null || others[who].said.isEmpty() ? null : others[who].said.peekLast().line;
    }

    /** Where the server has the cork at that time. */
    private Vector3f cork(Other other, double show) {
        Said from = said(other, show);
        Said to = null;
        for (Said one : other.said) {
            if (one.tick > show) {
                to = one;
                break;
            }
        }
        Vector3f at = new Vector3f(from.line.cork());
        if (to != null && from.tick <= show && to.line.state() == from.line.state()) {
            at.lerp(to.line.cork(), (float) ((show - from.tick) / (to.tick - from.tick)));
        }
        return at;
    }

    /**
     * Draws the rod and the line of one of the crew.
     *
     * @param mine one's own cork, which is ahead of the server's; null for the others'
     * @param arms who holds it, for one who is seen; null for one's own as one sees it
     */
    void draw(int who, Vector3f eye, float yaw, float pitch, float back, @Nullable Tackle mine, @Nullable Arms arms, double show, float seconds) {
        Other other = others[who];
        Report.Line line = other == null ? null : line(who, show);
        if (line == null) {
            return;
        }
        Tackle.State state = mine == null ? line.state() : mine.state;
        Vector3f pull = new Vector3f();
        Vector3f mouth = null;
        FishLook hooked = null;
        if (state == Tackle.State.FAST && line.state() == Tackle.State.FAST) {
            hooked = line.fish() >= 0 && line.fish() < fish.length ? fish[line.fish()] : null;
            mouth = line.fish() == Report.OLD ? old.mouth() : hooked == null ? null : hooked.mouth();
            if (mouth != null) {
                pull.set(mouth).sub(other.rod.tip).normalize(0.12f + line.strain());
            }
        }
        if (state == Tackle.State.SWIMS) {
            double nibbled = (show - other.nibbled) / 20;
            double bit = (show - other.bit) / 20;
            float tug = nibbled > 0 && nibbled < 0.35 ? 0.35f * (float) Math.abs(Math.sin(nibbled * 18)) : 0f;
            if (bit > 0 && bit * 20 < other.holds) {
                tug = 0.75f;
            }
            Vector3f cork = mine != null ? mine.cork : line.cork();
            pull.set(cork).sub(other.rod.tip).normalize(0.05f + tug + (line.reels() ? 0.12f : 0f));
        }
        if (other.trophy != null) {
            if (other.trophy.isOver()) {
                other.trophy.close();
                other.trophy = null;
            } else {
                other.trophy.frame(eye, arms == null ? yaw : arms.yaw(), arms == null ? null : arms.shows(), seconds, effects);
            }
        }
        other.rod.show(true);
        float turns = other.winding.in * WINDS - Math.min(20f, other.winding.out * 6f);
        if (arms == null) {
            other.rod.before(eye, yaw, pitch, back, pull, turns, seconds);
        } else {
            other.rod.held(arms.grip, arms.way, Arms.ROD, back, pull, turns, seconds);
        }
        Vector3f tip = other.rod.tip;
        LineLook drawn = other.line;
        if (other.trophy != null && other.trophy.hangs()) {
            drawn.fast(tip, other.trophy.mouth(), 1f, show, weather, seconds);
            return;
        }
        switch (state) {
            case HOME -> drawn.dangles(tip, mine != null ? mine.lure : line.lure(), show);
            case GONE -> drawn.hide();
            case FLIES -> {
                Vector3f cork = mine != null ? mineAt(mine, show) : cork(other, show);
                drawn.out(tip, cork, 0f, mine != null ? mine.lure : line.lure(), null, 0.9f, show, weather, seconds);
            }
            case SWIMS -> {
                Vector3f cork = mine != null ? mineAt(mine, show) : cork(other, show);
                cork.y = Water.high(cork.x, cork.z, show, weather);
                float hangs = mine != null ? mine.hangs : line.hangs();
                Vector3f lure = new Vector3f(cork.x, cork.y - hangs, cork.z);
                if (mine != null) {
                    lure.add(mine.trails.x, 0f, mine.trails.z);
                }
                drawn.out(tip, cork, dips(other, show), mine != null ? mine.lure : line.lure(), lure, line.reels() ? 0.1f : 1f, show, weather, seconds);
            }
            case FAST -> {
                if (mouth != null) {
                    drawn.fast(tip, mouth, line.strain(), show, weather, seconds);
                }
            }
        }
    }

    private Vector3f mineAt(Tackle mine, double show) {
        // between its ticks as it goes
        return new Vector3f(mine.cork).fma((partial() - 1f) * 0.05f, mine.way);
    }

    /** How far the cork is under: a peck at a nibble, gone at a bite. */
    private float dips(Other other, double show) {
        double nibbled = (show - other.nibbled) / 20;
        double bit = show - other.bit;
        if (bit > 0 && bit < other.holds) {
            return 0.34f + 0.05f * (float) Math.sin(show * 0.8);
        }
        return nibbled > 0 && nibbled < 0.4 ? 0.10f * (float) Math.sin(Math.PI * nibbled / 0.4) : 0f;
    }

    Vector3f tip(int who) {
        return others[who] == null ? new Vector3f() : others[who].rod.tip;
    }

    /** Ticks since that line's cork went under, or a great number. */
    double sinceBite(int who, double show) {
        return others[who] == null ? 1e9 : show - others[who].bit;
    }

    int holds(int who) {
        return others[who] == null ? 0 : others[who].holds;
    }

    @Nullable
    FishLook fish(int number) {
        return number < 0 || number >= fish.length ? null : fish[number];
    }

    private static void show(ESObject object, boolean shown) {
        if (object.isVisible() != shown) {
            object.setVisible(shown);
        }
    }

    /** Tells the shaders how it stands. */
    private void write(double show, boolean within) {
        Vector3f zero = new Vector3f(0f, 0f, 0f);
        var at = place.level(zero);
        float turned = (float) (2 * Math.atan2(place.turned().y, place.turned().w));
        board.set(SeaLook.Board.WHERE, (float) at.x, (float) at.y, (float) at.z, turned);
        board.set(SeaLook.Board.NOW, within ? 1f : 0f, dawn, weather, flash);
        double seconds = Water.seconds(show);
        Report.Old now = old.now();
        board.set(SeaLook.Board.TIME, (float) (seconds % 3600), Math.clamp((weather - 0.2f) * 5f, 0f, 1f), chart().step(Voyage.Ware.LAMP), now != null ? 1f : 0f);
        float partial = partial();
        for (int i = 0; i < 2; i++) {
            BoatLook boat = boats[i];
            board.set(SeaLook.Board.BOAT.row() + i, boat.at(partial).x, boat.at(partial).z, boat.yaw(partial), boat.isKnown() && chart().planks().get(i) > 0 ? 1f : 0f);
            board.set(SeaLook.Board.BOAT_LIES.row() + i, boat.at(partial).y, boat.pitch(partial), boat.roll(partial), boat.now.speed());
        }
        for (int i = 0; i < others.length; i++) {
            Report.Line line = line(i, show);
            boolean floats = line != null && line.state() == Tackle.State.SWIMS;
            board.set(SeaLook.Board.CORK.row() + i, floats ? line.cork().x : 0f, floats ? line.cork().z : -99f,
                    floats ? (float) ((show - others[i].plopped) / 20) : 99f, line == null ? 0f : line.strain());
        }
        Vector3f lamp = now != null && old.isShown() ? old.lamp() : new Vector3f(0f, -99f, 0f);
        board.set(SeaLook.Board.LAMP, lamp, now == null ? 0f : now.phase() == OldOne.Phase.AIMS ? 2.5f : 1f);
        // its light goes round, as a lighthouse's does; at whom it aims, on them it stays
        float round = now != null && now.phase() == OldOne.Phase.AIMS ? old.yaw : (float) (seconds % 3600) * ROUND;
        board.set(SeaLook.Board.BEAM, (float) Math.sin(round), (float) Math.cos(round), (float) Math.sin(struck), (float) Math.cos(struck));
        Vector3f eye = place.rules(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        boolean rains = within && weather > 0.2f && eye.y > Water.high(eye.x, eye.z, show, weather);
        show(rain, rains);
        if (rains) {
            rain.transform().localPosition(eye);
        }
        show(beam, now != null && old.isShown());
        beam.transform().localPosition(lamp);
        beam.transform().localRotation(new Quaternionf().rotateY(round));
        board.set(SeaLook.Board.OLD, old.at, now == null ? 0f : old.speed);
        int row = SeaLook.Board.WAVE.row();
        for (Water.Wave wave : Water.WAVES) {
            board.set(row++, wave.kx(), wave.kz(), wave.high(weather), wave.phase(seconds));
        }
        board.write();
    }

    // ---- for who measures

    /** Where the boat's own axes are in this frame: a place of the level as it lies on the boat, blocks. */
    public Vector3f onBoat(int boat, Vec3 level, float partial) {
        var at = place.level(boats[boat].at(partial));
        Quaternionf lies = place.facing(boats[boat].yaw(partial), boats[boat].pitch(partial), boats[boat].roll(partial));
        return lies.conjugate().transform(level.subtract(at).toVector3f());
    }

    /** Where that boat is, in the rules' places, and which way it looks. */
    public Vector3f boat(int boat, float partial) {
        return boats[boat].at(partial);
    }

    public float boatYaw(int boat, float partial) {
        return boats[boat].yaw(partial);
    }

    /** The voyage's tick that is drawn. */
    public double shown(float partial) {
        return show(partial);
    }

    /** Draws no fish, to see what they cost. */
    public void hideFish(boolean hides) {
        hidesFish = hides;
    }

    /** News, fish told. */
    public long[] heard() {
        return new long[] {told, heardFish};
    }

    @Override
    public void close() {
        ALL.remove(this);
        for (BoatLook boat : boats) {
            boat.close();
        }
        for (FishLook one : fish) {
            if (one != null) {
                one.close();
            }
        }
        for (Other other : others) {
            if (other != null) {
                other.close();
            }
        }
        leapEye.close();
        air.close();
        old.close();
        sounds.end();
        effects.close();
        board.gone();
    }
}
