package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.BandAct;
import com.lowdragmc.esexamples.ai_playground.band.BandSounds;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Loop;
import com.lowdragmc.esexamples.ai_playground.band.Monster.Move;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.StageLook;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Grade;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge;
import com.lowdragmc.esexamples.ai_playground.band.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song.Tone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A stage as this client shows it: the shell, the night about it, the band, the crowd, the lights, and what this player plays. */
public final class BandStage implements StageComponent.View {

    /** The stages that are shown here now. */
    static final List<BandStage> ALL = new ArrayList<>();

    /** For how long the instrument of a missed note is not heard, at most. */
    private static final float SILENT = 2.4f;
    /** How far off the music is as loud as before the stage, and how far off it is not heard any more. */
    private static final double LOUD = 16;
    private static final double HEARD = 40;
    /** How fast it goes when nothing is played. */
    private static final float IDLES = 96f;
    private static final float[] FOUNTAINS = {-3.4f, -1.7f, 1.7f, 3.4f};
    /** Who comes onto the stage after whom. */
    private static final List<Monster> COMING = List.of(Monster.BOOM, Monster.SNAP, Monster.JACK, Monster.CROAK);
    private static final float[] JETS = {-4.35f, 4.35f};

    private final StageComponent stage;
    private final Level level;
    private final Place place;
    private final Effects effects;
    private final Board board;
    private final PrefabInstance show;
    private final PrefabInstance dome;
    private final Map<Monster, Musician> band = new EnumMap<>(Monster.class);
    private final Crowd crowd;
    private final Strings strings;
    private final LightShow lights;
    private final BandCamera camera;
    private final RandomSource random = RandomSource.create();
    private final Tune noise = new Tune("crowd_loop", SoundSource.AMBIENT);

    private final ESObject lid;
    private final ESObject record;
    private final ESObject snail;
    private final ESObject sign;

    private Phase phase;
    private int showNumber;
    /** How far the shell is open, how far it is night, how far the crowd is here, and how far it is a show. */
    private float open;
    private float night;
    private float here;
    private float lit;
    private float turned;

    @Nullable
    private SongPlayer player;
    @Nullable
    private Run run;
    /** How this player did in the last song they played to its end, or null. */
    @Nullable
    private Run done;
    private int before;
    private boolean booed;
    private float idleBeat;
    private double last = -100;
    private float croak;
    private final float[] silent = new float[Part.values().length];
    private final float[] fumbled = new float[Part.values().length];
    private float strummed;
    private float stringsShown;
    private float phaseTime;
    private float thrown;
    private float mood = Mood.BEGINS;
    private int jets;
    private int times = 1;
    @Nullable
    private Preview preview;

    /** What one hears of a song before one has chosen it. */
    private record Preview(int song, Tune tune) {}

    /** What came of the last key, for the words over the strings. */
    record Said(Judge.Event event, double at) {}

    @Nullable
    private Said said;

    BandStage(StageComponent stage) {
        this.stage = stage;
        PrefabInstance tree = stage.owner().root().tree();
        level = stage.level();
        place = stage.place();
        effects = new Effects(tree, level);
        board = new Board(stage.hostEntity().getId());
        board.show(tree);
        show = LocalPrefabs.spawn(level, StageRoom.SHOW, place.origin(), new Quaternionf(place.turned()), null);
        board.show(show);
        dome = LocalPrefabs.spawn(level, StageRoom.NIGHT, place.origin(), new Quaternionf(place.turned()), null);
        board.show(dome);
        for (Monster monster : Monster.values()) {
            band.put(monster, new Musician(level, place, monster, board));
        }
        crowd = new Crowd(level, place, board, effects, show);
        strings = new Strings(level, place, board);
        lights = new LightShow(tree, show, place, board);
        camera = new BandCamera(level, place);
        lid = tree.root().findByName("lid");
        record = tree.root().findByName("record");
        snail = tree.root().findByName("snail");
        sign = tree.root().findByName("Sign");
        phase = stage.phase();
        showNumber = stage.showNumber();
        // it may have been going on before one came
        open = phase == Phase.CLOSED || phase == Phase.OPENING ? 0f : 1f;
        night = isShow(phase) && phase != Phase.OPENING ? 1f : 0f;
        here = open;
        lit = night;
        if (open > 0f) {
            band.values().forEach(Musician::stands);
        }
        phaseTime = stage.elapsed() / 20f;
        if (phase == Phase.OPENING || phase == Phase.PLAYING) {
            begins();
        }
        ALL.add(this);
    }

