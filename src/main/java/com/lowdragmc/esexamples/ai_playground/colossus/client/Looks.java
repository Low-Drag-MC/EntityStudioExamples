package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.Shown;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Field;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What there is to see and hear of the giant besides its body: worked out every tick from what it does. */
final class Looks implements Shown {

    /** A cue at a moment of a clip: one the body's table names, or so many seconds in; at a bone or where it strikes. */
    private record Moment(String clip, @Nullable String named, float seconds, Cue cue, @Nullable String bone) {}

    private static Moment at(String clip, String named, Cue cue, @Nullable String bone) {
        return new Moment(clip, named, 0f, cue, bone);
    }

    private static Moment at(String clip, float seconds, Cue cue, String bone) {
        return new Moment(clip, null, seconds, cue, bone);
    }

    private static final List<Moment> MOMENTS = List.of(
            at("walk", "step_left", Cue.STEP, "foot.L"),
            at("walk", "step_right", Cue.STEP, "foot.R"),
            at("turn_left", "step_left", Cue.STEP, "foot.L"),
            at("turn_left", "step_right", Cue.STEP, "foot.R"),
            at("turn_right", "step_left", Cue.STEP, "foot.L"),
            at("turn_right", "step_right", Cue.STEP, "foot.R"),
            at("stomp", 0.2f, Cue.HEAVE, "foot.R"),
            at("stomp", "hit", Cue.STOMP, null),
            at("slam", 0.2f, Cue.HEAVE, "hand.R"),
            at("slam", "hit", Cue.SLAM, null),
            at("slam_up", 0.2f, Cue.PULL_FREE, "hand.R"),
            at("sweep", 0.3f, Cue.HEAVE, "hand.R"),
            at("sweep", "from", Cue.SWEEP, "hand.R"),
            at("swat", 0.2f, Cue.HEAVE, "hand.L"),
            at("swat", "hit", Cue.SWAT, null),
            at("throw", "pick", Cue.ROCK_PICK, null),
            at("throw", "release", Cue.ROCK_THROW, null),
            at("shake", 0.05f, Cue.SHAKE, "chest"),
            at("shake_head", 0.05f, Cue.SHAKE, "head"),
            at("wake", 0f, Cue.WAKE, "chest"),
            at("wake", 3.6f, Cue.ROAR, "head"),
            at("kneel", 0.1f, Cue.GROAN, "head"),
            at("kneel", "hit", Cue.KNEE, null),
            at("hurt", 0.05f, Cue.GROAN, "head"),
            at("fall", 0.1f, Cue.ROAR, "head"),
            at("fall", 0.7f, Cue.FALL, "chest"),
            at("fall", "knees", Cue.KNEE, "shin.L"),
            at("fall", "hit", Cue.LIES_DOWN, "chest"),
            at("fall", 4.4f, Cue.BLOOM, "chest"));

    private static final Set<Cue> ON_THE_GROUND =
            EnumSet.of(Cue.STEP, Cue.STOMP, Cue.SLAM, Cue.PULL_FREE, Cue.ROCK_PICK, Cue.KNEE, Cue.LIES_DOWN, Cue.BLOOM);

    /** Ticks between two breaths while it is up. */
    private static final int BREATHES = 130;

    /** One of the arena's shapes that comes and goes. It is put in place a tick before it shows, or it would fly there. */
    private static final class Shape {
        private final ESObject object;
        private boolean placed;

        Shape(ESObject object) {
            this.object = object;
        }

        void show(@Nullable Vector3f at, float wide, float high) {
            if (at != null) {
                object.transform().localPosition(at);
                object.transform().localScale(wide, high, wide);
            }
            object.setEnabled(at != null && placed);
            placed = at != null;
        }
    }

    private final ArenaComponent arena;
    private final Valley valley;
    private final List<ClimberMovement> people = new ArrayList<>();
    private final Shape shadow;
    private final Shape ring;
    private final Shape boulder;
    private final Map<Player, Figure> figures = new HashMap<>();
    private final ESObject horizon;
    private final Sounds sounds;
    /** Behind an arm that sweeps, and a boulder that flies; and what is always in the valley's air. */
    private final Going sweeps;

    private final Going flies;
    private final Going day;
    private final Going night;
    private final Going petals;
    /** Where the cherry tree is once it lies. */
    private final Vector3f tree = new Vector3f();
    private final float[] left;
    private int last = Integer.MIN_VALUE;

    Looks(ArenaComponent arena) {
        this.arena = arena;
        valley = new Valley(arena);
        shadow = shape(Parts.SHADOW);
        ring = shape(Parts.RING);
        boulder = shape(Parts.BOULDER);
        horizon = arena.owner().findByName(Parts.HORIZON);
        sounds = new Sounds(arena);
        ESObject root = arena.owner();
        sweeps = new Going(root.findByName("hand.R"), "sweep_trail", new Vector3f());
        flies = new Going(root.findByName(Parts.BOULDER), "rock_trail", new Vector3f());
        day = new Going(root, "air", new Vector3f());
        night = new Going(root, "fireflies", new Vector3f());
        petals = new Going(root, "petals", tree);
        left = new float[arena.health().count()];
    }

