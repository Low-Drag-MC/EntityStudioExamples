package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import org.lwjgl.glfw.GLFW;

/** Shows the board to the camera: from where one stands before it, and a battle the computer plays with itself, from above. */
@LDLRegisterClient(
        name = "es_examples_tabletop_look",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class TabletopLookScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "tabletop").guiScale(4).scenarioTimeoutMs(400_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        TabletopStagehand.nursery(s, 14_500);
        s.step("with the interface", ctx -> ctx.mc().options.hideGui = false);
        s.waitMs(1500).screenshot("walking_up");
        TabletopStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).awaitElement("#start").waitMs(1200).screenshot("menu");
        TabletopStagehand.begin(s, Mode.WATCH, Side.TOYS, Level.HARD);
        s.waitMs(1500).screenshot("begins");
        for (int i = 1; i <= 4; i++) {
            int minute = i;
            TabletopStagehand.haste(s, 24);
            s.timeoutMs(60_000).waitUntilServer("minute " + 1.6 * i, sc -> {
                var world = TabletopStagehand.board(sc).world();
                return world == null || world.now() > minute * 1.6 * 1200 || world.winner() != null;
            });
            TabletopStagehand.haste(s, 1);
            s.waitMs(2500).screenshot("later_" + i);
        }
        zoom(s, 5);
        s.waitMs(1200).screenshot("near");
        s.keyDown(GLFW.GLFW_KEY_D).waitMs(900).keyUp(GLFW.GLFW_KEY_D).waitMs(700).screenshot("panned");
        s.step("to where they fight", ctx -> {
            float[] fight = TabletopStagehand.scene().fight();
            if (fight != null) {
                TabletopStagehand.scene().film(fight[0], fight[1], 4.6f, 0f);
            }
        }).waitMs(2200).screenshot("fight");
        s.waitMs(1500).screenshot("fight_on");
        zoom(s, -5);
        TabletopStagehand.look(s, 13.2f, 2.4f);
        s.waitMs(700).screenshot("mice");
        zoom(s, 5);
        TabletopStagehand.look(s, 13.6f, 2.0f);
        s.waitMs(900).screenshot("mice_near");
        zoom(s, -12);
        TabletopStagehand.look(s, 8, 6);
        s.waitMs(900).screenshot("whole");
        TabletopStagehand.look(s, 15.8f, 7.6f);
        s.waitMs(900).screenshot("cat");
        zoom(s, 8);
        TabletopStagehand.look(s, 20.2f, 7.0f);
        s.waitMs(2600).screenshot("cat_near");
        s.key(GLFW.GLFW_KEY_ESCAPE).waitMs(600).screenshot("menu_again");
        s.key(GLFW.GLFW_KEY_ESCAPE).ticks(4);
        TabletopStagehand.press(s, ".top_right #leave");
        s.waitMs(600);
        s.check("one leaves by the button", ctx -> ctx.mc().screen == null);
    }

    private static void zoom(ScenarioBuilder s, int by) {
        for (int i = 0; i < Math.abs(by); i++) {
            s.scroll(".hud", Integer.signum(by));
        }
    }
}