    private static boolean isShow(Phase phase) {
        return phase == Phase.OPENING || phase == Phase.PLAYING || phase == Phase.BOWS || phase == Phase.BOOED;
    }

    /** The stages shown here now. */
    public static List<BandStage> shown() {
        return List.copyOf(ALL);
    }

    /** Whether songs go by the level's time and not by their sound: for films, which are not drawn as fast as they are seen. */
    public static void films(boolean on) {
        SongPlayer.byLevel = on;
    }

    public StageComponent stage() {
        return stage;
    }

    Place place() {
        return place;
    }

    Effects effects() {
        return effects;
    }

    BandCamera camera() {
        return camera;
    }

    Musician musician(Monster who) {
        return band.get(who);
    }

    /** What this player plays now, or null. */
    @Nullable
    Run run() {
        return run;
    }

    /** What they played last, once it is over. */
    @Nullable
    Run done() {
        return done;
    }

    void forget() {
        done = null;
    }

    /** What this player's best was before they played it. */
    int before() {
        return before;
    }

    /** Whether what is {@link #done} ended in tomatoes. */
    boolean isBooed() {
        return booed;
    }

    /** Whether the stage is gone from here. */
    boolean isClosed() {
        return !ALL.contains(this);
    }

    /** Where a note of {@code lane} is struck. */
    Vec3 target(int lane) {
        return strings.target(lane);
    }

    @Nullable
    Said said() {
        return said;
    }

    float mood() {
        return mood;
    }

    @Nullable
    static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    /** This player among those who play, or null. */
    @Nullable
    Player me() {
        LocalPlayer self = self();
        Player me = self == null ? null : stage.player(self.getUUID());
        return me == null || me.hasLeft() ? null : me;
    }