    private Shape shape(String name) {
        return new Shape(arena.owner().findByName(name));
    }

    private Level level() {
        return arena.hostEntity().level();
    }

    void play(Cue cue, Vector3f at) {
        Vec3 origin = arena.origin();
        cue.play(arena.owner().tree(), level(), origin.add(at.x, at.y, at.z));
    }

    /** A sword has met a seal: what flies off it flies away from the giant. */
    void struck(Field.Mark mark, Cue cue) {
        Frame frame = arena.frame(arena.clock());
        Vector3f at = frame.toArena(mark.bone(), mark.at(), new Vector3f());
        Vector3f out = frame.turn[mark.bone()].transform(new Vector3f(mark.out()));
        cue.play(arena.owner().tree(), level(), arena.origin().add(at.x, at.y, at.z), out);
        at.fma(0.7f, out);
        switch (cue) {
            case PLUNGE -> valley.flash(at, false, 9f, 16f, 0.35f);
            case SEAL_BREAKS -> valley.flash(at, true, 18f, 34f, 1.2f);
            default -> {}
        }
    }

    @Override
    public void tick() {
        int now = arena.clock();
        if (now - last > 10 || now < last - 10) {
            last = now;
        }
        while (last < now) {
            moments(++last);
            breathes(last);
        }
        shapes(now);
        seals(now);
        airs(now);
        figures.entrySet().removeIf(each -> {
            ClimberMovement mover = ColossusClient.mover(each.getKey());
            boolean gone = each.getKey().isRemoved() || mover == null || mover.arena() != arena;
            if (gone) {
                each.getValue().rest();
            }
            return gone;
        });
        people.clear();
        for (Player player : level().players()) {
            ClimberMovement mover = ColossusClient.mover(player);
            if (mover != null && mover.arena() == arena) {
                Figure figure = figures.get(player);
                if (figure == null || figure.kit() != mover.owner().getComponent(KitComponent.class)) {
                    if (figure != null) {
                        figure.rest();
                    }
                    figure = new Figure(this, arena, player, mover);
                    figures.put(player, figure);
                    valley.show(mover.owner().root());
                }
                figure.tick(mover);
                people.add(mover);
            }
        }
        LocalPlayer me = Minecraft.getInstance().player;
        ClimberMovement mine = me == null ? null : ColossusClient.mover(me);
        sounds.tick(mine != null && mine.arena() == arena ? mine : null);
    }

    /** Asleep it breathes with its chest, else now and then. */
    private void breathes(int tick) {
        Act act = arena.timeline().at(tick);
        int into = tick - act.start() + act.from();
        boolean now = switch (act.clip()) {
            case "sleep" -> into % arena.model().body().clip("sleep").ticks() == 0;
            case "idle", "walk", "kneeling" -> tick % BREATHES == 0;
            default -> false;
        };
        if (now) {
            play(Cue.BREATH, new Vector3f(arena.frame(tick).at[arena.model().rig().indexOf("head")]));
        }
    }

