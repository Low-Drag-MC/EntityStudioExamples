package com.lowdragmc.esexamples.ai_playground.gravity.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.Round;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.esexamples.ai_playground.gravity.test.Footing;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Two players in one room of a dedicated server: both go in, each turns it for both, and each sees the other stand and
 * run on the new floor where the server has them. Then a foe that both see alike, killed by one for both. And one who is
 * down goes out and in again, and is down until the next wave.
 */
@LDLRegister(
        name = "es_examples_mp_gravity",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class GravityMpScenario implements MPScenario {

    private static final String A = "A";
    private static final String B = "B";
    private static final Vec3 AT = new Vec3(40.5, -60, 40.5);

    @Nullable
    private volatile StudioEntity room;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(A, B).tags("es_examples", "gravity").scenarioTimeoutMs(300_000);
    }

    // no method references to the client's class: the server would have to load it for them
    @Override
    public void define(MPScenarioBuilder s) {
        s.server("a room, and both before it", sc -> {
            room = StudioEntities.spawn(
                    sc.server().overworld(), GravityExample.ARENA, AT, new Quaternionf(), StudioEntities.Options.DEFAULT, null);
            sc.check("a room", room != null);
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
                double x = player == sc.player(A) ? -2 : 2;
                player.teleportTo(sc.server().overworld(), AT.x + x, AT.y, AT.z + Room.HALF + 3, 180f, 0f);
            }
        });
        s.serverSettle(20);
        for (String who : new String[] {A, B}) {
            s.client(who, who + " goes in", b -> GravityMpClient.enter(b));
        }
        s.server("both are in it", sc -> {
            sc.check("two kits", round().kits().size() == 2);
            round().match().stop();
        });
        s.serverSettle(20);
        s.client(A, "A steps aside", b -> GravityMpClient.runTo(b, new Vector3d(-6, 1, 5), 14));
        turn(s, A, B, Side.CEILING);
        turn(s, B, A, Side.WEST);
        turn(s, A, B, Side.FLOOR);

        s.server("a walker between them", sc -> {
            round().enter(FoeKind.WALKER);
            Entity foe = round().foes().getFirst().hostEntity();
            Vector3d at = arena().toLevel(new Vector3d(0, 0.05, -3));
            foe.moveTo(at.x, at.y, at.z);
        });
        s.allClients("it is there for both", b -> b.timeoutMs(10_000).waitUntil("a foe", ctx -> GravityMpClient.foe(ctx) != null));
        s.client(A, "A shoots it", b -> GravityMpClient.killIt(b, Weapon.PULSE));
        s.serverWaitUntil("dead", sc -> round().foes().isEmpty());
        s.allClients("for both", b -> b.timeoutMs(5_000).waitUntil("no foe", ctx -> GravityMpClient.foe(ctx) == null));

        s.server("a game, for nobody is hurt without one", sc -> round().startOver());
        s.serverSettle(5);
        s.server("A falls", sc -> round().kits().stream()
                .filter(kit -> kit.hostEntity() == sc.player(A))
                .forEach(kit -> kit.hurt(500, new Vector3d(Room.MIDDLE_AT))));
        s.client(B, "B sees them down, and plays on", b -> b.timeoutMs(5_000)
                .waitUntil("down", ctx -> !GravityMpClient.other(ctx).isUp())
                .check("B is up", ctx -> GravityMpClient.own(ctx).isUp()));

        s.client(A, "A goes out", b -> GravityMpClient.leave(b));
        s.client(A, "and in again", b -> GravityMpClient.enter(b));
        s.server("no more foes, or they might have B before that is looked at", sc -> {
            sc.check("the same game", round().match().phase().isPlaying());
            round().match().stop();
        });
        Vector3d ahead = new Vector3d(-5, 1, -3);
        s.client(A, "A is down as before", b -> GravityMpClient.triesToRun(b, ahead, false));
        s.client(B, "B sees them down", b -> GravityMpClient.seesThemDown(b));
        s.server("the next wave is near", sc -> round().ready(2));
        s.client(A, "A is up", b -> GravityMpClient.triesToRun(b, ahead, true));

        s.client(A, "A leaves", b -> GravityMpClient.leave(b));
        s.server("B is in it yet", sc -> sc.check("one kit", round().kits().size() == 1));
        s.client(B, "B leaves", b -> GravityMpClient.leave(b));
        s.serverWaitUntil("nobody plays", sc -> arena().roundOrNull() == null);
        s.server("nothing is left", sc -> sc.check("nothing lies about", Mark.in(arena()).isEmpty()));
        s.teardownAllClients("keys", b -> GravityMpClient.letGo(b));
        s.teardownServer("the room", sc -> {
            if (room != null) {
                room.discard();
            }
        });
    }

    /** {@code who} shoots a panel of {@code side}; both stand on it, and both see the other run there. */
    private void turn(MPScenarioBuilder s, String who, String other, Side side) {
        s.serverWaitUntil("the panels are lit", sc -> round().isCharged());
        s.client(who, who + " turns the room to " + side, b -> GravityMpClient.turnTo(b, side));
        s.serverWaitUntil("both stand on " + side, sc -> sc.players().stream().allMatch(player -> stands(player, side)));
        s.serverSettle(20);
        for (String one : new String[] {who, other}) {
            String two = one.equals(who) ? other : who;
            s.client(one, one + " is on it, and sees " + two + " on it", b -> GravityMpClient.bothOn(b, side));
        }
        s.client(who, who + " runs", b -> GravityMpClient.runTo(b, new Vector3d(Room.on(side, -3, 4, 1)), 12));
        s.serverSettle(10);
        s.fetch("place", "where the server has " + who, double[].class, sc -> {
            Vector3d at = arena().toRoom(Mark.over(sc.player(who), 0));
            return new double[] {at.x, at.y, at.z};
        });
        s.client(who, who + " is where the server has them", b -> GravityMpClient.at(b, true));
        s.client(other, other + " sees them there", b -> GravityMpClient.at(b, false));
    }

    private ArenaComponent arena() {
        return ESEntityRuntime.find(room, ArenaComponent.class);
    }

    private Round round() {
        return arena().round();
    }

    private boolean stands(ServerPlayer player, Side side) {
        MovementComponent mover = ESEntityRuntime.drivingMover(player);
        return mover != null
                && mover.upDirection(new Vector3f()).dot(side.up()) > 0.999f
                && player.onGround()
                && Footing.isAt(arena().toRoom(Mark.over(player, 0)), side);
    }
}
