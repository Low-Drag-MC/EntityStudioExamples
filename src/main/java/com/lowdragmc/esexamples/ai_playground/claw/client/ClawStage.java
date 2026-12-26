package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.runtime.light.LightComponent;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Action;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.client.Playback.CranePose;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade.Keys;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Cheer;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Clutch;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Moment;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** The arcade as this client shows it: the toys in the machine, the claw, the shelf, the sign, and this player at the levers. */
public final class ClawStage implements ClawComponent.View {

    /** The arcades that are shown here now. */
    static final List<ClawStage> ALL = new ArrayList<>();

    private static final Vector3f NONE = new Vector3f();
    private static final int ASKS_AGAIN = 40;

    private static final float MUSIC = 0.28f;
    private static final float CHEERING = 0.45f;
    private static final float NOISE = 0.5f;
    /** Within this the music is as loud as it is, and from there on it is less, to nothing. */
    private static final double NEAR = 6;
    private static final double FAR = 17;
    /** The fanfare has its own band. */
    private static final int FANFARE = 140;
    /** The ticks between two plays of what goes on and on. */
    private static final int LASTS = 13;

    /** What happens so often that it is only heard. */
    private static final Set<Moment> SOUND_ONLY = EnumSet.of(Moment.DROP, Moment.CLOSE, Moment.RELEASE);
    /** What is in a key of its own is always played in it: the music goes on under it. */
    private static final Set<Moment> TUNED = EnumSet.of(Moment.WON, Moment.DOUBLE, Moment.HAPPENING, Moment.PLACED, Moment.SOLD,
            Moment.SURPRISE, Moment.ANEW, Moment.BROKE, Moment.FULL);

    /** A sound that comes after a few ticks. */
    private static final class Later {
        final String name;
        final Vec3 at;
        final float pitch;
        int ticks;

        Later(String name, Vec3 at, float pitch, int ticks) {
            this.name = name;
            this.at = at;
            this.pitch = pitch;
            this.ticks = ticks;
        }
    }

    private final ClawComponent arcade;
    private final Level level;
    private final Place place;
    private final Effects effects;
    private final Lamps lamps;
    private final ClawCamera camera;
    private final Playback playback = new Playback();
    private final ClawBody claw;
    private final Map<Integer, ToyModel> toys = new HashMap<>();
    private final Shelf shelf;
    private final Hum motor;
    private final Hum music;
    /** The arcade's own noise: its lamps, a refrigerator, the rain. */
    private final Hum noise;
    /** The other music, for as long as Clutch is cheered on. */
    @Nullable
    private Hum cheering;
    /** The music is still for so long: something else is played. */
    private int still;
    private final List<Later> laters = new ArrayList<>();
    private Mood lastMood = Mood.SLEEPY;
    private int lastsAgain;
    @Nullable
    private final FxHandle air;
    private final Vector3f lastHead = new Vector3f();

    private final ESObject lever;
    private final ESObject button;
    private final ESObject flap;
    private final ESObject turntable;
    private final WorldUIComponent sign;
    private final LightComponent signLight;
    private final List<MeshRendererBase> buttonLight = new ArrayList<>();

    @Nullable
    private Driver driver;
    private int asked;
    /** What this player's hands do on the levers. */
    private float right;
    private float back;
    private boolean pressed;
    private int lastBeat = -1;
    private int clapped = -1;

    private float leverX;
    private float leverZ;
    private float buttonDown;
    private float flapOpen;
    private float flapSpeed;
    private float turned;
    private float time;
    /** How plainly one sees where the claw would come down. */
    private float marked;
    /** The last moments worth a word on the screen, and for how long they are still said. */
    private Moment said = Moment.ANEW;
    private int saidNumber;
    private int saidFor;

