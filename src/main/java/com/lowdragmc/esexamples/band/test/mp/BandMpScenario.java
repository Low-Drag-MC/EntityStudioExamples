package com.lowdragmc.esexamples.band.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.band.Place;
import com.lowdragmc.esexamples.band.StageComponent.Phase;
import com.lowdragmc.esexamples.band.StageRoom;
import com.lowdragmc.esexamples.band.rules.Level;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Two who play in one show of a dedicated server, each at a level of their own. A asks for it and plays well, B joins in and
 * misses every second note; both hear the song at the same time, see each other's points, and it goes on when B leaves.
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
            Vec3 raft = new Place(MIDDLE, new org.joml.Quaternionf()).world(StageRoom.RAFT);
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.ADVENTURE);
                player.teleportTo(level, raft.x, raft.y + 0.1, raft.z, 0f, 0f);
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
        s.client(LEAD, "goes too", b -> b.step("leave", BandMpClient::stops));
        s.allClients("the show is over", b -> b.waitUntil("over", ctx -> BandMpClient.stage().phase() == Phase.OPEN));
        s.server("take the stage away", sc -> shell.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> BandMpClient.stage() == null));
    }
}
