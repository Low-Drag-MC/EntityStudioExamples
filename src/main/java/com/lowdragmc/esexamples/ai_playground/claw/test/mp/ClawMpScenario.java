package com.lowdragmc.esexamples.ai_playground.claw.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyBody;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Two at one machine of a dedicated server, 100 ms away from both. A plays a try and B watches it; then the levers are B's
 * and A shoves the glass; both see the same heap. Then A throws a toy to B, who puts it on the shelf.
 */
@LDLRegister(
        name = "es_examples_mp_claw",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class ClawMpScenario implements MPScenario {

    private static final String PLAYS = "A";
    private static final String WATCHES = "B";
    private static final Vec3 MIDDLE = new Vec3(80.5, -40, 40.5);
    private static final Vector3f BESIDE = new Vector3f(1.0f, ClawRoom.GROUND, 2.2f);
    private static final Vector3f CATCHES = new Vector3f(1.9f, ClawRoom.GROUND, 5.0f);

    @Nullable
    private volatile StudioEntity house;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(PLAYS, WATCHES).tags("es_examples", "claw").scenarioTimeoutMs(300_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("an arcade, and both in it", sc -> {
            ServerLevel level = sc.server().overworld();
            BlockPos floor = BlockPos.containing(MIDDLE).below();
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-10, 0, -10), floor.offset(10, 0, 10))) {
                level.setBlock(at, Blocks.GRAY_CONCRETE.defaultBlockState(), 2);
            }
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(MIDDLE.x, MIDDLE.y, MIDDLE.z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(ClawRoom.ARCADE);
            house = made;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
                player.teleportTo(level, MIDDLE.x, MIDDLE.y + 0.1, MIDDLE.z + 6, 180f, 0f);
            }
        });
        s.allClients("a line of 100 ms", b -> b.networkDelay(45, 10));
        s.allClients("the arcade is shown", b -> b.timeoutMs(20_000).waitUntil("a stage", ctx -> ClawMpClient.arcade() != null)
                .timeoutMs(20_000).waitUntil("with its toys", ctx -> ClawMpClient.stage().toys().size() == Arcade.HEAP));
        s.timeoutMs(20_000).serverWaitUntil("they lie still", sc -> arcade().arcade().isAsleep());
        s.server("both step up", sc -> {
            put(sc.player(PLAYS), new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
            put(sc.player(WATCHES), BESIDE, new Vector3f(0f, 1.6f, 0f));
        });
        s.serverSettle(10);
        s.client(PLAYS, "takes the levers", b -> b.step("use", ClawMpClient::uses)
                .waitUntil("theirs", ctx -> ClawMpClient.isAtMachine(ctx) && ClawMpClient.stage().isDriver()));
        s.client(WATCHES, "waits behind them", b -> b.step("use", ClawMpClient::uses)
                .waitUntil("in the line", ctx -> ClawMpClient.isAtMachine(ctx) && !ClawMpClient.stage().isDriver()
                        && ClawMpClient.arcade().line().contains(ClawMpClient.self(ctx))));
        s.allClients("a try", b -> b.timeoutMs(60_000).waitUntil("one plays, one watches", ctx -> PLAYS.equals(ctx.role())
                ? ClawMpClient.playsATry(ctx) : ClawMpClient.watchesATry()));
        s.client(WATCHES, "has seen it all", b -> b.check("each part of it, and the claw far from home", ctx -> ClawMpClient.sawItAll())
                .waitUntil("now the levers are theirs", ctx -> ClawMpClient.stage().isDriver()).screenshot("my_turn"));
        s.client(PLAYS, "is behind them", b -> b.check("in the line", ctx -> !ClawMpClient.stage().isDriver()
                && ClawMpClient.arcade().line().contains(ClawMpClient.self(ctx))).screenshot("their_turn"));

        s.client(PLAYS, "shoves the machine", b -> b.key(GLFW.GLFW_KEY_F).waitUntil("it shakes", ctx -> ClawMpClient.arcade().tilt() > 0.2f));
        s.client(WATCHES, "feels it", b -> b.check("it shakes here too", ctx -> ClawMpClient.arcade().tilt() > 0f));
        s.timeoutMs(30_000).serverWaitUntil("the heap lies still again", sc -> arcade().arcade().isAsleep());
        s.fetch("heap", "where the server's toys are", String.class, sc -> heap());
        s.allClients("the same heap", b -> b.waitMs(600).check("not a hair's breadth off", ctx -> ClawMpClient.differs(ctx.get("heap")) < 0.001f)
                .step("how far", ctx -> ctx.log("toys differ by " + ClawMpClient.differs(ctx.get("heap")) + " at the most")));

        s.allClients("away from the machine", b -> b.key(GLFW.GLFW_KEY_E).waitUntil("away", ctx -> !ClawMpClient.isAtMachine(ctx)));
        s.server("a frog, and room to throw it", sc -> {
            arcade().prizes().forEach(prize -> prize.remove());
            arcade().arcade().gives(ToyTable.kind("frog"));
            put(sc.player(PLAYS), new Vector3f(0.6f, ClawRoom.GROUND, 2.6f), new Vector3f(-0.5f, 0.3f, 1.8f));
            put(sc.player(WATCHES), CATCHES, new Vector3f(0f, 1.6f, 0f));
        });
        s.serverSettle(60);
        s.client(PLAYS, "takes it", b -> b.waitUntil("there it is", ctx -> ClawMpClient.prize() != null)
                .step("look", ClawMpClient::looksAtPrize).ticks(3).step("use", ClawMpClient::uses)
                .waitUntil("in their arms", ctx -> ClawMpClient.prize().holder() == ClawMpClient.self(ctx)));
        s.client(WATCHES, "sees who has it", b -> b.waitUntil("in the other's arms", ctx -> ClawMpClient.prize().holder() >= 0
                && ClawMpClient.prize().holder() != ClawMpClient.self(ctx)).step("look", ClawMpClient::looksAtOther).waitMs(500).screenshot("carries_it"));
        s.client(PLAYS, "throws it", b -> b.step("look", ClawMpClient::looksAtOther).ticks(3).step("throw", ClawMpClient::throwsIt)
                .waitUntil("caught", ctx -> ClawMpClient.prize().holder() >= 0 && ClawMpClient.prize().holder() != ClawMpClient.self(ctx))
                .waitMs(400).screenshot("caught"));
        s.server("before the shelf", sc -> put(sc.player(WATCHES), new Vector3f(2.3f, ClawRoom.GROUND, 1.1f), new Vector3f(ClawRoom.SHELF)));
        s.serverSettle(10);
        s.client(WATCHES, "puts it there", b -> b.step("look", ctx -> ClawMpClient.looksAt(ctx, new Vector3f(ClawRoom.SHELF))).ticks(3)
                .step("use", ClawMpClient::uses).waitUntil("it stands", ctx -> ClawMpClient.arcade().round().standing() == 1));
        s.client(PLAYS, "sees it there", b -> b.waitUntil("it stands", ctx -> ClawMpClient.arcade().round().stands(ToyTable.kind("frog"))));
        s.server("what it cost", sc -> sc.log("sent " + arcade().sent() + " bytes to each in " + arcade().hostEntity().tickCount / 20 + " s"));

        s.server("take the arcade away", sc -> {
            arcade().prizes().forEach(prize -> prize.remove());
            house.discard();
        });
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> ClawMpClient.arcade() == null));
        s.teardownServer("take the arcade away", sc -> {
            if (house != null) {
                house.discard();
            }
        });
    }

    /** Each toy's number and place. */
    private String heap() {
        return arcade().arcade().cabinet.toys().stream().map(ClawMpScenario::told).collect(Collectors.joining(";"));
    }

    private static String told(ToyBody toy) {
        Vector3d at = toy.position(0, new Vector3d());
        return toy.id + " " + at.x + " " + at.y + " " + at.z;
    }

    private void put(ServerPlayer player, Vector3f at, Vector3f looksAt) {
        Vec3 to = arcade().place().world(at);
        Vec3 way = arcade().place().world(looksAt).subtract(to.add(0, player.getEyeHeight(), 0));
        player.teleportTo(player.serverLevel(), to.x, to.y, to.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    @Nullable
    private ClawComponent arcade() {
        StudioEntity made = house;
        return made == null ? null : ESEntityRuntime.find(made, ClawComponent.class);
    }
}