    public ClawStage(ClawComponent arcade) {
        this.arcade = arcade;
        level = arcade.level();
        place = arcade.place();
        effects = new Effects(arcade.owner().root().tree(), level);
        camera = new ClawCamera(level, place);
        lamps = new Lamps(place);
        lamps.show(arcade.owner().root());
        claw = new ClawBody(level, place, lamps);
        shelf = new Shelf(level, place, lamps);
        motor = new Hum("motor", SoundSource.BLOCKS, place.origin());
        music = new Hum("music", SoundSource.RECORDS, null);
        noise = new Hum("pot_loop", SoundSource.BLOCKS, null);
        air = effects.air();
        lever = named(ClawRoom.LEVER);
        button = named(ClawRoom.BUTTON);
        flap = named(ClawRoom.FLAP);
        turntable = named(ClawRoom.TURNTABLE);
        sign = named(ClawRoom.SIGN_WORDS).getComponent(WorldUIComponent.class);
        signLight = named(ClawRoom.SIGN_LIGHT).getComponent(LightComponent.class);
        button.getComponentsInChildren(MeshRendererBase.class, buttonLight);
        ALL.add(this);
    }

    private ESObject named(String name) {
        ESObject found = arcade.owner().root().findByName(name);
        if (found == null) {
            throw new IllegalStateException("the arcade has no " + name);
        }
        return found;
    }

    /** The arcades shown here, for tests. */
    public static List<ClawStage> shown() {
        return ALL;
    }

    /** How many prizes are shown here, for tests. */
    public static int prizes() {
        return PrizeStage.ALL.size();
    }

    public ClawComponent arcade() {
        return arcade;
    }

    Place place() {
        return place;
    }

    Effects effects() {
        return effects;
    }

    ClawCamera camera() {
        return camera;
    }

    Lamps lamps() {
        return lamps;
    }

    /** The toys in the machine as they are shown now, by their number. */
    public Map<Integer, ToyPose> toys() {
        Map<Integer, ToyPose> all = new HashMap<>();
        playback.toys().forEach(toy -> all.put(toy.id, toy.pose));
        return all;
    }

    /** Where the claw's carriage is shown now. */
    public Vector3f carriage() {
        return new Vector3f(playback.crane().rail);
    }

    /** Where the claw itself is shown now. */
    public Vector3f head() {
        return new Vector3f(playback.crane().head);
    }

    void ask(Action action) {
        ask(action, 0, 0f, 0f);
    }

    void ask(Action action, int number, float x, float z) {
        PacketDistributor.sendToServer(new ClawMessages.Act(arcade.hostEntity().getId(), action, number, x, z));
    }

    // ---- at the levers

