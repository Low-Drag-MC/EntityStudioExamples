package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;

/** The whole game by the keys: it wakes, each seal is climbed to and broken, and it lies down again. */
@LDLRegisterClient(
        name = "es_examples_colossus_play",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusPlayScenario implements UIScenario {

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(900_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ColossusStagehand.open(s, new Vector3f(3f, 0f, 30f), 180f);
        Autoplay hero = new Autoplay(false);
        s.waitMs(1200).screenshot("asleep");
        until(s, hero, "it wakes", 60, arena -> does(arena, "wake"));
        play(s, hero, 3000);
        s.screenshot("wakes");
        until(s, hero, "on its calf", 150, arena -> raised() || arena.health().isBroken(0));
        s.screenshot("calf");
        until(s, hero, "the calf's seal is broken", 200, arena -> arena.health().isBroken(0));
        s.screenshot("calf_breaks");
        play(s, hero, 2500);
        s.screenshot("kneels");
        play(s, hero, 3500);
        s.screenshot("up_its_back");
        until(s, hero, "at the blade", 300, arena -> raised() || arena.health().isBroken(1));
        s.screenshot("blade");
        until(s, hero, "it shakes", 200, arena -> arena.health().isBroken(1) || arena.shaking(arena.clock() - 10, ColossusStagehand.mover().climb().bone) > 0.5f);
        s.screenshot("shaken");
        until(s, hero, "the blade's seal is broken", 240, arena -> arena.health().isBroken(1));
        s.screenshot("blade_breaks");
        until(s, hero, "on its crown", 300, arena -> raised() && hero.does.equals("strikes 2") || arena.isWon());
        s.screenshot("crown");
        until(s, hero, "the last seal is broken", 300, ArenaComponent::isWon);
        s.screenshot("falls");
        play(s, hero, 2500);
        s.screenshot("goes_down");
        play(s, hero, 2000);
        s.screenshot("comes_to_rest");
        play(s, hero, 2500);
        s.screenshot("lies");
        s.check("carried down unhurt", ctx -> kit().health() >= 1f && feet() < 9f);
        s.step("hands off", ctx -> hero.letGo());
        ColossusStagehand.gone(s);
    }

    private static boolean raised() {
        return ColossusStagehand.mover().climb().charge > 12;
    }

    private static KitComponent kit() {
        return ColossusStagehand.mover().owner().getComponent(KitComponent.class);
    }

    private static double feet() {
        return Minecraft.getInstance().player.getY() - ColossusStagehand.arena().origin().y;
    }

    private static boolean does(ArenaComponent arena, String clip) {
        return arena.timeline().at(arena.clock()).clip().equals(clip);
    }

    /** Plays until something has happened. */
    static void until(ScenarioBuilder s, Autoplay hero, String what, int seconds, Predicate<ArenaComponent> happens) {
        s.timeoutMs(seconds * 1000L).waitUntil(what, ctx -> {
            hero.play();
            ArenaComponent arena = ColossusStagehand.arena();
            return ColossusStagehand.mover() != null && happens.test(arena);
        });
    }

    /** Plays on for so long, by the giant's clock. */
    static void play(ScenarioBuilder s, Autoplay hero, int millis) {
        int[] ends = {0};
        s.step("on", ctx -> ends[0] = ColossusStagehand.arena().clock() + millis / 50);
        s.timeoutMs(60_000).waitUntil("played on", ctx -> {
            hero.play();
            return ColossusStagehand.arena().clock() >= ends[0];
        });
    }
}