    /** Asks the server for something. */
    void ask(BandAct.Action action, Integer... numbers) {
        // the stage may be gone before the screen that is open at it
        if (stage.hostEntity() != null && Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new BandAct(stage.hostEntity().getId(), action, List.of(numbers)));
        }
    }

    /** Where in the song it is, as this player hears it; below 0 before it begins, and far below when none is played. */
    public double time() {
        return player == null ? -100 : player.time() - Settings.late() / 1000.0;
    }

    private double now() {
        return player == null ? -100 : player.now() - Settings.late() / 1000.0;
    }

    float beat() {
        return player == null ? idleBeat : player.song().beatAt((float) time());
    }

    // ---- what this player does

    /** Asks the snail what there is to play. */
    public void talk() {
        StageScreen.open(this);
    }

    /** Asks for a show with this player in it. */
    public void start(int song, com.lowdragmc.esexamples.ai_playground.band.rules.Level level) {
        ask(BandAct.Action.START, song, level.ordinal());
    }

    public void join(com.lowdragmc.esexamples.ai_playground.band.rules.Level level) {
        ask(BandAct.Action.JOIN, level.ordinal());
    }

    public void press(int lane) {
        if (run != null) {
            run.press(lane, now());
        }
    }

    public void release(int lane) {
        if (run != null) {
            run.release(lane, now());
        }
    }

    public void croak() {
        if (run != null && phase == Phase.PLAYING && run.croak()) {
            ask(BandAct.Action.CROAK);
        }
    }

    /** Lets one hear a little of a song, or of none with -1. */
    void preview(int song) {
        int now = preview == null ? -1 : preview.song;
        if (now == song) {
            return;
        }
        if (preview != null) {
            preview.tune.end();
            preview = null;
        }
        if (song >= 0) {
            preview = new Preview(song, new Tune(BandSounds.preview(Songs.IDS.get(song)), SoundSource.RECORDS));
        }
    }

    // ---- every tick

    @Override
    public void tick() {
        boolean played = run != null;
        boolean another = stage.showNumber() != showNumber;
        if (another && isShow(phase)) {
            // how the last one ended was not seen
            becomes(Phase.OPEN);
        }
        if (another || stage.phase() != phase) {
            showNumber = stage.showNumber();
            becomes(stage.phase());
        }
        Player me = me();
        if (run == null && me != null && phase == Phase.OPENING && player != null) {
            run = new Run(player.song(), me.level(), this::came, numbers -> ask(BandAct.Action.REPORT, numbers.toArray(Integer[]::new)));
            done = null;
            before = stage.best(me.id(), stage.songNumber(), me.level());
            times = 1;
            StageScreen.open(this);
        }
        if (run != null) {
            if (me == null) {
                run = null;
            } else if (phase == Phase.PLAYING) {
                run.tick();
            }
        }
        if (played && me == null && self() != null && !stage.reaches(self())) {
            // the server took them out of the show, and no other can be asked for from there
            StageScreen.close(this);
        }
        loud();
        if (preview != null) {
            preview.tune.loud(0.8f);
        }
        // the crowd makes some noise of its own
        float far = near();
        noise.loud(here * far * (isShow(phase) ? 0.16f + 0.30f * Math.max(0f, mood - 0.35f) : 0.08f));
        if (stage.phase() == Phase.BOOED) {
            boos();
        } else if (phase == Phase.BOWS) {
            cheers();
        }
        // for who comes by, not for who has chosen
        boolean asks = !StageScreen.isOpenAt(this) && (!isShow(phase) || stage.canJoin());
        if (sign.isVisible() != asks) {
            sign.setVisible(asks);
        }
    }

    /** How near this player is: 1 before the stage, 0 where nothing of it is heard. */
    private float near() {
        LocalPlayer self = self();
        if (self == null) {
            return 0f;
        }
        double far = self.position().distanceTo(place.origin());
        return (float) Math.clamp((HEARD - far) / (HEARD - LOUD), 0, 1);
    }

    private void loud() {
        if (player == null) {
            return;
        }
        float far = near();
        for (Part part : Part.values()) {
            int i = part.ordinal();
            silent[i] = Math.max(0f, silent[i] - 0.05f);
            player.loud(part, phase == Phase.BOOED ? 0f : silent[i] > 0f ? 0.06f * far : far);
        }
    }

    private void becomes(Phase to) {
        Phase from = phase;
        phase = to;
        phaseTime = 0f;
        switch (phase) {
            case OPENING -> {
                begins();
                if (from == Phase.CLOSED) {
                    effects.sound("curtain", place.world(new Vector3f(0f, 1.5f, 4f)), 1.4f, 1f);
                    effects.play("opening", place.world(StageRoom.at(0f, 6.4f, 1.1f)));
                }
                effects.tell("ui_start", 0.6f);
            }
            case PLAYING -> {
                if (from != Phase.OPENING) {
                    begins();
                }
                effects.sound("crowd_cheer", place.world(StageRoom.at(0f, -1f, 1f)), 0.8f);
            }
            case BOWS -> {
                ends();
                effects.sound("crowd_cheer", place.world(StageRoom.at(0f, -1f, 1f)), 1.4f, 1f);
                for (int i = 0; i < 2; i++) {
                    confetti(i);
                }
                band.values().forEach(each -> each.move(Move.BOW));
            }
            case BOOED -> {
                ends();
                effects.sound("crowd_boo", place.world(StageRoom.at(0f, -1f, 1f)), 1.4f, 1f);
                effects.tell("miss", 1f, 0.6f);
                band.values().forEach(each -> each.move(Move.FUMBLE));
                camera.shake(1f);
            }
            case OPEN -> {
                ends();
                stops();
                if (from == Phase.OPENING || from == Phase.PLAYING) {
                    camera.take(BandCamera.Shot.NONE, 1f);
                }
            }
            case CLOSED -> {
                stops();
                effects.sound("curtain", place.world(new Vector3f(0f, 1.5f, 4f)), 1.2f, 0.82f);
            }
        }
    }

    private void begins() {
        stops();
        preview(-1);
        player = new SongPlayer(stage.song());
        band.values().forEach(each -> each.plays(stage.song()));
        Arrays.fill(silent, 0f);
        Arrays.fill(fumbled, 0f);
        last = -100;
        said = null;
    }

    /** This player's song is over: what they did is kept to be looked at. */
    private void ends() {
        if (run != null) {
            if (phase != Phase.OPEN) {
                run.report();
                done = run;
                booed = phase == Phase.BOOED;
            }
            run = null;
        }
    }

    private void stops() {
        if (player != null) {
            idleBeat = player.song().beatAt((float) player.time());
            player.close();
            player = null;
        }
    }

    // ---- what comes of the keys

    private void came(Judge.Event event) {
        int lane = event.lane();
        said = new Said(event, time());
        Vec3 at = strings.target(lane);
        switch (event.what()) {
            case HIT -> {
                boolean perfect = event.grade() == Grade.PERFECT;
                Part part = run.notes.get(event.note()).part();
                silent[part.ordinal()] = 0f;
                strings.struck(lane, time(), perfect);
                effects.play((perfect ? "perfect" : "hit") + lane, at);
                effects.tell("hit" + (lane + 1), perfect ? 0.30f : 0.20f);
                int now = run.tally.times();
                if (now > times && !run.tally.isCroaking()) {
                    effects.tell("combo", 0.55f, 0.9f + 0.1f * now);
                }
                times = now;
            }
            case MISSED -> {
                Part part = run.notes.get(event.note()).part();
                silent[part.ordinal()] = SILENT;
                strings.missed(lane);
                effects.play("miss", at);
                times = 1;
                fumbles(part);
            }
            case KEPT -> {
                strings.struck(lane, time(), true);
                effects.play("held" + lane, at, 1.5f);
            }
            case DROPPED -> {
                effects.play("miss", at);
                times = 1;
            }
            case STRAY -> {
                if (event.note() < 0 && phase == Phase.PLAYING && run != null && run.level.stray > 0f) {
                    effects.tell("miss", 0.16f, 1.2f);
                }
            }
        }
    }

    private void fumbles(Part part) {
        int i = part.ordinal();
        if (part == Part.EXTRA || fumbled[i] > 0f) {
            return;
        }
        fumbled[i] = 1.6f;
        Musician who = band.get(Monster.of(part));
        effects.tell("miss", 0.35f);
        effects.play("fumble", who.over());
        if (!who.isMoving()) {
            who.move(Move.FUMBLE);
        }
    }

    // ---- every frame

    @Override
    public void frame(float seconds) {
        phaseTime += seconds;
        idleBeat += seconds * IDLES / 60f;
        if (player != null) {
            player.frame((level.getGameTime() + FrameTime.partialTicks() - stage.songAt()) / 20.0);
        }
        double time = time();
        float beat = beat();
        Song song = player != null && time >= 0 && time < player.song().length() ? player.song() : null;
        if (run != null && phase == Phase.PLAYING) {
            run.frame(time);
            for (int lane = 0; lane < Note.LANES; lane++) {
                if (run.judge.held(lane) >= 0 && Math.floor(beat * 4) != Math.floor(player.song().beatAt((float) last) * 4)) {
                    effects.play("held" + lane, strings.target(lane));
                }
            }
        }
        opens(seconds);
        mood += (stage.mood() - mood) * Math.min(1f, 5f * seconds);
        boolean croaks = stage.players().stream().anyMatch(each -> !each.hasLeft() && each.croaks() > level.getGameTime());
        if (croaks && croak < 0.02f && phase == Phase.PLAYING) {
            croaking();
        }
        croak = Math.clamp(croak + (croaks && phase == Phase.PLAYING ? seconds / 0.18f : -seconds / 0.8f), 0f, 1f);
        if (song != null && time > last && time - last < 1) {
            heard(song, (float) last, (float) time);
        }

        lights.frame(seconds, lit, night, beat, song, stage.songNumber(), (float) time, mood, croak);
        plays(seconds, song, (float) time, beat);
        float hops = song != null ? 1f : phase == Phase.BOWS ? 0.9f : phase == Phase.BOOED ? 0.35f : 0.12f;
        crowd.frame(seconds, beat, here, phase == Phase.BOWS ? 0.95f : phase == Phase.BOOED ? 0f : mood, hops, croak);

        boolean strung = run != null && (phase == Phase.PLAYING || phase == Phase.OPENING && time > -3.2);
        stringsShown = Math.clamp(stringsShown + (strung ? seconds : -seconds) / 0.8f, 0f, 1f);
        strings.frame(seconds, time, beat, stringsShown * stringsShown * (3f - 2f * stringsShown), run, board);
        shoots(seconds, song, (float) time);

        Vec3 origin = place.origin();
        board.set(StageLook.Board.WHERE, (float) origin.x, (float) origin.y, (float) origin.z, place.yaw());
        board.write();
        last = time;
    }

    private void opens(float seconds) {
        boolean opened = phase != Phase.CLOSED && (phase != Phase.OPENING || phaseTime > 0.9f || open > 0.5f);
        open = Math.clamp(open + (opened ? seconds / 3.0f : -seconds / 2.6f), 0f, 1f);
        // heavy at first, and it swings a little at the end
        float eased = open * open * (3f - 2f * open);
        float swings = open > 0.7f && open < 1f ? 0.035f * (float) Math.sin((open - 0.7f) / 0.3f * Math.PI * 2) : 0f;
        float beats = player != null && time() > 0 ? 0.35f * player.song().struck("kick", (float) time(), 0.2f) : 0f;
        lid.transform().localRotation(new Quaternionf().rotationX((float) Math.toRadians(StageRoom.OPENS * (eased + swings) + beats)));
        for (Musician each : band.values()) {
            // up from below, one after another, once the lid is over their heads
            float when = 0.50f + 0.09f * COMING.indexOf(each.who);
            if (each.stands(opened && open > when, seconds) && phase == Phase.OPENING) {
                each.move(Move.CHEER);
                effects.sound("hit" + (1 + COMING.indexOf(each.who)), each.world(0f, 0.5f, 0f), 0.8f, 0.8f);
            }
        }
        boolean dark = isShow(phase) && (phase != Phase.OPENING || phaseTime > 1.6f || night > 0.5f);
        night = Math.clamp(night + (dark ? seconds : -seconds) / 3.2f, 0f, 1f);
        dome.root().setVisible(night > 0f);
        lit = Math.clamp(lit + (isShow(phase) && (phase != Phase.OPENING || phaseTime > 2.6f || lit > 0.5f) ? seconds / 1.6f : -seconds / 2.4f), 0f, 1f);
        boolean listens = phase != Phase.CLOSED && (phase != Phase.OPENING || phaseTime > 1.2f || here > 0.5f);
        here = Math.clamp(here + (listens ? seconds : -seconds) / 3.4f, 0f, 1f);

        boolean spins = preview != null || phase == Phase.CLOSED || phase == Phase.OPEN;
        turned += spins ? seconds * 3.4f : 0f;
        record.transform().localRotation(new Quaternionf().rotationY(-turned));
        float breathes = 1f + 0.012f * (float) Math.sin(idleBeat * Math.PI) + (preview != null ? 0.02f * (float) Math.abs(Math.sin(idleBeat * Math.PI)) : 0f);
        snail.transform().localScale(2f - breathes, breathes, 2f - breathes);
        if (spins && Math.floor(idleBeat / 2) != Math.floor((idleBeat - seconds * IDLES / 60f) / 2)) {
            effects.play("tunes", place.world(StageRoom.HORN));
        }
    }

    private void croaking() {
        Musician croak = band.get(Monster.CROAK);
        effects.play("croak", croak.world(0f, 0.7f, -0.3f));
        effects.sound("spotlight", croak.world(0f, 0.7f, 0f), 1.2f, 0.7f);
        effects.sound("crowd_cheer", place.world(StageRoom.at(0f, -1f, 1f)), 1f, 1.1f);
        lights.flash(0x60FF60, 1.6f);
        camera.shake(1.2f);
        for (float x : FOUNTAINS) {
            effects.play("fountain", place.world(StageRoom.at(x, 0.95f + 0.05f * x * x, StageRoom.DECK + 0.1f)));
        }
    }

    // ---- the band

    private void plays(float seconds, @Nullable Song song, float time, float beat) {
        Song.Section part = song == null ? null : song.partAt(time);
        float energy = part == null ? 0f : part.energy();
        Loop loop = switch (phase) {
            case PLAYING -> song == null ? Loop.IDLE : croak > 0.4f || energy > 0.82f ? Loop.WILD : energy > 0.55f ? Loop.DRIVE : Loop.GROOVE;
            case BOOED -> Loop.SAD;
            default -> Loop.IDLE;
        };
        Part focus = part == null ? null : part.focus();
        Vector3f listeners = StageRoom.at(1.4f * (float) Math.sin(beat * 0.35), -5f, 1.6f);
        // they look at one another for the second half of every eight beats
        boolean turns = (beat / 8) % 1 > 0.55;
        for (Musician each : band.values()) {
            each.loop(loop);
            Vector3f at = listeners;
            Musician poor = null;
            for (Monster other : Monster.values()) {
                if (fumbled[other.part.ordinal()] > 0.5f && other != each.who) {
                    poor = band.get(other);
                }
            }
            if (poor != null) {
                at = new Vector3f(poor.who.at).add(0f, 1.7f, 0f);
            } else if (turns && focus != null && focus != Part.EXTRA && focus != each.who.part) {
                at = new Vector3f(Monster.of(focus).at).add(0f, 1.5f, 0f);
            }
            each.look(at);
            each.swell(croak);
            each.frame(seconds, time, beat, song != null && phase == Phase.PLAYING);
        }
        for (int i = 0; i < fumbled.length; i++) {
            fumbled[i] = Math.max(0f, fumbled[i] - seconds);
        }
    }

    // ---- what the song sets off

    private static boolean comes(float at, float from, float to) {
        return at > from && at <= to;
    }

    private void heard(Song song, float from, float to) {
        Song.Section part = song.partAt(to);
        for (Song.Section each : song.parts()) {
            if (comes(each.at(), from, to)) {
                begins(each);
            }
        }
        for (float crash : song.strokes().get("crash")) {
            if (comes(crash, from, to)) {
                Musician boom = band.get(Monster.BOOM);
                effects.play("crashed", boom.world(0.64f, 1.62f, -0.86f), 0.8f + 0.5f * part.energy());
                lights.flash(0xFFF4E0, 0.35f + 0.5f * part.energy());
                if (stage.songNumber() == 2 && part.energy() > 0.55f) {
                    lights.lightning();
                }
                if (part.energy() > 0.82f && strummed < -0.4f) {
                    jet();
                }
            }
        }
        strummed -= to - from;
        int chord = Song.last(song.tunes().get(Part.GUITAR), to);
        Tone tone = chord < 0 ? null : song.tunes().get(Part.GUITAR).get(chord);
        if (tone != null && comes(tone.at(), from, to) && strummed <= 0f && silent[Part.GUITAR.ordinal()] <= 0f
                && (tone.length() > 0.3f || part.focus() == Part.GUITAR)) {
            strummed = 0.45f;
            effects.play("strummed", band.get(Monster.JACK).world(0.10f, 1.35f, -0.55f));
        }
        int word = Song.last(song.tunes().get(Part.VOICE), to);
        Tone sung = word < 0 ? null : song.tunes().get(Part.VOICE).get(word);
        if (sung != null && comes(sung.at(), from, to) && sung.length() > 0.45f && silent[Part.VOICE.ordinal()] <= 0f) {
            effects.play("sung", band.get(Monster.CROAK).world(-0.1f, 1.0f, -0.55f));
        }
    }

    private void begins(Song.Section part) {
        if (part.energy() > 0.78f) {
            lights.flash(0xFFFFFF, 1.1f);
            for (float x : FOUNTAINS) {
                effects.play("fountain", place.world(StageRoom.at(x, 0.95f + 0.05f * x * x, StageRoom.DECK + 0.1f)));
            }
            effects.sound("crowd_cheer", place.world(StageRoom.at(0f, -1f, 1f)), 0.7f);
        }
        if (part.energy() >= 1f) {
            confetti(0);
            confetti(1);
        }
        if (part.name().equals("ending")) {
            firework();
        }
    }

    private void jet() {
        for (float x : JETS) {
            effects.play("jet", place.world(StageRoom.at(x, 2.3f, StageRoom.DECK)));
        }
        jets++;
    }

    private void confetti(int side) {
        float x = side == 0 ? -4.4f : 4.4f;
        Vector3f way = place.turned().transform(StageRoom.at(side == 0 ? 0.55f : -0.55f, -0.35f, 1f)).normalize();
        effects.play("confetti", place.world(StageRoom.at(x, 1.6f, 1.6f)), 1f, way);
    }

    private void firework() {
        Vector3f at = StageRoom.at(7f * (random.nextFloat() - 0.5f), 9.5f + 2.5f * random.nextFloat(), 8.2f + 2f * random.nextFloat());
        effects.play("firework" + random.nextInt(4), place.world(at));
        effects.sound("hit4", place.world(at), 1.2f, 0.45f + 0.15f * random.nextFloat());
    }

    /** They throw what they have at the band, and at who played with it. */
    private void boos() {
        thrown -= 0.05f;
        if (thrown > 0f || phaseTime > 4.4f) {
            return;
        }
        thrown = 0.13f + 0.12f * random.nextFloat();
        if (random.nextInt(3) == 0 && done != null) {
            // right into one's face
            Vector3f to = StageRoom.at(1.6f * (random.nextFloat() - 0.5f), -5.3f, 2.4f + 1.2f * random.nextFloat());
            crowd.tomato(to, at -> {
                effects.play("splat", place.world(at), 1.3f);
                effects.tell("miss", 0.5f, 0.7f);
                camera.shake(0.7f);
            });
        } else {
            Musician at = band.get(Monster.values()[random.nextInt(Monster.values().length)]);
            Vector3f to = place.local(at.world(0.5f * (random.nextFloat() - 0.5f), 0.8f + 0.9f * random.nextFloat(), -0.45f));
            crowd.tomato(to, on -> {
                effects.play("splat", place.world(on));
                effects.sound("miss", place.world(on), 0.4f, 0.75f);
            });
        }
    }

    private void cheers() {
        thrown -= 0.05f;
        if (thrown <= 0f && phaseTime > 0.6f && phaseTime < 7f) {
            thrown = 0.10f + 0.16f * random.nextFloat();
            Vector3f to = StageRoom.at(6f * (random.nextFloat() - 0.5f), 1.6f + 1.6f * random.nextFloat(), StageRoom.DECK + 0.05f);
            crowd.rose(to, at -> effects.play("roses", place.world(at)));
        }
        int ticks = Math.round(phaseTime * 20);
        if (ticks % 17 == 3 && ticks < 130) {
            firework();
        }
        if (ticks == 62) {
            band.values().forEach(each -> each.move(Move.CHEER));
        }
    }

    // ---- this player's eye

    private void shoots(float seconds, @Nullable Song song, float time) {
        boolean plays = run != null || done != null && (phase == Phase.BOWS || phase == Phase.BOOED);
        if (plays) {
            switch (phase) {
                case OPENING -> camera.take(BandCamera.Shot.OPENS, (stage.songAt() - (level.getGameTime() - Math.round(phaseTime * 20))) / 20f);
                case PLAYING, BOOED -> camera.take(BandCamera.Shot.PLAYS, 1f);
                case BOWS -> camera.take(BandCamera.Shot.BOWS, StageComponent.BOWS / 20f);
                default -> {}
            }
        } else if (StageScreen.choosesAt(this)) {
            camera.take(BandCamera.Shot.CHOOSES, 1f);
        } else if (!StageScreen.isOpenAt(this)) {
            camera.take(BandCamera.Shot.NONE, 1f);
        }
        float kick = song == null ? 0f : song.struck("kick", time, 0.18f);
        camera.frame(seconds, 0.35f * kick * lights.wild() + 2.6f * croak);
    }

    /** Whether {@code body} would stand in the picture's way: this player's own, and whoever else is among the strings. */
    boolean hides(LivingEntity body) {
        if (!camera.isSeen()) {
            return false;
        }
        Vector3f at = place.local(body.position());
        return body == self() || camera.shot() != BandCamera.Shot.NONE && Math.abs(at.x) < 1.9f && at.z < 1.4f && at.z > -9f;
    }

    /** Just before the picture is drawn. */
    void glows() {
        lights.glows(lit * near());
    }

    @Override
    public void close() {
        ALL.remove(this);
        preview(-1);
        stops();
        camera.drop();
        band.values().forEach(Musician::close);
        crowd.close();
        strings.close();
        LocalPrefabs.destroy(show);
        LocalPrefabs.destroy(dome);
        noise.end();
        board.gone();
    }
}
