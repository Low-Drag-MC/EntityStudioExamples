package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Vector3f;

/**
 * Four ways out of the arena in the middle of something, and what one is like after each: on foot with the sword up,
 * called away from the giant's back while it shakes, called out of sight, and up there as the arena is taken away.
 */
@LDLRegisterClient(
        name = "es_examples_colossus_gone",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ColossusGoneScenario implements UIScenario {

    private static final String FLOOR = "colossus.floor";
    /** The slot in hand as they come in, and the one they turn to in the arena. */
    private static final int BEFORE = 2;

    private static final int MEANWHILE = 5;

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "colossus")
                .scenarioTimeoutMs(240_000)
                .defaultTimeoutMs(15_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.server("two things to hold", sc -> {
            sc.player().getInventory().setItem(BEFORE, new ItemStack(Items.LANTERN));
            sc.player().getInventory().setItem(MEANWHILE, new ItemStack(Items.BREAD));
        });
        s.teardownServer("nothing left of it", sc -> {
            sc.player().getInventory().setItem(BEFORE, ItemStack.EMPTY);
            sc.player().getInventory().setItem(MEANWHILE, ItemStack.EMPTY);
            sc.player().setHealth(sc.player().getMaxHealth());
        });
        // out of the arena of a scenario before this one, which has them turn back to the slot they had
        s.waitUntil("no kit on yet", ctx -> ColossusStagehand.mover() == null);
        s.step("the lantern in hand", ctx -> ctx.requirePlayer().getInventory().selected = BEFORE);
        s.waitUntilServer("the server knows", sc -> sc.player().getInventory().selected == BEFORE);
        ColossusStagehand.open(s, new Vector3f(0f, 0f, 38f), 0f);
        walksOut(s);
        isCalledAway(s);
        isCalledOutOfSight(s);
        losesTheArena(s);
        ColossusStagehand.gone(s);
    }

    private static void walksOut(ScenarioBuilder s) {
        s.waitUntil("the wheel leaves the slot alone", ctx -> ClientHooks.onMouseScroll(ctx.mc().mouseHandler, 0, -1));
        s.step("a number key", ctx -> KeyMapping.click(ctx.mc().options.keyHotbarSlots[MEANWHILE].getKey()));
        s.waitUntil("another slot", ctx -> ctx.requirePlayer().getInventory().selected == MEANWHILE);
        s.waitUntilServer("on the server too", sc -> sc.player().getInventory().selected == MEANWHILE);
        s.step("sword up", ctx -> ColossusStagehand.hold("key.attack", true));
        s.waitUntil("the arms go up", ctx -> Meter.holds(ctx.requirePlayer(), Parts.RAISE));
        s.waitMs(700).screenshot("sword_up");
        s.step("out", ctx -> ColossusStagehand.hold("key.forward", true));
        out(s, Parts.RAISE);
        s.check("the lantern in hand", ctx -> ctx.requirePlayer().getInventory().selected == BEFORE
                && ctx.requirePlayer().getMainHandItem().is(Items.LANTERN));
        s.checkServer("on the server too", sc -> sc.player().getInventory().selected == BEFORE);
        s.check("the wheel turns the slot again", ctx -> !ClientHooks.onMouseScroll(ctx.mc().mouseHandler, 0, -1));
        s.screenshot("walked_out");
        s.step("hands off", ctx -> {
            ColossusStagehand.hold("key.attack", false);
            ColossusStagehand.hold("key.forward", false);
        });
    }

    private static void isCalledAway(ScenarioBuilder s) {
        clings(s);
        s.waitMs(300).screenshot("shaken");
        s.server("called away", sc -> {
            Vec3 middle = ColossusStagehand.arena(sc).origin();
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack(), "tp @s " + middle.x + " " + middle.y + " " + (middle.z + 60));
        });
        out(s, Parts.CLING);
        s.screenshot("called_away");
        s.step("let go", ctx -> ColossusStagehand.hold("key.use", false));
    }

    /** So far that the client has nothing of the place yet, and the kit is off before it has. */
    private static void isCalledOutOfSight(ScenarioBuilder s) {
        s.server("in once more", sc -> {
            Vec3 middle = ColossusStagehand.arena(sc).origin();
            sc.put(FLOOR, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 30, 180, 0);
        });
        s.waitUntil("the kit is on", ctx -> ColossusStagehand.mover() != null && ColossusStagehand.mover().arena() != null);
        s.server("called out of sight", sc -> {
            Vec3 middle = sc.get(FLOOR);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack(), "tp @s " + (middle.x + 600) + " " + middle.y + " " + middle.z);
        });
        s.waitUntil("the kit is off", ctx -> ColossusStagehand.mover() == null);
        s.waitUntil("there is a world round them", ctx -> ctx.mc().level.hasChunkAt(ctx.requirePlayer().blockPosition()));
        s.screenshot("called_out_of_sight");
        s.server("back", sc -> {
            Vec3 middle = sc.get(FLOOR);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 60, 180, 0);
        });
        s.waitUntilServer("the arena is loaded again", sc -> !ColossusStagehand.arenas(sc).isEmpty());
    }

    private static void losesTheArena(ScenarioBuilder s) {
        clings(s);
        s.server("the arena goes", sc -> {
            var arena = ColossusStagehand.arena(sc);
            sc.put(FLOOR, arena.origin());
            sc.player().setHealth(sc.player().getMaxHealth());
            sc.check("high up", sc.player().getY() - arena.origin().y > 12);
            sc.server().getCommands().performPrefixedCommand(
                    sc.server().createCommandSourceStack(), "kill " + arena.hostEntity().getStringUUID());
        });
        out(s, Parts.CLING);
        s.screenshot("falls");
        s.step("let go", ctx -> ColossusStagehand.hold("key.use", false));
        s.waitUntil("down", ctx -> ctx.requirePlayer().onGround()
                && ctx.requirePlayer().getY() - ctx.<Vec3>get(FLOOR).y < 1);
        s.ticks(5).checkServer("unhurt", sc -> sc.player().getHealth() == sc.player().getMaxHealth());
        s.server("ten blocks up, with no arena", sc -> {
            Vec3 at = sc.player().position();
            sc.player().connection.teleport(at.x, at.y + 10, at.z, 180, 0);
        });
        s.waitUntilServer("this fall hurts", sc -> sc.player().getHealth() < sc.player().getMaxHealth());
    }

    /** On the giant's back, hanging on tight while it shakes. */
    private static void clings(ScenarioBuilder s) {
        s.server("in, and it stands", sc -> {
            var arena = ColossusStagehand.arena(sc);
            arena.thinkWith(Drill.doing(0f, "idle"));
            sc.player().connection.teleport(arena.origin().x, arena.origin().y, arena.origin().z + 30, 180, 0);
        });
        s.waitUntil("the kit is on", ctx -> ColossusStagehand.mover() != null && ColossusStagehand.mover().arena() != null);
        s.waitMs(1200).server("onto its shoulder blade", sc -> Drill.ontoBlade(ColossusStagehand.arena(sc), sc.player()));
        s.waitUntil("stands on it", ctx -> ColossusStagehand.mover().climb().phase == Climb.Phase.STAND);
        s.step("towards its back", ctx -> {
            ColossusStagehand.look(ColossusRideScenario.facing(), 0f);
            ColossusStagehand.hold("key.forward", true);
        });
        s.waitUntil("grips", ctx -> ColossusStagehand.mover().climb().phase == Climb.Phase.CLIMB);
        s.step("hang on", ctx -> {
            ColossusStagehand.hold("key.forward", false);
            ColossusStagehand.hold("key.use", true);
        });
        s.server("it shakes", sc -> ColossusStagehand.arena(sc).thinkWith(Drill.doing(0f, "shake", "idle")));
        s.waitUntil("clings to it", ctx -> Meter.holds(ctx.requirePlayer(), Parts.CLING));
    }

    /** Waits until the kit is off; half a second later the clip that held the arms up is over too. */
    private static void out(ScenarioBuilder s, String clip) {
        s.waitUntil("the kit is off", ctx -> ColossusStagehand.mover() == null);
        s.ticks(10).check("the arms are down", ctx -> !Meter.holds(ctx.requirePlayer(), clip));
    }
}