    /** Whether this player has the levers. */
    public boolean isDriver() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && arcade.driver() == player.getId();
    }

    /** The phase this player sees. */
    public Phase phase() {
        return driver == null ? playback.crane().phase : driver.phase(playback.crane().phase);
    }

    /** Ticks this player has steered. */
    int steered() {
        return driver == null || !driver.isAhead() ? 0 : driver.ticks();
    }

    /** What the hands do until they do something else. */
    void hands(float right, float back) {
        this.right = right;
        this.back = back;
    }

    void press() {
        pressed = true;
    }

    void nudge(float x, float z) {
        ask(Action.NUDGE, 0, x, z);
    }

    /** How long it is until the next beat and since the last, in beats: -0.5 to 0.5; NaN when nobody has to cheer. */
    public float beside() {
        return arcade.cheers() < 0 ? Float.NaN : Cheer.beside(playback.time() - arcade.cheers()) * 20f / Cheer.BEAT;
    }

    /** Claps, now. */
    void clap() {
        if (arcade.cheers() < 0) {
            return;
        }
        float into = playback.time() - arcade.cheers();
        int beat = Cheer.beatAt(into);
        if (beat != clapped) {
            clapped = beat;
            ask(Action.CLAP, beat, Cheer.beside(into), 0f);
        }
    }

    Moment said() {
        return said;
    }

    int saidNumber() {
        return saidNumber;
    }

    boolean isSaid() {
        return saidFor > 0;
    }

    // ---- what comes and goes

    @Override
    public void moves(byte[] bytes) {
        playback.take(Frame.read(bytes), Util.getMillis() / 1000.0);
    }

    @Override
    public void tick() {
        if (!playback.isStarted()) {
            if (asked-- <= 0) {
                asked = ASKS_AGAIN;
                ask(Action.WATCH);
            }
            return;
        }
        saidFor = Math.max(0, saidFor - 1);
        if (isDriver()) {
            if (driver == null) {
                driver = new Driver();
                pressed = false;
            }
            boolean may = arcade.round().state() == Round.State.PLAYING && arcade.round().coins() > 0;
            Keys keys = driver.tick(right, back, pressed, may, playback);
            pressed = false;
            // hands that rest at a machine that waits are not worth a message
            if (keys.pressed() || driver.isAhead() || playback.latest().phase != Phase.IDLE) {
                PacketDistributor.sendToServer(ClawMessages.Steer.of(arcade.hostEntity().getId(), keys));
            }
        } else {
            leaveLevers();
        }
        shelf.tick(arcade.round());
        beats();
        says();
        voices();
        lasts();
        hums();
    }

    /** The motors as fast as the claw goes, and the music, which the cheering is to be heard over. */
    private void hums() {
        Vector3f head = playback.crane().head;
        float speed = playback.crane().phase == Phase.IDLE ? 0f : Math.min(1f, head.distance(lastHead) * 20f);
        lastHead.set(head);
        motor.moves(place.world(new Vector3f(head).add(ClawRoom.HEAP)));
        motor.is(0.35f * speed, 0.7f + 0.5f * speed);
        still = Math.max(0, still - 1);
        float near = near();
        boolean cheers = arcade.cheers() >= 0;
        music.is(cheers || still > 0 ? 0f : MUSIC * near, 1f);
        noise.is(NOISE * near, 1f);
        if (cheering != null) {
            if (cheers) {
                cheering.is(CHEERING * near, 1f);
            } else {
                cheering.fades();
                cheering = null;
            }
        }
    }

    /** How much of what comes from all sides is heard where this player is. */
    private float near() {
        double far = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(place.origin());
        return (float) Math.clamp((FAR - far) / (FAR - NEAR), 0, 1);
    }

    /** What comes a little after something else, and Clutch's own voice. */
    private void voices() {
        Mood mood = arcade.mood();
        if (mood != lastMood) {
            Vec3 at = place.world(new Vector3f(claw.at()).add(ClawRoom.HEAP));
            switch (mood) {
                case CURIOUS -> {
                    if (lastMood == Mood.SLEEPY) {
                        later("look", at, 0);
                    }
                }
                case PROUD -> {
                    later("proud", at, 28);
                    effects.play("loves", at);
                }
                case SULKING -> {
                    later("sulk", at, 30);
                    effects.play("sulks", at);
                }
                default -> {
                }
            }
            lastMood = mood;
        }
        for (Later each : List.copyOf(laters)) {
            if (each.ticks-- <= 0) {
                laters.remove(each);
                effects.sound(each.name, each.at, 0.8f, each.pitch);
            }
        }
    }

    private void later(String name, Vec3 at, int ticks) {
        laters.add(new Later(name, at, 1f, ticks));
    }

    private void leaveLevers() {
        if (driver != null) {
            driver.close();
            driver = null;
        }
    }

    /** What there is to see of what is different for a try, again and again. */
    private void lasts() {
        String name = switch (arcade.happening()) {
            case SLIPPERY -> "wet";
            case MAGNET -> "pulls";
            case CAPSULE -> "golden";
            default -> null;
        };
        if (name == null || --lastsAgain > 0) {
            return;
        }
        lastsAgain = LASTS;
        Vector3f at = switch (arcade.happening()) {
            case SLIPPERY -> new Vector3f(0f, 0.25f, 0f);
            case MAGNET -> new Vector3f(claw.at()).add(0f, -0.22f, 0f);
            default -> playback.toys().stream().filter(toy -> toy.pose.kind.special()).findFirst().map(toy -> new Vector3f(toy.pose.trunk)).orElse(null);
        };
        if (at != null) {
            effects.play(name, place.world(at.add(ClawRoom.HEAP)));
        }
    }

    /** The beat, when its time is shown. */
    private void beats() {
        if (arcade.cheers() < 0) {
            lastBeat = -1;
            clapped = -1;
            return;
        }
        int beat = (int) Math.floor((playback.time() - arcade.cheers()) / Cheer.BEAT);
        if (beat > lastBeat && beat >= 0) {
            lastBeat = beat;
            if (cheering == null) {
                cheering = new Hum("music_big_loop", SoundSource.RECORDS, null).starts(CHEERING * near());
            }
            sound("beat", ClawRoom.HEAP.x(), 1.2f, 1f + 0.5f * arcade.spirit());
        }
    }

    private void sound(String name, float x, float y, float pitch) {
        effects.sound(name, place.world(new Vector3f(x, y, 0.5f)), 0.8f, pitch);
    }

    // ---- every frame

    @Override
    public void frame(float seconds) {
        camera.frame(seconds);
        if (!playback.isStarted()) {
            return;
        }
        time += seconds;
        playback.show(Util.getMillis() / 1000.0);
        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        CranePose crane = playback.crane();
        Vector3f aside = driver == null ? NONE : driver.frame(crane, partialTicks, seconds);
        showToys(aside);
        claw.feels(arcade.mood());
        boolean marks = crane.phase == Phase.STEER || crane.phase == Phase.LOWER;
        marked += ((marks ? 1f : 0f) - marked) * (1f - (float) Math.exp(-10f * seconds));
        claw.frame(crane, looksAt(partialTicks), marked > 0.02f ? lamps.highest(crane.head.x, crane.head.z) : -1f, seconds);
        lamps.frame(scene(crane.phase), arcade.happening(), arcade.round().standing() / 8f, crane.head, marked, seconds);
        camera.follow(crane.head);
        for (Playback.Note note = playback.takeNote(); note != null; note = playback.takeNote()) {
            happens(note.what().moment(), note.what().number());
        }
        moves(crane, seconds);
        shelf.frame(partialTicks);
    }

    /** What the lamps make of what is going on. */
    private Lamps.Scene scene(Phase phase) {
        return switch (arcade.round().state()) {
            case WON -> Lamps.Scene.WON;
            case BROKE -> Lamps.Scene.BROKE;
            case PLAYING -> arcade.tilt() > 0.65f || phase == Phase.SULK ? Lamps.Scene.TILTED
                    : arcade.cheers() >= 0 ? Lamps.Scene.CHEERS
                    : phase == Phase.IDLE ? Lamps.Scene.IDLE : Lamps.Scene.PLAYS;
        };
    }

    private void showToys(Vector3f aside) {
        boolean stirs = false;
        Vec3 zero = place.world(new Vector3f(ClawRoom.HEAP));
        for (Playback.Toy gone : playback.takeGone()) {
            ToyModel model = toys.remove(gone.id);
            if (model != null) {
                model.remove();
            }
        }
        toys.keySet().removeIf(id -> {
            if (playback.toy(id) == null) {
                toys.get(id).remove();
                return true;
            }
            return false;
        });
        for (Playback.Toy toy : playback.toys()) {
            ToyModel model = toys.get(toy.id);
            if (model == null) {
                model = new ToyModel(level, toy.pose.kind);
                model.lit(lamps);
                toys.put(toy.id, model);
                toy.moved = true;
            }
            boolean led = toy.held && aside.lengthSquared() > 1e-9f;
            if (toy.moved || led) {
                model.show(toy.pose, zero, place.turned(), led ? aside : NONE);
                stirs = true;
            }
        }
        if (stirs) {
            lamps.heaped(playback.toys());
        }
    }

    private Vector3f looksAt(float partialTicks) {
        int at = arcade.lookAt();
        if (at == Clutch.AWAY) {
            return new Vector3f(claw.at()).add(-1.2f, -1f, 0.7f);
        }
        if (at >= Clutch.FIRST_TOY && playback.toy(at) != null) {
            return playback.toy(at).pose.trunk;
        }
        Vec3 middle = place.origin();
        Player player = level.getEntity(arcade.driver()) instanceof Player who ? who
                : level.getNearestPlayer(middle.x, middle.y, middle.z, 16, false);
        Vector3f eye = player == null ? new Vector3f(0f, 1.6f, 3f) : place.local(player.getEyePosition(partialTicks));
        return eye.sub(ClawRoom.HEAP);
    }

    private void moves(CranePose crane, float seconds) {
        float part = 1f - (float) Math.exp(-16f * seconds);
        boolean mine = isDriver();
        // others see the levers move as the claw does
        leverX += ((mine ? right : 0f) - leverX) * part;
        leverZ += ((mine ? back : 0f) - leverZ) * part;
        lever.transform().localRotation(new Quaternionf().rotationXYZ(leverZ * 0.4f, 0f, -leverX * 0.4f));
        buttonDown += ((crane.phase == Phase.LOWER ? 1f : 0f) - buttonDown) * part;
        button.transform().localPosition(ClawRoom.BUTTON_AT.x(), ClawRoom.BUTTON_AT.y() - 0.018f * buttonDown, ClawRoom.BUTTON_AT.z());
        // it asks to be pressed when it is time to
        boolean asks = arcade.round().state() != Round.State.PLAYING || crane.phase == Phase.IDLE && arcade.round().coins() > 0;
        float lit = crane.phase == Phase.STEER ? 1.6f : asks ? 0.5f + 0.9f * (0.5f + 0.5f * (float) Math.sin(time * 5f)) : 0.25f;
        buttonLight.forEach(mesh -> mesh.setCustomPrimitiveDataVector4(ClawLook.DYE_AT, new Vector4f(1f, 1f, 1f, lit)));
        // the flap swings shut by itself
        flapSpeed += (-60f * flapOpen - 5f * flapSpeed) * Math.min(seconds, 0.05f);
        flapOpen = Math.max(0f, flapOpen + flapSpeed * Math.min(seconds, 0.05f));
        flap.transform().localRotation(new Quaternionf().rotationX(-flapOpen));
        if (arcade.happening() == Happening.TURNTABLE) {
            turned += 0.3f * seconds;
            turntable.transform().localRotation(new Quaternionf().rotationY(turned));
        }
        signLight.color = lamps.word();
        signLight.intensity = 1.8f * lamps.wordBright();
    }

    // ---- what happens

    /** Shows and sounds what happened. */
    public void happens(Moment moment, int number) {
        Vec3 at = place.world(new Vector3f(claw.at()).add(ClawRoom.HEAP));
        Vec3 chute = place.world(new Vector3f(ClawRoom.CHUTE).add(0f, 0.1f, 0.22f));
        Vec3 where = switch (moment) {
            case WON, DOUBLE, PAID, SURPRISE, SLURP -> chute;
            case COIN -> place.world(new Vector3f(ClawRoom.BUTTON_AT).add(0.2f, 0.05f, 0f));
            case PLACED -> place.world(new Vector3f(ClawRoom.shelf(ToyTable.kind(number))).add(0f, 0.25f, 0.2f));
            case FULL -> place.world(new Vector3f(ClawRoom.SHELF).add(0f, 0f, 0.8f));
            case SOLD -> place.world(new Vector3f(ClawRoom.CHANGER));
            case HAPPENING, BIG, BROKE, ANEW -> place.world(new Vector3f(ClawRoom.SIGN_AT).add(0f, 0f, 0.25f));
            default -> at;
        };
        boolean quiet = moment == Moment.HAPPENING && number == 0;
        if (!quiet) {
            sounds(moment, number, where);
            if (!SOUND_ONLY.contains(moment)) {
                effects.play(name(moment), where);
            }
        }
        switch (moment) {
            case NUDGE -> {
                lamps.knocked(1f);
                effects.shake(at, 0.5f);
                camera.shakes(0.5f);
            }
            case TILT -> {
                lamps.knocked(1f);
                effects.shake(at, 1.2f);
                camera.shakes(1f);
            }
            case WON -> {
                flapSpeed = 7f;
                camera.glance();
            }
            case FULL -> {
                shelf.dances(true);
                still = FANFARE;
            }
            case ANEW -> shelf.dances(false);
            default -> {
            }
        }
        boolean words = switch (moment) {
            case EMPTY, SLIPPED, SLURP, WON, DOUBLE, TILT, SURPRISE, BIG, BROKE, FULL, ANEW, PLACED, SOLD -> true;
            case HAPPENING -> number > 0;
            default -> false;
        };
        // what was won matters more than that a coin fell for it
        if (words) {
            said = moment;
            saidNumber = number;
            saidFor = 60;
        }
    }

    private void sounds(Moment moment, int number, Vec3 where) {
        String name = name(moment);
        switch (moment) {
            // the coins come when the toy is through, and what is new when the coin is
            case PAID -> later(name, where, 8);
            case HAPPENING -> later(name, where, 12);
            case WON -> later(name, where, 0);
            case DOUBLE -> {
                // instead of the one for one alone
                laters.removeIf(each -> each.name.equals(name(Moment.WON)));
                later(name, where, 0);
            }
            case NUDGE -> effects.sound(name, where, 0.8f, 0.8f + number / 200f);
            default -> {
                if (TUNED.contains(moment)) {
                    effects.sound(name, where, 0.8f, 1f);
                } else {
                    effects.sound(name, where, 0.8f);
                }
            }
        }
    }

    static String name(Moment moment) {
        return switch (moment) {
            case PAID -> "pays";
            default -> moment.name().toLowerCase(Locale.ROOT);
        };
    }

    /** The words on the machine's brow. */
    private void says() {
        Round round = arcade.round();
        String about = switch (round.state()) {
            case WON -> "won";
            case BROKE -> "broke";
            case PLAYING -> phase() == Phase.SULK ? "tilt"
                    : arcade.cheers() >= 0 ? "cheer"
                    : isSaid() && said == Moment.WON ? "got"
                    : arcade.happening() != Happening.NONE ? arcade.happening().name().toLowerCase(Locale.ROOT)
                    : round.bigIsDue() ? "big"
                    : phase() == Phase.STEER ? "luck" : "idle";
        };
        Component words = about.equals("got") ? Parts.say("sign.got", Parts.name(ToyTable.kind(saidNumber))) : Parts.say("sign." + about);
        int colour = switch (about) {
            case "tilt", "broke" -> 0xFF4030;
            case "won", "got" -> 0x7CFF6A;
            case "cheer", "big" -> 0xFF70C0;
            case "idle", "luck" -> 0xFFB43C;
            default -> lamps.word() & 0xFFFFFF;
        };
        Ticker.say(sign, words.copy().withColor(colour));
    }

    @Override
    public void close() {
        ALL.remove(this);
        if (ClawScreen.isOpenAt(this)) {
            Minecraft.getInstance().setScreen(null);
        }
        if (air != null) {
            air.stop(true);
        }
        motor.end();
        music.end();
        noise.end();
        if (cheering != null) {
            cheering.end();
        }
        leaveLevers();
        camera.drop();
        claw.remove();
        toys.values().forEach(ToyModel::remove);
        toys.clear();
        shelf.remove();
        lamps.gone();
    }
}
