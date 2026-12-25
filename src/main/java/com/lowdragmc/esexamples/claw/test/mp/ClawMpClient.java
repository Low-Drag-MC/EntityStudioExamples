package com.lowdragmc.esexamples.claw.test.mp;

import com.lowdragmc.esexamples.claw.ClawComponent;
import com.lowdragmc.esexamples.claw.PrizeComponent;
import com.lowdragmc.esexamples.claw.client.ClawStage;
import com.lowdragmc.esexamples.claw.dev.ClawGuest;
import com.lowdragmc.esexamples.claw.dev.SlowLine;
import com.lowdragmc.esexamples.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.claw.sim.ToyPose;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** The client's half of {@link ClawMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class ClawMpClient {

    private static final Set<Phase> SEEN = EnumSet.noneOf(Phase.class);
    @Nullable
    private static ClawGuest guest;
    private static float farthest;

    private ClawMpClient() {}

    @Nullable
    static ClawComponent arcade() {
        return ClawStage.shown().isEmpty() ? null : ClawStage.shown().getFirst().arcade();
    }

    static ClawStage stage() {
        return ClawStage.shown().getFirst();
    }

    static boolean isAtMachine(TestContext ctx) {
        return ctx.mc().screen instanceof ModularUIScreen;
    }

    static int self(TestContext ctx) {
        return ctx.requirePlayer().getId();
    }

    /** As for one who plays with a server 100 ms away. */
    static void slow() {
        SlowLine.on(45, 10);
    }

    static void fast() {
        SlowLine.off();
    }

    static void uses(TestContext ctx) {
        KeyMapping.click(ctx.mc().options.keyUse.getKey());
    }

    static void throwsIt(TestContext ctx) {
        KeyMapping.click(ctx.mc().options.keyAttack.getKey());
    }

    /** Plays with the keys until a try is over. */
    static boolean playsATry(TestContext ctx) {
        if (guest == null) {
            guest = new ClawGuest(5, 0.03).quiet();
        }
        int tries = arcade().round().tries();
        if (guest.plays(ctx, stage -> tries > 0 && stage.phase() == Phase.IDLE && !SEEN.isEmpty())) {
            return true;
        }
        if (tries > 0 && stage().phase() == Phase.CARRY) {
            SEEN.add(Phase.CARRY);
        }
        return false;
    }

    /** Watches another's try until it is over, and keeps what was seen of it. */
    static boolean watchesATry() {
        Phase phase = stage().phase();
        SEEN.add(phase);
        Vector3f at = stage().carriage();
        farthest = Math.max(farthest, (float) Math.hypot(at.x + 0.58f, at.z - 0.58f));
        return SEEN.contains(Phase.OPEN) && phase == Phase.IDLE;
    }

    static boolean sawItAll() {
        return SEEN.containsAll(EnumSet.of(Phase.STEER, Phase.LOWER, Phase.CLOSE, Phase.LIFT, Phase.CARRY, Phase.OPEN)) && farthest > 0.2f;
    }

    /** How far off the toys of the server's heap are from those shown here, at the most; many when one is missing. */
    static float differs(String heap) {
        Map<Integer, Vector3f> theirs = new TreeMap<>();
        for (String each : heap.split(";")) {
            String[] parts = each.split(" ");
            theirs.put(Integer.parseInt(parts[0]), new Vector3f(Float.parseFloat(parts[1]), Float.parseFloat(parts[2]), Float.parseFloat(parts[3])));
        }
        Map<Integer, ToyPose> ours = stage().toys();
        if (!ours.keySet().equals(theirs.keySet())) {
            return 99f;
        }
        float worst = 0f;
        for (Map.Entry<Integer, Vector3f> each : theirs.entrySet()) {
            worst = Math.max(worst, ours.get(each.getKey()).trunk.distance(each.getValue()));
        }
        return worst;
    }

    @Nullable
    static PrizeComponent prize() {
        return arcade().prizes().isEmpty() ? null : arcade().prizes().getFirst();
    }

    static void looksAtPrize(TestContext ctx) {
        ClawGuest.looks(ctx, prize().hostEntity().position());
    }

    static void looksAt(TestContext ctx, Vector3f place) {
        ClawGuest.looks(ctx, arcade().place().world(place));
    }

    static void looksAtOther(TestContext ctx) {
        ctx.level().players().stream().filter(player -> player != ctx.requirePlayer()).findFirst()
                .ifPresent(other -> ClawGuest.looks(ctx, other.position().add(new Vec3(0, 1.5, 0))));
    }
}
