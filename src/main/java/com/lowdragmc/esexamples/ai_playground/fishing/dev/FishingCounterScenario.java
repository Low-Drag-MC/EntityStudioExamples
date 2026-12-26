package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The pier's business alone: the bag is weighed as the counter is opened, line and reel are bought by a click each, and the album knows what was found. */
@LDLRegisterClient(
        name = "es_examples_fishing_counter",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class FishingCounterScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "fishing").guiScale(4).scenarioTimeoutMs(120_000).defaultTimeoutMs(15_000);
    }

    @Override
    public void define(ScenarioBuilder s) {
        FishingStagehand.open(s, 5000);
        s.setGameMode(GameType.SURVIVAL);
        FishingStagehand.enter(s);
        s.server("a full bag", sc -> {
            Fisher one = FishingStagehand.voyage(sc).fishers[0];
            for (Kind kind : new Kind[] {Kind.PIKE, Kind.RAY, Kind.SQUID}) {
                one.bag.add(new Fisher.Catch(kind, 1f));
                FishingStagehand.voyage(sc).album[kind.ordinal()] = new Voyage.Page(1, 1f, 0);
            }
            Vec3 at = FishingStagehand.bottle(sc).place().level(1.35f, Bottle.DECK, 3.4f);
            sc.player().connection.teleport(at.x, at.y, at.z, 0f, 0f);
        });
        s.waitMs(400).step("look at it", ctx -> FishingStagehand.look(new Vector3f(Bottle.COUNTER).add(0f, 0.9f, 0f)));
        s.waitMs(300);
        FishingStagehand.press(s, FishingStagehand.USE, "the counter");
        s.waitUntil("the sheet", ctx -> ctx.mc().screen instanceof ModularUIScreen);
        s.waitUntil("weighed", ctx -> FishingStagehand.view().chart().pearls() == 32 && FishingStagehand.view().me().bag() == 0);
        s.waitMs(300).screenshot("weighed");
        s.click("#buy_reel").waitUntil("a reel", ctx -> FishingStagehand.view().chart().wares().get(1) == 1);
        s.click("#buy_line").waitUntil("a line", ctx -> FishingStagehand.view().chart().wares().getFirst() == 1);
        s.check("paid", ctx -> FishingStagehand.view().chart().pearls() == 32 - 24);
        s.click("#buy_lamp").waitMs(300).check("too dear", ctx -> FishingStagehand.view().chart().wares().get(2) == 0);
        s.screenshot("bought");
        FishingStagehand.clickAway(s, "#close");
        s.waitUntil("closed", ctx -> ctx.mc().screen == null);
        FishingStagehand.press(s, "key.keyboard.b", "the album");
        s.waitUntil("the album", ctx -> ctx.mc().screen instanceof ModularUIScreen).waitMs(300).screenshot("album");
        s.server("all but one", sc -> {
            for (Kind kind : Kind.values()) {
                FishingStagehand.voyage(sc).album[kind.ordinal()] = kind == Kind.SUNFISH ? null : new Voyage.Page(1 + kind.ordinal() % 4, 1.1f, 0);
            }
        });
        s.waitUntil("it is written in while it is open", ctx -> FishingStagehand.view().chart().found() == Kind.values().length - 1).waitMs(300).screenshot("album_1");
        FishingStagehand.clickAway(s, "#on");
        s.waitMs(300).screenshot("album_2");
        FishingStagehand.clickAway(s, "#on");
        s.waitMs(300).screenshot("album_3");
        FishingStagehand.clickAway(s, "#close");
        s.waitUntil("closed again", ctx -> ctx.mc().screen == null);
        FishingStagehand.gone(s);
    }
}
