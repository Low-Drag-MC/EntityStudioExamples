package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.client.sequence.SequenceEye;
import com.lowdragmc.esexamples.ai_playground.shop.client.ShopStage;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The shop or the player gone in the middle of something. From the counter: the shop is taken away, and one is called far off and
 * into another dimension. Out of the owl's talons: called away, and dead. Each time one is back behind one's own eyes with nothing
 * open, and where there still is a shop the errand goes on.
 */
@LDLRegisterClient(
        name = "es_examples_shop_gone",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ShopGoneScenario implements UIScenario {

    /** Further than a shop is shown. */
    private static final int FAR = 320;
    /** On the lawn, away from the trough. */
    private static final Vector3f CALLED = new Vector3f(-9f, 0f, 13f);

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "shop")
                .scenarioTimeoutMs(360_000)
                .defaultTimeoutMs(20_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ShopStagehand.open(s, 3_000);
        s.setGameMode(GameType.SURVIVAL);

        goesToTheCounter(s);
        s.screenshot("at_the_counter");
        s.server("the shop goes", sc -> command(sc, "kill " + ShopStagehand.shop(sc).hostEntity().getStringUUID()));
        isOut(s, "shop_gone");

        ShopStagehand.build(s);
        goesToTheCounter(s);
        ShopStagehand.click(s, "#errand_breakfast").waitUntil("an errand", ctx -> ShopStagehand.shopping() != null);
        s.server("called far off", sc -> call(sc, sc.server().overworld(), BlockPos.containing(ShopStagehand.middle(sc)).east(FAR)));
        isOut(s, "called_far_off");
        comesBack(s);

        goesToTheCounter(s);
        s.server("called into another dimension", sc -> call(sc, sc.server().getLevel(Level.END), new BlockPos(FAR, 100, FAR)));
        s.waitUntil("there", ctx -> ctx.level() != null && ctx.level().dimension() == Level.END);
        isOut(s, "called_into_the_end");
        comesBack(s);

        isCarriedOff(s, Good.CRYSTAL);
        s.screenshot("in_its_talons");
        s.server("called away", sc -> {
            Vec3 to = ShopStagehand.shop(sc).place().world(CALLED);
            command(sc, "tp @s " + to.x + " " + to.y + " " + to.z + " 180 0");
        });
        seesForThemselves(s);
        s.check("they are where they were called", ctx -> {
            Vector3f at = ShopStagehand.shop().place().local(ctx.requirePlayer().position());
            ctx.log("at " + at);
            return !ctx.requirePlayer().isPassenger() && at.distance(CALLED) < 1f;
        });
        s.waitUntil("a strike", ctx -> ShopStagehand.shopping().strikes() == 1);
        s.screenshot("called_out_of_its_talons");
        ShopStagehand.minds(s);

        isCarriedOff(s, Good.ASTROLABE);
        s.server("dead", sc -> command(sc, "kill @s"));
        s.waitUntil("told so", ctx -> ctx.mc().screen instanceof DeathScreen);
        seesForThemselves(s);
        s.screenshot("dead");
        s.step("again", ctx -> ctx.requirePlayer().respawn());
        s.waitUntil("alive", ctx -> ctx.requirePlayer().isAlive() && ctx.mc().screen == null);
        comesBack(s);
        s.waitUntil("another strike", ctx -> ShopStagehand.shopping().strikes() == 2);
        ShopStagehand.minds(s);
        ShopStagehand.gone(s);
    }

    private static void goesToTheCounter(ScenarioBuilder s) {
        ShopStagehand.stand(s, "at the counter", ShopPlayScenario.BEFORE_COUNTER, ShopPlayScenario.OWL);
        ShopStagehand.talk(s);
        s.check("one is at the counter", ctx -> SequenceEye.isHeld());
    }

    private static void isOut(ScenarioBuilder s, String picture) {
        s.waitUntil("no shop is shown", ctx -> ShopStage.shown().isEmpty());
        s.waitUntil("nothing is open", ctx -> ctx.mc().screen == null);
        s.ticks(10).check("one sees with one's own eyes", ctx -> !SequenceEye.isHeld());
        s.screenshot(picture);
    }

    private static void comesBack(ScenarioBuilder s) {
        s.server("back in the shop", sc -> {
            Vec3 at = ShopStagehand.middle(sc);
            sc.player().teleportTo(sc.server().overworld(), at.x, at.y + 0.2, at.z + 3, 180f, 0f);
        });
        s.waitUntil("the shop is shown", ctx -> !ShopStage.shown().isEmpty());
        s.waitUntil("the errand goes on", ctx -> ShopStagehand.shopping() != null && ShopStagehand.shopping().isRunning());
    }

    private static void isCarriedOff(ScenarioBuilder s, Good decoy) {
        ShopHuntScenario.steal(s, decoy, null);
        s.timeoutMs(40_000).waitUntil("it has them", ctx -> ShopStagehand.shop().keeper().carried() == ctx.requirePlayer().getId());
        s.waitMs(900).check("one looks on from beside", ctx -> SequenceEye.isHeld());
    }

    private static void seesForThemselves(ScenarioBuilder s) {
        // a look at the trough would take longer than that
        s.timeoutMs(2_000).waitUntil("one sees with one's own eyes", ctx -> !SequenceEye.isHeld());
    }

    private static void command(ServerContext sc, String command) {
        sc.server().getCommands().performPrefixedCommand(sc.player().createCommandSourceStack(), command);
    }

    /** Takes the player onto a few stones at {@code to}. */
    private static void call(ServerContext sc, ServerLevel level, BlockPos to) {
        for (BlockPos at : BlockPos.betweenClosed(to.offset(-2, -1, -2), to.offset(2, -1, 2))) {
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        }
        sc.player().teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 180f, 0f);
    }
}
