package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIRecording;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.GameType;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** Films the arcade: a toy won and carried to the shelf, a toy hugged and thrown, and the Big One cheered up to the last place. */
@LDLRegisterClient(
        name = "es_examples_claw_night",
        group = "es_examples",
        registry = UIRecording.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawRecording implements UIRecording {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw").scenarioTimeoutMs(1_800_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ClawStagehand.open(s);
        s.waitMs(6000);
        s.setGameMode(GameType.SURVIVAL);
        ClawStagehand.stand(s, "before the machine", new Vector3f(0.4f, ClawRoom.GROUND, 5.2f), new Vector3f(0f, 1.8f, 0f));
        s.waitMs(600);
        ClawGuest guest = new ClawGuest(7, 0.02).quiet();
        s.take("a_toy", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            t.waitMs(900);
            t.timeoutMs(240_000).waitUntil("a toy stands on the shelf", ctx -> guest.plays(ctx, stage -> stage.arcade().round().standing() > 0));
            t.waitMs(2500);
        });

        s.server("a frog by the flap", sc -> {
            ClawComponent arcade = ClawStagehand.arcade(sc);
            arcade.prizes().forEach(PrizeComponent::remove);
            arcade.arcade().gives(ToyTable.kind("frog"));
        });
        s.waitMs(3000);
        ClawStagehand.stand(s, "in the open", new Vector3f(0.6f, ClawRoom.GROUND, 3.2f), new Vector3f(-0.5f, 0.3f, 1.8f));
        s.take("arms", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            t.step("look", ctx -> ClawGuest.looks(ctx, ClawStagehand.arcade().prizes().getFirst().hostEntity().position())).waitMs(900);
            ClawStagehand.use(t);
            t.waitUntil("in their arms", ctx -> PrizeComponent.heldBy(ctx.requirePlayer()) != null).waitMs(900);
            t.step("from the front", ctx -> {
                ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                ClawGuest.looks(ctx, ClawStagehand.arcade().place().world(new Vector3f(3.5f, 1.4f, 9f)));
            }).waitMs(600);
            t.step("walk", ctx -> ctx.mc().options.keyUp.setDown(true)).waitMs(900);
            t.step("stop", ctx -> ctx.mc().options.keyUp.setDown(false)).waitMs(900);
            ClawStagehand.use(t);
            t.waitMs(1300);
            ClawStagehand.attack(t);
            t.waitMs(2200);
        });
        s.step("own eyes", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON));

        s.server("only the Big One is missing", sc -> {
            ClawComponent arcade = ClawStagehand.arcade(sc);
            arcade.prizes().forEach(PrizeComponent::remove);
            ToyTable.kinds().stream().filter(kind -> !kind.big() && !kind.special()).forEach(kind -> arcade.arcade().place(kind));
        });
        ClawStagehand.stand(s, "at the machine", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        s.waitUntil("it is in", ctx -> ClawStagehand.stage().toys().values().stream().anyMatch(toy -> toy.kind.big())).waitMs(4000);
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitUntil("the levers are theirs", ctx -> ClawStagehand.stage().isDriver()).waitMs(900);
        s.take("the_big_one", o -> o.size(1280, 720).fps(30).cursor(false).noPoster(), t -> {
            t.timeoutMs(400_000).waitUntil("the shelf is full", ctx -> guest.plays(ctx, stage -> stage.arcade().round().state() != Round.State.PLAYING
                    && stage.phase() == Phase.IDLE));
            t.waitMs(4000);
        });
        s.step("away", ctx -> {
            if (ctx.mc().screen != null) {
                ClawGuest.tap(ctx, GLFW.GLFW_KEY_E);
            }
        }).waitMs(900);
        ClawStagehand.gone(s);
    }
}
