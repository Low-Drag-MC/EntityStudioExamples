package com.lowdragmc.esexamples.fishing.test.mp;

import com.lowdragmc.esexamples.fishing.Chart;
import com.lowdragmc.esexamples.fishing.FishingAct;
import com.lowdragmc.esexamples.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.fishing.client.SeaView;
import com.lowdragmc.esexamples.fishing.client.Sight;
import com.lowdragmc.esexamples.fishing.dev.Meter;
import com.lowdragmc.esexamples.fishing.dev.Pilot;
import com.lowdragmc.esexamples.fishing.dev.SlowLine;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The client's half of {@link FishingMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class FishingMpClient {

    private FishingMpClient() {}

    @Nullable
    static SeaView view() {
        return SeaView.any();
    }

    static void ask(Action action, int number, float much) {
        PacketDistributor.sendToServer(new FishingAct(view().bottle().hostEntity().getId(), action, number, much));
    }

    static boolean sails() {
        return SeaView.mine() != null && SeaView.mine().me() != null && SeaView.mine().knows();
    }

    /** Whether this client's player sits there. */
    static boolean sits(TestContext ctx, int boat, int seat) {
        Chart.Sailor me = sails() ? SeaView.mine().me() : null;
        return me != null && me.boat() == boat && me.seat() == seat && ctx.requirePlayer().isPassenger();
    }

    @Nullable
    static Player other(TestContext ctx) {
        return ctx.mc().level.players().stream().filter(player -> player != ctx.mc().player).findFirst().orElse(null);
    }

    static void walks(TestContext ctx, boolean ahead, boolean left) {
        ctx.mc().options.keyUp.setDown(ahead);
        ctx.mc().options.keyLeft.setDown(left);
    }

    static void slow(int trip, int jitter) {
        SlowLine.set(trip, jitter);
    }

    static void measure(String name, Player player, int boat) {
        Meter.start(name, player, boat);
    }

    static void measured() {
        Meter.stop();
    }

    static void look(TestContext ctx, Vector3f at) {
        Vec3 way = view().place().level(at).subtract(ctx.requirePlayer().getEyePosition());
        ctx.requirePlayer().setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        ctx.requirePlayer().setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    /** At the other one. */
    static void lookAtOther(TestContext ctx) {
        look(ctx, view().place().rules(other(ctx).getEyePosition()).sub(0f, 0.4f, 0f));
    }

    static void behind(TestContext ctx, boolean on) {
        ctx.mc().options.setCameraType(on ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
    }

    static void plays(TestContext ctx, String name) {
        Pilot.start(ctx, 1, line -> System.out.println("PILOT " + name + " " + line));
    }

    static void rests() {
        Pilot.stop();
    }

    static boolean seesACatch() {
        return Sight.fishes() && Sight.admires();
    }

    static Vector3f boat(int boat) {
        return view().boat(boat, 1f);
    }
}
