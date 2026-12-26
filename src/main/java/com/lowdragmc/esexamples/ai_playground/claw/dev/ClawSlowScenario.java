package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawStage;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The levers over a line of 100 ms there and back and up to 30 more: the claw answers a key as soon as without it, comes down
 * where the player saw it stop, and nothing jumps as the picture goes over to the server's.
 */
@LDLRegisterClient(
        name = "es_examples_claw_slow",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class ClawSlowScenario implements UIScenario {

    /** Faster than this, blocks a second, neither the claw nor a toy moves by itself; more is a jump of the picture. */
    private static final float FASTEST = 3.5f;

    /** What was seen, a frame at a time. */
    private static final class Eye implements Consumer<RenderFrameEvent.Post> {
        private final Map<Integer, Vector3f> toys = new HashMap<>();
        private Vector3f head;
        private float railWas;
        /** As the frame began, which is when the picture is worked out: drawing it may take long. */
        private long began;
        private long last;
        private int frames;
        private double longest;
        private float worstClaw;
        private float worstToy;
        private String clawAt = "";
        private String toyAt = "";
        private long keyAt;
        private double answeredAfter = -1;
        /** Where the carriage was seen to stand as the claw came down. */
        private Vector3f stood;

        private final Consumer<RenderFrameEvent.Pre> begin = event -> began = System.nanoTime();

        void open() {
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, begin);
            NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, this);
        }

        void close() {
            NeoForge.EVENT_BUS.unregister(begin);
            NeoForge.EVENT_BUS.unregister(this);
        }

        @Override
        public void accept(RenderFrameEvent.Post event) {
            if (ClawStage.shown().isEmpty() || began == 0) {
                return;
            }
            ClawStage stage = ClawStage.shown().getFirst();
            long now = began;
            float seconds = (now - last) / 1e9f;
            Vector3f at = stage.head();
            Vector3f rail = stage.carriage();
            if (head != null) {
                frames++;
                longest = Math.max(longest, seconds);
                float over = at.distance(head) - FASTEST * seconds;
                if (over > worstClaw) {
                    worstClaw = over;
                    clawAt = stage.phase() + " " + at + " from " + head + " in " + seconds;
                }
                for (Map.Entry<Integer, ToyPose> toy : stage.toys().entrySet()) {
                    Vector3f before = toys.get(toy.getKey());
                    Vector3f is = toy.getValue().trunk;
                    if (before != null && is.distance(before) - 2 * FASTEST * seconds > worstToy) {
                        worstToy = is.distance(before) - 2 * FASTEST * seconds;
                        toyAt = stage.phase() + " " + is + " from " + before + " in " + seconds;
                    }
                }
            }
            if (keyAt != 0 && answeredAfter < 0 && Math.abs(rail.x - railWas) > 0.0005f) {
                answeredAfter = (now - keyAt) / 1e6;
            }
            if (stage.phase() == Phase.LOWER && stood == null) {
                stood = rail;
            }
            toys.clear();
            stage.toys().forEach((id, pose) -> toys.put(id, new Vector3f(pose.trunk)));
            railWas = rail.x;
            head = at;
            last = now;
        }
    }

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "claw").scenarioTimeoutMs(300_000).defaultTimeoutMs(20_000).defaultSettleMs(0).settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        ClawStagehand.open(s);
        s.waitMs(7000);
        s.setGameMode(GameType.SURVIVAL);
        ClawStagehand.stand(s, "at the machine", new Vector3f(ClawRoom.DESK), new Vector3f(0f, 1.6f, 0f));
        ClawStagehand.use(s);
        s.awaitScreen(ModularUIScreen.class).waitUntil("the levers are theirs", ctx -> ClawStagehand.stage().isDriver()).waitMs(900);
        aTry(s, "near", 0, 0);
        aTry(s, "far", 50, 0);
        aTry(s, "uneven", 50, 15);
        s.networkDelay(0);
        s.closeScreen().waitMs(900);
        ClawStagehand.gone(s);
    }

    private static void aTry(ScenarioBuilder s, String name, int millis, int uneven) {
        Eye[] eye = new Eye[1];
        s.networkDelay(millis, uneven).waitMs(1500);
        s.step("look on", ctx -> {
            eye[0] = new Eye();
            eye[0].open();
        });
        s.key(GLFW.GLFW_KEY_SPACE).waitUntil("one may steer", ctx -> ClawStagehand.stage().phase() == Phase.STEER).waitMs(300);
        s.step("a key", ctx -> {
            eye[0].keyAt = System.nanoTime();
            ctx.input().keyDown(GLFW.GLFW_KEY_D, 0);
        });
        s.waitMs(700).step("another", ctx -> ctx.input().keyDown(GLFW.GLFW_KEY_W, 0));
        s.waitMs(400).step("let go", ctx -> {
            ctx.input().keyUp(GLFW.GLFW_KEY_D, 0);
            ctx.input().keyUp(GLFW.GLFW_KEY_W, 0);
        });
        s.waitMs(300).key(GLFW.GLFW_KEY_SPACE);
        s.waitUntil("it comes down", ctx -> ClawStagehand.stage().phase() == Phase.LOWER);
        s.waitUntilServer("on the server too", sc -> ClawStagehand.arcade(sc).arcade().program.phase().ordinal() >= Phase.LOWER.ordinal());
        s.serverGet("where it does", "there", sc -> new Vector3f(ClawStagehand.arcade(sc).arcade().cabinet.crane.rail.x, 0f,
                ClawStagehand.arcade(sc).arcade().cabinet.crane.rail.z));
        s.waitUntil("the try is over", ctx -> ClawStagehand.stage().phase() == Phase.IDLE);
        s.step(name + ": what was seen", ctx -> {
            Eye saw = eye[0];
            saw.close();
            Vector3f there = ctx.get("there");
            float off = (float) Math.hypot(there.x - saw.stood.x, there.z - saw.stood.z);
            ctx.log(name + ": " + saw.frames + " frames, the longest " + saw.longest * 1000 + " ms; the key was answered after "
                    + saw.answeredAfter + " ms; the claw stood " + off + " off the server's; the largest jump of the claw "
                    + saw.worstClaw + " (" + saw.clawAt + "), of a toy " + saw.worstToy + " (" + saw.toyAt + ")");
            ctx.check(name + ": the key is answered at once", saw.answeredAfter >= 0 && saw.answeredAfter < 130, "< 130 ms", saw.answeredAfter);
            ctx.check(name + ": it comes down where one saw it stop", off < 0.004f, "< 0.004", off);
            ctx.check(name + ": the claw does not jump", saw.worstClaw < 0.03f, "< 0.03", saw.worstClaw + " " + saw.clawAt);
            ctx.check(name + ": nor does a toy", saw.worstToy < 0.05f, "< 0.05", saw.worstToy + " " + saw.toyAt);
        });
    }
}
