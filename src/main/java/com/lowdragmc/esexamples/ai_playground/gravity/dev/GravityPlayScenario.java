package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.clientArena;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.place;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.stands;
import static com.lowdragmc.esexamples.ai_playground.gravity.dev.GravityStagehand.up;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Aim;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.esexamples.ai_playground.gravity.test.Footing;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Goes into the room and turns it onto each of its sides by shooting, as a player does, and walks on every one. */
@LDLRegisterClient(
        name = "es_examples_gravity_turns",
        group = "es_examples",
        registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public class GravityPlayScenario implements UIScenario {

    private static final String BEFORE = "gravity.before";
    private static final String VIEWS = "gravity.views";

    /** The picture from frame to frame while it turns. */
    private static final class Views {

        private static final float SPAN = 0.05f;

        private final Quaternionf last = new Quaternionf();
        private long at;
        private int frames;
        private float seconds;
        /** Degrees in all, and the most a second over {@link #SPAN}: frames alone are too uneven to tell. */
        private float turned;
        private float fastest;
        private float spanTurned;
        private float spanSeconds;

        float see(TestContext ctx) {
            Quaternionf now = ctx.mc().gameRenderer.getMainCamera().rotation();
            long time = System.nanoTime();
            if (at != 0) {
                float angle = (float) Math.toDegrees(new Quaternionf(last).difference(now).angle());
                angle = Math.min(angle, 360 - angle);
                float since = (time - at) / 1e9f;
                seconds += since;
                turned += angle;
                spanTurned += angle;
                spanSeconds += since;
                if (spanSeconds >= SPAN) {
                    fastest = Math.max(fastest, spanTurned / spanSeconds);
                    spanTurned = 0;
                    spanSeconds = 0;
                }
                frames++;
            }
            at = time;
            last.set(now);
            return turned;
        }

        @Override
        public String toString() {
            return turned + " degrees in " + frames + " frames, at most " + fastest + " a second";
        }
    }

    @Override
    public void configure(ScenarioOptions options) {
        options.tags("es_examples", "world", "gravity")
                .scenarioTimeoutMs(300_000)
                .defaultSettleMs(0)
                .settleAfterAssertions(false);
    }

    @Override
    public void define(ScenarioBuilder s) {
        GravityStagehand.room(s);
        s.screenshot("outside");
        GravityStagehand.enter(s);
        s.server("nothing comes yet", sc -> GravityStagehand.round(sc).match().stop());
        s.waitUntil("standing on the floor", ctx -> stands(ctx.requirePlayer())).waitMs(1500).screenshot("floor");
        fromOutside(s, CameraType.THIRD_PERSON_FRONT, "floor_from_ahead");

        for (Side side : new Side[] {Side.CEILING, Side.EAST, Side.WEST, Side.NORTH, Side.SOUTH, Side.FLOOR}) {
            String name = side.name().toLowerCase();
            GravityStagehand.turnTo(s, side);
            s.step("where it looks", ctx -> {
                Camera camera = ctx.mc().gameRenderer.getMainCamera();
                ctx.put(BEFORE, Aim.after(camera.getLookVector(), camera.getUpVector(), side.up(), Aim.STEEPEST));
                ctx.put(VIEWS, new Views());
            });
            s.waitUntil(side + " is up on the server's word", ctx -> {
                ctx.<Views>get(VIEWS).see(ctx);
                return up(ctx.requirePlayer()).dot(side.up()) > 0.999f;
            });
            s.waitUntil("a part of the way", ctx -> ctx.<Views>get(VIEWS).see(ctx) > 25 || ctx.<Views>get(VIEWS).seconds > 0.4f);
            s.screenshot(name + "_turning");
            s.waitUntil("over", ctx -> {
                ctx.<Views>get(VIEWS).see(ctx);
                return ctx.mc().gameRenderer.getMainCamera().getUpVector().dot(side.up()) > 0.8f;
            });
            s.check("the view came over without a jump", ctx -> {
                Views views = ctx.get(VIEWS);
                ctx.log(views.toString());
                return views.fastest < 1000;
            });
            s.timeoutMs(10_000).waitUntil("on its feet on " + side, ctx -> stands(ctx.requirePlayer())
                    && Footing.isAt(place(ctx), side));
            s.ticks(12).check("the aim was kept, as far as a neck goes", ctx -> {
                Vector3f way = ctx.mc().gameRenderer.getMainCamera().getLookVector();
                float off = (float) Math.toDegrees(way.angle(ctx.<Vector3f>get(BEFORE)));
                ctx.log("off by " + off + " degrees, " + way + " and not " + ctx.<Vector3f>get(BEFORE));
                return off < 3;
            });
            s.check("upright in the picture on " + side, ctx -> {
                Vector3f shown = ctx.mc().gameRenderer.getMainCamera().getUpVector();
                ctx.log("the picture's up " + shown + ", feet " + Room.over(side, place(ctx)) + " over it, at " + place(ctx));
                return shown.dot(side.up()) > 0.6f;
            });
            s.checkServer("the server has them on " + side + " too", sc -> {
                Vector3d at = GravityStagehand.inRoom(GravityStagehand.arena(sc), sc.player());
                sc.put(BEFORE, at);
                return up(sc.player()).dot(side.up()) > 0.999f && Footing.isAt(at, side) && Room.contains(at, -0.01);
            });
            s.screenshot(name);
            fromOutside(s, CameraType.THIRD_PERSON_BACK, name + "_from_behind");
            s.step("run into the open", ctx -> {
                ctx.put(BEFORE, place(ctx));
                GravityStagehand.lookAt(ctx, open(ctx, side));
                ClientKeys.hold(KeySpec.vanilla("key.forward"), 1f);
            });
            s.ticks(12).step("stop", ctx -> ClientKeys.clearOverrides()).ticks(8);
            s.waitUntil("on its feet still", ctx -> stands(ctx.requirePlayer()));
            s.check("went along " + side, ctx -> {
                double went = place(ctx).distance(ctx.<Vector3d>get(BEFORE));
                ctx.log("went " + went + " to " + place(ctx));
                return went > 2 && Footing.isAt(place(ctx), side);
            });
        }
        s.server("a crate before them", sc -> {
            Vector3d at = GravityStagehand.inRoom(GravityStagehand.arena(sc), sc.player());
            Vector3d way = new Vector3d(Room.on(Side.FLOOR, 4, -4, 0)).sub(at).normalize(5);
            GravityStagehand.round(sc).spawn(
                    GravityExample.CRATE, GravityStagehand.arena(sc).toLevel(at.add(way.x, 1, way.z)), tree -> {});
        });
        GravityStagehand.take(s, Weapon.TETHER);
        s.ticks(15).step("look at the nearest", ctx -> GravityStagehand.lookAt(ctx, Mark.in(clientArena(ctx)).stream()
                .filter(LooseComponent.class::isInstance)
                .map(mark -> clientArena(ctx).toRoom(((LooseComponent) mark).feet()))
                .min(Comparator.comparingDouble(at -> at.distance(place(ctx))))
                .orElseThrow())).ticks(2);
        GravityStagehand.shoot(s);
        s.timeoutMs(5_000).waitUntil("the tether holds it", ctx -> GravityStagehand.kit(ctx).holding() != null);
        s.timeoutMs(1_000).waitUntil("turned about on the spot, the body faces the aim too", ctx ->
                Mth.degreesDifferenceAbs(ctx.requirePlayer().yBodyRot, ctx.requirePlayer().getYRot()) < 5);
        s.ticks(3).screenshot("tether_takes").ticks(20).screenshot("tether_holds");
        fromOutside(s, CameraType.THIRD_PERSON_BACK, "tether_from_behind");
        fromOutside(s, CameraType.THIRD_PERSON_FRONT, "tether_from_ahead");
        s.check("still in the room, which is where it was", ctx -> clientArena(ctx) != null);

        s.step("go out", ctx -> ClientKeys.hold(KeySpec.raw("key.keyboard.x"), 1f));
        s.ticks(2).step("let go", ctx -> ClientKeys.clearOverrides());
        s.waitUntil("outside, as before", ctx -> GravityStagehand.kit(ctx) == null
                && !Room.contains(place(ctx), -0.5)
                && ctx.requirePlayer().onGround());
        s.waitMs(500).screenshot("left");
        s.checkServer("nothing of the game is left", sc -> GravityStagehand.arena(sc).roundOrNull() == null);
        s.teardown("keys", ctx -> ClientKeys.clearOverrides());
        s.teardownServer("the room", sc -> sc.<Entity>get(GravityStagehand.ARENA).discard());
    }

    /** Where to run on {@code side}: the way with the fewest crates before their feet. */
    private static Vector3d open(TestContext ctx, Side side) {
        Vector3d from = place(ctx);
        List<Vector3d> loose = Mark.in(clientArena(ctx)).stream()
                .filter(LooseComponent.class::isInstance)
                .map(mark -> clientArena(ctx).toRoom(((LooseComponent) mark).feet()))
                .toList();
        return Stream.of(new int[] {4, 4}, new int[] {-4, 4}, new int[] {4, -4}, new int[] {-4, -4})
                .map(at -> new Vector3d(Room.on(side, at[0], at[1], 1)))
                .max(Comparator.comparingDouble(to -> {
                    Vector3d ahead = new Vector3d(to).sub(from).normalize(2.5).add(from);
                    return loose.stream().mapToDouble(ahead::distance).min().orElse(99);
                }))
                .orElseThrow();
    }

    /** The player's own body, as they see it from outside. */
    private static void fromOutside(ScenarioBuilder s, CameraType from, String name) {
        s.step("from outside", ctx -> ctx.mc().options.setCameraType(from));
        s.ticks(5).screenshot(name);
        s.step("from the eyes again", ctx -> ctx.mc().options.setCameraType(CameraType.FIRST_PERSON)).ticks(2);
    }
}
