package com.lowdragmc.esexamples.ai_playground.band.dev;

import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.band.BandAct.Action;
import com.lowdragmc.esexamples.ai_playground.band.BandSounds;
import com.lowdragmc.esexamples.ai_playground.band.Monster;
import com.lowdragmc.esexamples.ai_playground.band.Place;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.client.BandStage;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Part;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What is left when something goes in the middle: no sound of the songs one left, no jump in a song whose sound went, no
 * camera with who only looks on, and nothing where the stage was before it was moved. Needs a sound device.
 */
@LDLRegisterClient(
        name = "es_examples_band_gone",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class BandGoneScenario implements UIScenario {

    private static final int ROUNDS = 6;
    private static final String MOVED = "band.moved";

    /** How far, at most, a song's time went from one frame to the next beyond the time that really went by, in seconds. */
    private static final class Clock implements Consumer<RenderFrameEvent.Post> {
        private double worst;
        private double time = Double.NaN;
        private long at;

        @Override
        public void accept(RenderFrameEvent.Post event) {
            double now = BandStagehand.shown().time();
            long nanos = System.nanoTime();
            if (!Double.isNaN(time)) {
                worst = Math.max(worst, Math.abs(now - time - (nanos - at) / 1e9));
            }
            time = now;
            at = nanos;
        }
    }

    private final Clock clock = new Clock();
    private final List<SimpleSoundInstance> strangers = new ArrayList<>();
    private double master;
    private double records;
    private int before;
    private int score;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "band").guiScale(4).scenarioTimeoutMs(300_000).defaultTimeoutMs(20_000)
                .defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("softly, but heard", ctx -> {
            master = volume(ctx, SoundSource.MASTER, 0.05);
            records = volume(ctx, SoundSource.RECORDS, 1);
        });
        s.teardown("as loud as before", ctx -> {
            NeoForge.EVENT_BUS.unregister(clock);
            strangers.forEach(ctx.mc().getSoundManager()::stop);
            volume(ctx, SoundSource.MASTER, master);
            volume(ctx, SoundSource.RECORDS, records);
            Bot.leave();
        });
        BandStagehand.open(s, 4_000);
        moves(s, "a shut stage", 4, -3, 45f);
        follows(s);
        BandStagehand.raft(s);
        leaves(s);
        isTakenOut(s);
        BandStagehand.raft(s);
        isInTheNextAtOnce(s);
        mutes(s);
        looksOn(s);
        moves(s, "an open one", 6, 4, 90f);
        follows(s);
        s.waitMs(1200);
        looks(s, "moved");
        movesWhilePlaying(s);
        BandStagehand.gone(s);
    }

    /** Again and again out of a show before its song has begun, with its sounds laid ready, or still on their way. */
    private void leaves(ScenarioBuilder s) {
        s.waitMs(3000).step("count what sounds", ctx -> before = sounds(ctx));
        for (int i = 0; i < ROUNDS; i++) {
            boolean waits = i % 2 == 0;
            boolean first = i == 0;
            BandStagehand.begin(s, 0, Level.EASY);
            s.waitUntil("one is in it", ctx -> ctx.mc().screen != null);
            s.waitUntil("its sounds take their channels", ctx -> sounds(ctx) >= before + Part.values().length);
            if (waits) {
                s.waitUntil("every track lies ready", BandGoneScenario::isReady);
                // the first time they are read from the disk, which may take longer than the shell to open
                s.check("before the song", ctx -> first || BandStagehand.shown().stage().phase() == Phase.OPENING);
            }
            quits(s);
        }
        s.waitMs(2000).step("every channel is given back", ctx -> {
            int now = sounds(ctx);
            if (now > before) {
                ctx.repeat(now + " sounds, and " + before + " before");
            }
        });
    }

    /** Who is taken out of a show and could ask for another has the menu for it; who is too far off for that has their own eyes. */
    private void isTakenOut(ScenarioBuilder s) {
        BandStagehand.begin(s, 0, Level.EASY);
        s.waitUntil("one is in it", BandGoneScenario::plays);
        s.server("take them out", sc -> BandStagehand.stage(sc).act(sc.player(), Action.LEAVE, List.of()));
        s.waitUntil("it is over", ctx -> BandStagehand.shown().stage().phase() == Phase.OPEN && !plays(ctx));
        s.ticks(10).check("the menu is there", ctx -> ctx.mc().screen != null);
        BandStagehand.begin(s, 0, Level.EASY);
        s.waitUntil("one is in the next", BandGoneScenario::plays);
        s.waitMs(1200).server("send them away", sc -> {
            Vec3 to = BandStagehand.middle(sc).add(-20, 0, -26);
            sc.player().connection.teleport(to.x, to.y, to.z, 0f, 0f);
        });
        s.waitUntil("that is over too", ctx -> BandStagehand.shown().stage().phase() == Phase.OPEN && !plays(ctx));
        s.waitUntil("they see with their own eyes", BandGoneScenario::isFree);
    }

    /** One show ends and another begins in one tick: this client never sees the stage without a show in between. */
    private void isInTheNextAtOnce(ScenarioBuilder s) {
        BandStagehand.begin(s, 0, Level.EASY);
        s.waitUntil("one is in it", BandGoneScenario::plays);
        s.step("out of it and into another song", ctx -> {
            ctx.put("band.run", ctx.getField(BandStagehand.shown(), "run"));
            ctx.mc().setScreen(null);
            BandStagehand.shown().start(1, Level.EASY);
        });
        s.waitUntil("one plays the other", ctx -> plays(ctx) && ctx.getField(BandStagehand.shown(), "run") != ctx.get("band.run"));
        s.check("by its screen", ctx -> ctx.mc().screen != null);
        s.check("and hears that song", ctx -> ctx.getField(ctx.getField(BandStagehand.shown(), "player"), "song") == BandStagehand.shown().stage().song()
                && BandStagehand.shown().stage().songNumber() == 1);
        quits(s);
    }

    /** The sound of a song goes in the middle of it, and others get its channels. */
    private void mutes(ScenarioBuilder s) {
        BandStagehand.begin(s, 0, Level.NORMAL);
        s.step("somebody plays", ctx -> Bot.play(0.01, 0));
        BandStagehand.at(s, 5);
        s.check("by the clock of the sound card", ctx -> isHeard(ctx));
        s.step("the records are turned off", ctx -> {
            score = score();
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, clock);
            volume(ctx, SoundSource.RECORDS, 0);
        });
        s.ticks(5).step("other sounds begin", ctx -> {
            for (int i = 0; i < 12; i++) {
                var sound = SimpleSoundInstance.forUI(BandSounds.of(BandSounds.track("swamp_shuffle", Part.DRUMS)), 1f, 0.02f);
                strangers.add(sound);
                ctx.mc().getSoundManager().play(sound);
            }
        });
        s.waitMs(3500).step("the song goes on", ctx -> {
            NeoForge.EVENT_BUS.unregister(clock);
            ctx.check("the others sound", strangers.stream().allMatch(ctx.mc().getSoundManager()::isActive));
            ctx.check("the song does not", !isHeard(ctx));
            ctx.check("without a jump, in seconds", clock.worst < 0.3, "< 0.3", clock.worst);
            double off = Math.abs(BandStagehand.shown().time() - level(ctx));
            ctx.check("where it is on the server", off < 0.25, "< 0.25", off);
            ctx.check("and its notes are hit", score() > score, "> " + score, score());
        });
        s.screenshot("muted");
        s.step("the records again", ctx -> {
            strangers.forEach(ctx.mc().getSoundManager()::stop);
            volume(ctx, SoundSource.RECORDS, 1);
        });
    }

    /** Who becomes a spectator in the middle of a song is out of it. */
    private void looksOn(ScenarioBuilder s) {
        s.check("still in it", ctx -> BandStagehand.shown().stage().phase() == Phase.PLAYING);
        s.setGameMode(GameType.SPECTATOR);
        s.waitUntil("the show is over", ctx -> BandStagehand.shown().stage().phase() == Phase.OPEN && !plays(ctx));
        s.checkServer("they have left it", sc -> BandStagehand.stage(sc).player(sc.player().getUUID()).hasLeft());
        s.step("nobody plays", ctx -> Bot.leave());
        s.waitUntil("they see with their own eyes", BandGoneScenario::isFree);
        s.waitMs(300).screenshot("onlooker");
    }

    /** A stage that is moved under a show is shown where it was until that is over, and nobody loses it by that. */
    private void movesWhilePlaying(ScenarioBuilder s) {
        BandStagehand.raft(s);
        BandStagehand.begin(s, 0, Level.EASY);
        BandStagehand.at(s, 1);
        s.step("remember it", ctx -> ctx.put("band.view", BandStagehand.shown()));
        moves(s, "a stage that is played on", -2, 1, 60f);
        s.waitUntil("it is there", ctx -> BandStagehand.shown().stage().place().origin().distanceTo(ctx.get(MOVED)) < 0.01);
        s.ticks(20).check("the show goes on", ctx -> BandStagehand.shown() == ctx.get("band.view") && plays(ctx)
                && BandStagehand.shown().stage().phase() == Phase.PLAYING);
        quits(s);
        follows(s);
        s.waitMs(1200);
        looks(s, "moved_after");
    }

    // ---- what is done

    /** By the command, {@code x} and {@code z} from where it was put. */
    private static void moves(ScenarioBuilder s, String what, double x, double z, float yaw) {
        s.server("move " + what, sc -> {
            Vec3 to = BandStagehand.middle(sc).add(x, 0, z);
            sc.put(MOVED, to);
            sc.server().getCommands().performPrefixedCommand(
                    sc.server().createCommandSourceStack().withLevel(sc.level()).withSuppressedOutput(),
                    String.format(Locale.ROOT, "tp %s %.3f %.3f %.3f %.1f 0", BandStagehand.stage(sc).hostEntity().getStringUUID(), to.x, to.y, to.z, yaw));
        });
    }

    private static void follows(ScenarioBuilder s) {
        s.waitUntil("all of it is where the stage is now", BandGoneScenario::isTogether);
    }

    /** Out of the show, as one leaves it by its screen. */
    private static void quits(ScenarioBuilder s) {
        s.step("leave", ctx -> ctx.mc().setScreen(null));
        s.waitUntil("without them it is over", ctx -> BandStagehand.shown().stage().phase() == Phase.OPEN);
    }

    private static void looks(ScenarioBuilder s, String name) {
        BandStagehand.shot(s, name, StageRoom.at(7f, -12f, 5f), StageRoom.at(0f, 3f, 1.6f));
    }

    /** @return how loud it was */
    private static double volume(TestContext ctx, SoundSource source, double to) {
        var option = ctx.mc().options.getSoundSourceOptionInstance(source);
        double was = option.get();
        option.set(to);
        return was;
    }

    // ---- what is so

    /** How many channels the sound engine has given away, but for those of loops and music. */
    private static int sounds(TestContext ctx) {
        // "Sounds: 3/247 + 1/8"
        return Integer.parseInt(ctx.mc().getSoundManager().getDebugString().split("[ /]")[1]);
    }

    private static boolean isReady(TestContext ctx) {
        Object[] tracks = ctx.getField(ctx.getField(BandStagehand.shown(), "player"), "tracks");
        return Stream.of(tracks).allMatch(track -> ctx.getField(track, "channel") != null);
    }

    private static boolean isHeard(TestContext ctx) {
        return ctx.<Boolean>getField(ctx.getField(BandStagehand.shown(), "player"), "heard");
    }

    /** Whether this client's player is in the show, as this client has it. */
    private static boolean plays(TestContext ctx) {
        return ctx.getField(BandStagehand.shown(), "run") != null;
    }

    /** Whether no screen is open, and the camera is the player's own. */
    private static boolean isFree(TestContext ctx) {
        return ctx.mc().screen == null && ctx.<Float>getField(ctx.getField(BandStagehand.shown(), "camera"), "weight") == 0f;
    }

    private static int score() {
        return BandStagehand.shown().stage().players().getFirst().score();
    }

    /** Where the song is by the level's time. */
    private static double level(TestContext ctx) {
        return (ctx.level().getGameTime() - BandStagehand.shown().stage().songAt()) / 20.0;
    }

    /** Whether all that this client has put up stands where the stage was moved to. */
    private static boolean isTogether(TestContext ctx) {
        if (BandStage.shown().isEmpty()) {
            return false;
        }
        BandStage view = BandStagehand.shown();
        Place now = view.stage().place();
        List<PrefabInstance> all = new ArrayList<>();
        for (String name : List.of("show", "dome")) {
            all.add(ctx.getField(view, name));
        }
        for (String name : List.of("crowd", "strings")) {
            all.add(ctx.getField(ctx.getField(view, name), "tree"));
        }
        Map<Monster, ?> band = ctx.getField(view, "band");
        return now.origin().distanceTo(ctx.get(MOVED)) < 0.01
                && all.stream().allMatch(tree -> now.isLike(Place.of(tree)))
                // who is down below is under their place
                && band.entrySet().stream().allMatch(each -> Place.of(ctx.getField(each.getValue(), "tree")).origin()
                        .subtract(now.world(each.getKey().at)).horizontalDistance() < 0.01);
    }
}
