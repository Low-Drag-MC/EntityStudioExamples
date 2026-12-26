package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Moment;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.Locale;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** A picture of every moment that has an effect, and of what is on the screen meanwhile, without having to play up to it. */
@LDLRegisterClient(
        name = "es_examples_claw_moments",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawMomentsScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw").scenarioTimeoutMs(400_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ClawStagehand.open(s);
        s.waitMs(8000);
        s.setGameMode(GameType.SURVIVAL);

        ClawStagehand.stand(s, "before the flap", new Vector3f(0.2f, ClawRoom.GROUND, 2.6f), new Vector3f(-0.5f, 1.2f, 0.8f));
        s.waitMs(400);
        shown(s, Moment.WON, 1, 350);
        shown(s, Moment.DOUBLE, 2, 350);
        shown(s, Moment.PAID, 3, 350);
        shown(s, Moment.SURPRISE, 8, 400);
        ClawStagehand.stand(s, "before the whole", new Vector3f(0.2f, ClawRoom.GROUND, 4.6f), new Vector3f(0.2f, 2.5f, 0.0f));
        shown(s, Moment.HAPPENING, 1, 250);
        shown(s, Moment.BIG, 0, 400);
        shown(s, Moment.BROKE, 0, 400);
        shown(s, Moment.ANEW, 0, 400);
        ClawStagehand.stand(s, "before the shelf", new Vector3f(1.6f, ClawRoom.GROUND, 1.6f), new Vector3f(2.6f, 1.6f, -1.2f));
        shown(s, Moment.PLACED, 1, 400);
        shown(s, Moment.FULL, 0, 700);
        s.waitMs(1500);
        ClawStagehand.stand(s, "before the pig", new Vector3f(-1.6f, ClawRoom.GROUND, 1.5f), new Vector3f(-2.6f, 1.0f, -0.95f));
        shown(s, Moment.SOLD, 1, 350);

        ClawStagehand.stand(s, "at the machine", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitUntil("the levers are theirs", ctx -> ClawStagehand.stage().isDriver()).waitMs(900);
        for (Moment moment : new Moment[] {Moment.COIN, Moment.GRIPPED, Moment.SLIPPED, Moment.EMPTY, Moment.SLURP, Moment.CLAP, Moment.MISCLAP, Moment.TILT}) {
            shown(s, moment, 60, 250);
        }
        for (Happening each : new Happening[] {Happening.SLIPPERY, Happening.MAGNET, Happening.TURNTABLE, Happening.CAPSULE}) {
            s.server("it is " + each, sc -> ClawStagehand.arcade(sc).arcade().begin(each));
            s.waitMs(3200).screenshot(each.name().toLowerCase(Locale.ROOT));
        }
        s.server("nothing is different", sc -> ClawStagehand.arcade(sc).arcade().begin(Happening.NONE));
        s.key(GLFW.GLFW_KEY_SPACE).waitMs(2600);
        s.step("steer", ctx -> ctx.input().keyDown(GLFW.GLFW_KEY_D, 0)).waitMs(700).step("let go", ctx -> ctx.input().keyUp(GLFW.GLFW_KEY_D, 0));
        s.waitMs(400).screenshot("steers");
        s.server("it has the Big One", sc -> ClawStagehand.arcade(sc).arcade().cheer.begin(ClawStagehand.arcade(sc).arcade().tick(), 0));
        s.waitMs(700).key(GLFW.GLFW_KEY_SPACE).waitMs(100).screenshot("cheers");
        s.waitMs(500).screenshot("cheers_on");
        s.server("enough", sc -> ClawStagehand.arcade(sc).arcade().cheer.end());
        s.closeScreen().waitMs(900);
        ClawStagehand.gone(s);
    }

    private static void shown(ScenarioBuilder s, Moment moment, int number, int after) {
        String name = moment.name().toLowerCase(Locale.ROOT);
        s.step(name, ctx -> ClawStagehand.stage().happens(moment, number)).waitMs(after).screenshot(name).waitMs(900);
    }
}
