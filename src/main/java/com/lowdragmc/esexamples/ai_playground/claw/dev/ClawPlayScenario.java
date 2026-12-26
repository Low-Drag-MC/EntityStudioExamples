package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * A whole round with the keys and the mouse, and nothing helped along: from the first coin to the full shelf, however many
 * tries that takes. Before it the machine is shaken until it tilts, after it a new round begins.
 */
@LDLRegisterClient(
        name = "es_examples_claw_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawPlayScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw").scenarioTimeoutMs(3_600_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ClawStagehand.open(s);
        s.waitMs(7000);
        s.setGameMode(GameType.SURVIVAL);
        ClawStagehand.stand(s, "at the machine", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        s.waitMs(300).screenshot("walks_up");
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitUntil("the levers are theirs", ctx -> ClawStagehand.stage().isDriver()).waitMs(900);
        s.screenshot("at_the_levers");

        // shaken three times, it tilts and sulks, and then it is as before
        for (int i = 0; i < 3; i++) {
            s.key(GLFW.GLFW_KEY_F).waitMs(250);
        }
        s.waitUntil("it sulks", ctx -> ClawStagehand.stage().phase() == Phase.SULK && ClawStagehand.arcade().mood() == Mood.SULKING);
        s.waitMs(400).screenshot("tilted");
        s.waitUntil("it has got over it", ctx -> ClawStagehand.stage().phase() == Phase.IDLE);
        s.check("that cost no coin", ctx -> ClawStagehand.arcade().round().coins() == Round.COINS);

        ClawGuest guest = new ClawGuest(7, 0.03);
        s.timeoutMs(3_000_000).waitUntil("the shelf is full", ctx -> guest.plays(ctx, stage -> stage.arcade().round().state() == Round.State.WON));
        s.waitMs(900).screenshot("won");
        ClawStagehand.stand(s, "before the shelf", new Vector3f(1.2f, ClawRoom.GROUND, 2.2f), new Vector3f(2.6f, 1.7f, -1.2f));
        s.waitMs(500).screenshot("shelf_full");
        s.checkServer("all eight stand there", sc -> ClawStagehand.arcade(sc).round().standing() == ToyTable.ON_SHELF);

        ClawStagehand.stand(s, "at the machine again", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitMs(900).screenshot("how_it_went");
        s.click("#again");
        s.waitUntil("a new round", ctx -> ClawStagehand.arcade().round().state() == Round.State.PLAYING
                && ClawStagehand.arcade().round().coins() == Round.COINS && ClawStagehand.arcade().round().standing() == 0);
        s.waitMs(1200).screenshot("anew");
        s.key(GLFW.GLFW_KEY_E).waitUntil("away from it", ctx -> ctx.mc().screen == null).waitMs(900);

        arms(s);
        s.server("measures", sc -> {
            ClawComponent arcade = ClawStagehand.arcade(sc);
            sc.log("sent " + arcade.sent() + " bytes to each who watched");
        });
        ClawStagehand.gone(s);
        s.check("nothing is left in the level", ctx -> ClawStagehand.leftovers() == 0);
    }

    /** What one does with a toy in one's arms. */
    private static void arms(ScenarioBuilder s) {
        s.server("a frog by the flap", sc -> ClawStagehand.arcade(sc).arcade().gives(ToyTable.kind("frog")));
        s.waitUntil("it came out", ctx -> !ClawStagehand.arcade().prizes().isEmpty()).waitMs(2500);
        s.step("look at it", ctx -> ClawGuest.looks(ctx, ClawStagehand.arcade().prizes().getFirst().hostEntity().position()));
        s.ticks(3).screenshot("frog_lies");
        ClawStagehand.use(s);
        s.waitUntil("in their arms", ctx -> PrizeComponent.heldBy(ctx.requirePlayer()) != null).waitMs(700);
        ClawStagehand.stand(s, "into the open", new Vector3f(1.5f, ClawRoom.GROUND, 3.5f), new Vector3f(8f, 1.5f, 3.5f));
        s.waitMs(500).screenshot("first_person");
        s.step("from the front", ctx -> ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT)).waitMs(500).screenshot("carried");
        s.step("walk", ctx -> ctx.mc().options.keyUp.setDown(true)).waitMs(450).screenshot("carried_walking");
        s.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false)).waitMs(600);
        ClawStagehand.use(s);
        s.waitUntil("a hug", ctx -> PrizeComponent.heldBy(ctx.requirePlayer()).hugs() == 1).waitMs(120).screenshot("hug").waitMs(800);
        ClawStagehand.attack(s);
        s.waitUntil("thrown", ctx -> PrizeComponent.heldBy(ctx.requirePlayer()) == null).waitMs(150).screenshot("thrown");
        s.waitMs(2500).screenshot("landed");
        s.step("own eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));
    }
}