    @Override
    public void frame(float seconds) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(arena.origin());
        horizon.setEnabled(
                eye.horizontalDistance() < ValleyLook.SEEN_WITHIN && eye.y > -3 && eye.y < ValleyLook.SEEN_BELOW);
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        Vector3f rock = rock(arena.clock());
        Vector3f was = rock == null ? null : rock(arena.clock() - 1);
        people.removeIf(mover -> mover.hostEntity() == null || mover.hostEntity().isRemoved());
        valley.frame(seconds, partial, people, was == null ? rock : was.lerp(rock, partial));
    }

    @Override
    public void close() {
        sounds.end();
        figures.values().forEach(Figure::rest);
        figures.clear();
        List.of(sweeps, flies, day, night, petals).forEach(each -> each.run(false));
        valley.gone();
    }

    /** Where the boulder is that the giant holds or has thrown, null when there is none. */
    @Nullable
    private Vector3f rock(int now) {
        List<Act> acts = arena.timeline().acts();
        for (int i = acts.size() - 1; i >= 0; i--) {
            Act act = acts.get(i);
            if (!act.clip().equals("throw") || act.start() > now) {
                continue;
            }
            Body.Clip clip = arena.model().body().clip("throw");
            int into = now - act.start() + act.from();
            if (arena.timeline().at(now) == act && into >= clip.tick("pick") && into <= clip.tick("release")) {
                return arena.blows().striker("throw", now);
            }
            Blows.Flight flight = arena.blows().flight(i);
            if (flight != null && now > flight.start() && now <= flight.end()) {
                return flight.at(now);
            }
        }
        return null;
    }

    private void moments(int tick) {
        List<Act> acts = arena.timeline().acts();
        Blows blows = arena.blows();
        for (int i = 0; i < acts.size(); i++) {
            Act act = acts.get(i);
            Body.Clip clip = arena.model().body().clip(act.clip());
            for (Moment moment : MOMENTS) {
                if (!moment.clip.equals(act.clip())) {
                    continue;
                }
                float seconds = moment.named == null ? moment.seconds : clip.moment(moment.named);
                if (blows.tickOf(i, seconds) == tick) {
                    Vector3f at = moment.bone == null
                            ? blows.striker(act.clip(), tick)
                            : new Vector3f(arena.frame(tick).at[arena.model().rig().indexOf(moment.bone)]);
                    if (ON_THE_GROUND.contains(moment.cue)) {
                        at.y = 0f;
                    }
                    play(moment.cue, at);
                }
            }
            Blows.Flight flight = blows.flight(i);
            if (flight != null && flight.end() == tick) {
                play(Cue.ROCK_LAND, flight.at(tick));
            }
        }
    }

    private void shapes(int now) {
        List<Act> acts = arena.timeline().acts();
        Blows blows = arena.blows();
        Vector3f falls = null;
        float wide = 0f;
        Vector3f waves = null;
        float out = 0f;
        for (int i = 0; i < acts.size(); i++) {
            Act act = acts.get(i);
            Body.Clip clip = arena.model().body().clip(act.clip());
            if (act.start() > now) {
                break;
            }
            boolean on = arena.timeline().at(now) == act;
            int into = now - act.start() + act.from();
            switch (act.clip()) {
                case "slam", "stomp" -> {
                    int hit = clip.tick("hit");
                    int lands = act.start() - act.from() + hit;
                    if (on && into > 6 && into <= hit) {
                        falls = blows.striker(act.clip(), lands);
                        float radius = act.clip().equals("slam") ? Blows.SLAM : Blows.CRUSH;
                        wide = 2 * radius * (0.35f + 0.65f * into / hit);
                    }
                    float ran = Blows.ring(lands, now);
                    if (act.clip().equals("stomp") && blows.tickOf(i, clip.moment("hit")) == lands && now > lands && ran < Blows.RING_TO) {
                        waves = blows.striker(act.clip(), lands);
                        out = ran;
                    }
                }
                case "throw" -> {
                    Blows.Flight flight = blows.flight(i);
                    if (flight != null && now > flight.start() && now <= flight.end()) {
                        falls = new Vector3f(flight.to());
                        wide = 2 * Blows.BOULDER * (0.3f + 0.7f * (now - flight.start()) / Blows.BOULDER_TICKS);
                    }
                }
                default -> {}
            }
        }
        shadow.show(falls == null ? null : falls.setComponent(1, 0.07f), wide, 1f);
        ring.show(waves == null ? null : waves.setComponent(1, 0.02f), 2 * out, 2.4f * (1f - 0.6f * out / Blows.RING_TO));
        boulder.show(rock(now), 2 * Blows.BOULDER_SIZE, 2 * Blows.BOULDER_SIZE);
    }

    private void airs(int now) {
        Act act = arena.timeline().at(now);
        float into = (now - act.start() + act.from()) / 20f;
        Body.Clip clip = arena.model().body().clip(act.clip());
        sweeps.run(act.clip().equals("sweep") && into > clip.moment("from") - 0.2f && into < clip.moment("to"));
        boolean flying = false;
        for (int i = 0; i < arena.timeline().acts().size(); i++) {
            Blows.Flight flight = arena.blows().flight(i);
            flying |= flight != null && now > flight.start() + 1 && now <= flight.end();
        }
        flies.run(flying);
        boolean inside = horizon.isEnabled();
        boolean light = level().getSkyDarken() < 5;
        day.run(inside && light);
        night.run(inside && !light);
        if (act.clip().equals("dead")) {
            Rig rig = arena.model().rig();
            int shoulder = rig.indexOf("shoulder.L");
            arena.frame(now).toArena(shoulder, rig.into(shoulder, new Vector3f(-5.6f, 25f, 0.4f)), tree);
        }
        petals.run(inside && act.clip().equals("dead"));
    }

    private void seals(int now) {
        Seals seals = arena.health();
        for (int i = 0; i < seals.count(); i++) {
            float is = seals.left(i);
            if (is <= 0f && left[i] > 0f) {
                struck(arena.seals().get(i), Cue.SEAL_BREAKS);
                if (arena.isWon()) {
                    play(Cue.WON, arena.frame(now).at[arena.model().rig().indexOf("head")]);
                }
            }
            left[i] = is;
            ESObject seal = arena.owner().findByName(Parts.SEAL + arena.seals().get(i).name());
            boolean open = seals.isOpen(i);
            seal.findByName(Parts.GLOW).setEnabled(open);
            seal.findByName(Parts.SHUT).setEnabled(!open && is > 0f);
            seal.findByName(Parts.BROKEN).setEnabled(is <= 0f);
            for (int crack = 0; seal.findByName(Parts.CRACK + crack) != null; crack++) {
                seal.findByName(Parts.CRACK + crack).setEnabled(is > 0f && Seals.WHOLE - is > 18f * crack + 2f);
            }
        }
    }
}
