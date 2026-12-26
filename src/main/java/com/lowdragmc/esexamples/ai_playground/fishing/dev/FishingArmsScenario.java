package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import org.joml.Vector3f;

/** How a crew looks from outside, with rods and oars in their hands. The pictures are to be looked at. */
@LDLRegisterClient(
        name = "es_examples_fishing_arms",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingArmsScenario implements UIScenario {

    private static final Vector3f BESIDE = new Vector3f(-2.9f, 1.25f, 0.5f);
    private static final Vector3f BEFORE = new Vector3f(1.5f, 1.45f, 3.0f);
    private static final Vector3f ROWER = new Vector3f(0f, 0.75f, -0.1f);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing")
                .scenarioTimeoutMs(300_000)
                .defaultTimeoutMs(20_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        FishingStagehand.enter(s);
        s.teardownServer("the crew goes", sc -> Crew.allGone());
        s.teardown("the eye goes", ctx -> Follow.stop());
        s.server("a crew", sc -> {
            Voyage voyage = FishingStagehand.voyage(sc);
            voyage.boats[0].set(new Hull(2f, 20f, 0.4f));
            Crew.join(FishingStagehand.bottle(sc), "Ada", 0f, 9f).sits(0, 0);
            Crew.join(FishingStagehand.bottle(sc), "Ben", 0f, 12.8f).looks(0.2f, -0.05f);
        });
        s.waitMs(1500);

        // who rows
        does(s, "Ada", one -> one.rows(1, 0));
        from(s, 0, BESIDE, ROWER);
        s.waitMs(1200);
        for (int i = 0; i < 5; i++) {
            s.waitMs(150).screenshot("rows_" + i);
        }
        from(s, 0, BEFORE, ROWER);
        s.waitMs(300).screenshot("rows_before");
        does(s, "Ada", one -> one.rows(0, 1));
        s.waitMs(700).screenshot("rows_round");
        does(s, "Ada", one -> one.rows(0, 0));
        s.waitMs(1500).screenshot("rests");

        // who rows and fishes
        does(s, "Ada", one -> {
            one.looks(-1.1f, 0.05f);
            one.reels(true);
        });
        s.waitMs(700).screenshot("rower_swings");
        does(s, "Ada", one -> {
            one.reels(false);
            one.casts(0.6f);
        });
        s.waitMs(150).screenshot("rower_throws");
        s.waitMs(1800).screenshot("rower_waits");
        from(s, 0, BESIDE, ROWER);
        s.waitMs(200).screenshot("rower_waits_beside");
        does(s, "Ada", one -> one.rows(1, 0));
        s.waitMs(900).screenshot("rower_rows_line_out");
        from(s, 0, new Vector3f(1.6f, 1.5f, -3.2f), ROWER);
        s.waitMs(300).screenshot("rower_rows_line_out_behind");
        does(s, "Ada", one -> one.rows(0, 0));

        // two in a boat
        s.server("back to the middle", sc -> FishingStagehand.voyage(sc).boats[0].set(new Hull(2f, 24f, 0.4f)));
        does(s, "Ben", one -> {
            one.sits(0, 1);
            one.looks(1.2f, 0.05f);
        });
        does(s, "Ada", one -> one.looks(0.05f, 0.05f));
        s.waitMs(1200);
        does(s, "Ben", one -> one.casts(0.5f));
        from(s, 0, new Vector3f(0.4f, 1.7f, 4.2f), new Vector3f(0f, 0.8f, 0.4f));
        s.waitMs(1800).screenshot("two_before");
        from(s, 0, new Vector3f(-3.6f, 1.4f, 0.6f), new Vector3f(0f, 0.8f, 0.4f));
        s.waitMs(200).screenshot("two_beside");
        from(s, 0, new Vector3f(0f, 5.2f, -0.4f), new Vector3f(0f, 0.5f, 0.4f));
        s.waitMs(200).screenshot("two_above");
        does(s, "Ben", one -> one.reels(true));
        does(s, "Ada", one -> one.reels(true));
        from(s, 0, new Vector3f(2.6f, 1.3f, 2.4f), new Vector3f(0f, 0.8f, 0.5f));
        s.waitMs(500).screenshot("two_reel");

        // one on the pier
        does(s, "Ben", one -> {
            one.reels(false);
            one.lands();
            one.stands(0f, 12.6f);
            one.looks(0.2f, 0.1f);
        });
        from(s, -1, new Vector3f(1.7f, Bottle.DECK + 1.5f, 15.4f), new Vector3f(0f, Bottle.DECK + 1.1f, 12.8f));
        s.waitMs(900).screenshot("stands_before");
        from(s, -1, new Vector3f(-3.1f, Bottle.DECK + 1.5f, 13.2f), new Vector3f(0f, Bottle.DECK + 1.1f, 13f));
        s.waitMs(200).screenshot("stands_beside");
        does(s, "Ben", one -> one.reels(true));
        s.waitMs(700).screenshot("stands_swings");
        does(s, "Ben", one -> {
            one.reels(false);
            one.casts(0.5f);
        });
        for (int i = 0; i < 3; i++) {
            s.waitMs(60).screenshot("stands_throws_" + i);
        }
        s.waitMs(1500);
        does(s, "Ben", one -> one.reels(true));
        for (int i = 0; i < 3; i++) {
            s.waitMs(70).screenshot("stands_reels_" + i);
        }
        does(s, "Ben", one -> {
            one.reels(false);
            one.looks(-0.9f, 0.3f);
        });
        s.waitMs(700).screenshot("stands_turned");
        lands(s, Kind.TROUT, 1.1f);
        from(s, -1, new Vector3f(1.0f, Bottle.DECK + 1.5f, 15.4f), new Vector3f(0f, Bottle.DECK + 1.1f, 12.8f));
        does(s, "Ben", one -> one.looks(0.2f, 0.1f));
        s.waitMs(1500).screenshot("holds_a_trout");
        s.waitMs(3000);
        lands(s, Kind.PIKE, 1.3f);
        s.waitMs(1700).screenshot("holds_a_pike");

        // what one sees from the bow, with somebody at the oars whose rod is out, and oneself from outside
        does(s, "Ada", one -> {
            one.reels(false);
            one.looks(0.05f, 0.05f);
        });
        s.step("one's own eyes", ctx -> Follow.stop());
        s.server("to the bow", sc -> {
            Voyage voyage = FishingStagehand.voyage(sc);
            int me = FishingStagehand.bottle(sc).game().who(sc.player().getUUID());
            voyage.board(me, 0, 1);
            sc.player().startRiding(FishingStagehand.bottle(sc).hostEntity(), true);
        });
        s.waitUntil("sits", ctx -> ctx.mc().player.isPassenger());
        for (int i = -1; i <= 1; i++) {
            float turn = i * 40f;
            s.step("look about", ctx -> FishingStagehand.look(FishingStagehand.place().yaw(FishingStagehand.view().boatYaw(0, 1f)) + turn, 6f));
            s.waitMs(400).screenshot("from_the_bow_" + (i + 1));
        }
        s.step("look back", ctx -> FishingStagehand.look(FishingStagehand.place().yaw(FishingStagehand.view().boatYaw(0, 1f)) + 180f, 10f));
        s.waitMs(400).screenshot("from_the_bow_back");
        s.step("oneself from outside", ctx -> {
            FishingStagehand.look(FishingStagehand.place().yaw(FishingStagehand.view().boatYaw(0, 1f)) + 50f, 12f);
            ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        s.waitMs(400).screenshot("oneself_before");
        s.step("and from behind", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        s.waitMs(400).screenshot("oneself_behind");
    }

    private static void from(ScenarioBuilder s, int boat, Vector3f from, Vector3f at) {
        s.step("the eye goes there", ctx -> Follow.look(boat, from, at));
    }

    private static void does(ScenarioBuilder s, String name, Consumer<Crew> what) {
        s.server(name + " does something else", sc -> what.accept(Crew.named(name)));
    }

    private static void lands(ScenarioBuilder s, Kind kind, float size) {
        s.server("Ben lands a " + kind.id(), sc -> FishingStagehand.voyage(sc).news.add(
                new Moment(Moment.Type.CATCH, Crew.named("Ben").who(), kind.ordinal() | 256, size, new Vector3f(1.5f, 0f, 17f))));
    }
}
