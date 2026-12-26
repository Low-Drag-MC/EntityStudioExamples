package com.lowdragmc.esexamples.ai_playground.band.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.StageRoom;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Two who play in one show of a dedicated server, each at a level of their own. A asks for it and plays well, B joins in and
 * misses every second note; both hear the song at the same time, see each other's points, and it goes on when B leaves. B
 * goes far away, comes back in the middle of the song and hears it where it is; and once more, to A being booed.
 */
@LDLRegister(
        name = "es_examples_mp_band",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class BandMpScenario implements MPScenario {

    private static final String LEAD = "A";
    private static final String GUEST = "B";
    /** The stage's place, on the flat world's grass, which tops out at -61. */
    private static final Vec3 MIDDLE = new Vec3(60.5, -60, 60.5);

    /** So far off that nothing is known of the stage. */
    private static final double FAR = 400;
    /** Not in the head of who stands there already. */
    private static final double BESIDE = 1.5;

    @Nullable
    private volatile StudioEntity shell;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(LEAD, GUEST).tags("es_examples", "band").scenarioTimeoutMs(300_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("a stage, and both before it", sc -> {
            ServerLevel level = sc.server().overworld();
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(MIDDLE.x, MIDDLE.y, MIDDLE.z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(StageRoom.STAGE);
            shell = made;
            ESLevelRuntime.tick(made);
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.ADVENTURE);
                put(player, player == sc.player(GUEST) ? BESIDE : 0);
            }
        });
        s.allClients("the stage is shown", b -> b.timeoutMs(40_000).waitUntil("a stage", ctx -> BandMpClient.stage() != null));
        s.serverSettle(20);
        s.client(LEAD, "asks for a show", b -> b.step("ask", ctx -> BandMpClient.begins(0, Level.NORMAL)));
        s.allClients("both see it open", b -> b.waitUntil("opening", ctx -> BandMpClient.stage().phase() == Phase.OPENING));
        s.client(GUEST, "joins in", b -> b.step("ask", ctx -> BandMpClient.joins(Level.HARD)));
        s.allClients("both are in it", b -> b.waitUntil("two", ctx -> BandMpClient.stage().players().size() == 2)
                .check("each at their level", ctx -> BandMpClient.me(ctx).level() != BandMpClient.other(ctx).level()));
        s.client(LEAD, "plays well", b -> b.step("play", ctx -> BandMpClient.plays(0)));
        s.client(GUEST, "plays half", b -> b.step("play", ctx -> BandMpClient.plays(0.5)));
        s.allClients("both hear the same", b -> b.timeoutMs(60_000).waitUntil("the 14th second", ctx -> BandMpClient.time() > 14)
                .check("at the same time", ctx -> BandMpClient.off(ctx) < 0.25));
        s.allClients("both see all points", b -> b.waitUntil(
                "points", ctx -> BandMpClient.me(ctx).score() > 500 && BandMpClient.other(ctx).score() > 500));
        s.client(LEAD, "is ahead", b -> b.check("a longer row", ctx -> BandMpClient.me(ctx).longest() > BandMpClient.other(ctx).longest())
                .screenshot("together"));
        s.client(GUEST, "goes", b -> b.step("leave", BandMpClient::stops));
        s.client(LEAD, "plays on alone", b -> b.waitUntil("the other is gone", ctx -> BandMpClient.other(ctx).hasLeft())
                .waitMs(1500)
                .check("the song goes on", ctx -> BandMpClient.stage().phase() == Phase.PLAYING && !BandMpClient.me(ctx).hasLeft())
                .screenshot("alone"));
        s.client(GUEST, "watches", b -> b.check("the show is still seen", ctx -> BandMpClient.stage().phase() == Phase.PLAYING && ctx.mc().screen == null)
                .screenshot("watching"));
        s.server("the guest goes far away", sc -> put(sc.player(GUEST), FAR));
        s.client(GUEST, "sees no stage there", b -> b.timeoutMs(20_000).waitUntil("no stage", ctx -> BandMpClient.stage() == null));
        s.server("and comes back", sc -> put(sc.player(GUEST), BESIDE));
        s.client(GUEST, "comes into the middle of the song", b -> b.timeoutMs(20_000).waitUntil("a song", ctx -> BandMpClient.plays())
                .check("before an open shell by night", BandMpClient::isInFullSwing)
                .waitMs(2500)
                .check("where it is", ctx -> BandMpClient.stage().phase() == Phase.PLAYING && BandMpClient.off(ctx) < 0.25)
                .screenshot("back"));
        s.client(LEAD, "goes too", b -> b.step("leave", BandMpClient::stops));
        s.allClients("the show is over", b -> b.waitUntil("over", ctx -> BandMpClient.stage().phase() == Phase.OPEN));
        // the tomatoes come much sooner than the bows, and who comes to either is shown them the same way
        s.server("the guest goes away again", sc -> put(sc.player(GUEST), FAR));
        s.client(GUEST, "sees no stage again", b -> b.timeoutMs(20_000).waitUntil("no stage", ctx -> BandMpClient.stage() == null));
        s.client(LEAD, "asks for another and plays nothing", b -> b.step("ask", ctx -> BandMpClient.begins(0, Level.HARD))
                .timeoutMs(60_000).waitUntil("they have enough", ctx -> BandMpClient.stage().phase() == Phase.BOOED));
        s.server("the guest comes to that", sc -> put(sc.player(GUEST), BESIDE));
        s.client(GUEST, "comes to the tomatoes", b -> b.timeoutMs(6_000).waitUntil("a stage", ctx -> BandMpClient.stage() != null)
                .check("while they fly", ctx -> BandMpClient.stage().phase() == Phase.BOOED)
                .check("before an open shell by night", BandMpClient::isInFullSwing)
                .waitMs(600)
                .screenshot("booed"));
        s.allClients("that is over too", b -> b.timeoutMs(15_000).waitUntil("over", ctx -> BandMpClient.stage().phase() == Phase.OPEN));
        s.server("take the stage away", sc -> shell.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> BandMpClient.stage() == null));
    }

    /** Before the stage and facing it, or {@code off} blocks beside that. */
    private void put(ServerPlayer player, double off) {
        StageComponent stage = Objects.requireNonNull(ESEntityRuntime.find(shell, StageComponent.class));
        Vec3 raft = stage.place().world(StageRoom.RAFT);
        player.teleportTo(player.serverLevel(), raft.x + off, raft.y + 0.1, raft.z, 180f, 0f);
    }
}
