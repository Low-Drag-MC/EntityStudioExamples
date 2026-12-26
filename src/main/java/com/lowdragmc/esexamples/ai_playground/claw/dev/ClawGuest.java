package com.lowdragmc.esexamples.ai_playground.claw.dev;

import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawStage;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Plays the arcade as a guest does, with the keys and the mouse and by what this client shows: steers over a toy, drops the
 * claw, fetches what falls out and carries it to the shelf or the change machine. For scenarios and videos.
 */
public final class ClawGuest {

    private static final Vector3f BEFORE_SHELF = new Vector3f(2.3f, ClawRoom.GROUND, 1.1f);
    private static final Vector3f BEFORE_CHANGER = new Vector3f(-2.3f, ClawRoom.GROUND, 1.1f);
    private static final float ACCELERATION = 3.2f;
    private static final float THERE = 0.025f;

    private final Random random;
    /** How far beside a toy's best place it aims, blocks. */
    private final double error;
    private final Set<String> taken = new HashSet<>();
    private boolean shoots = true;

    private int target = -1;
    private double besideX;
    private double besideZ;
    private long ready;
    private long decided;
    private float lastBeside;
    private boolean clapped;
    private boolean forth;
    private boolean back;
    private boolean left;
    private boolean right;
    private final Vector3f was = new Vector3f();
    private long wasAt;
    private float speedX;
    private float speedZ;
    private int rounds;
    private Round.State lastState = Round.State.PLAYING;
    private long began;

    public ClawGuest(long seed, double error) {
        random = new Random(seed);
        this.error = error;
    }

    /** Takes no pictures of what it does for the first time. */
    public ClawGuest quiet() {
        shoots = false;
        return this;
    }

    /** Rounds it has lost. */
    public int lost() {
        return rounds;
    }

    /** Does the next thing, each time it is called. Returns whether what it plays for is so. */
    public boolean plays(TestContext ctx, Predicate<ClawStage> until) {
        ClawStage stage = ClawStage.shown().getFirst();
        ClawComponent arcade = stage.arcade();
        long now = ctx.level().getGameTime();
        if (began == 0) {
            began = now;
        }
        pictures(ctx, stage);
        if (until.test(stage)) {
            letGo(ctx);
            walks(ctx, false);
            ctx.log("played for " + (now - began) / 1200f + " minutes, " + arcade.round().tries() + " tries, " + arcade.round().wins()
                    + " toys, " + arcade.round().coins() + " coins left, " + rounds + " rounds lost before");
            return true;
        }
        Round.State state = arcade.round().state();
        if (state == Round.State.BROKE && lastState != state) {
            rounds++;
        }
        lastState = state;
        if (ctx.mc().screen instanceof ModularUIScreen) {
            atMachine(ctx, stage, now);
            return false;
        }
        LocalPlayer player = ctx.requirePlayer();
        if (now < ready) {
            // a moment to see what came of it
            walks(ctx, false);
            return false;
        }
        PrizeComponent mine = PrizeComponent.heldBy(player);
        if (mine != null) {
            boolean isDouble = arcade.round().stands(mine.kind());
            if (walksTo(ctx, arcade, isDouble ? BEFORE_CHANGER : BEFORE_SHELF, 0.5)) {
                looks(ctx, arcade.place().world(new Vector3f(isDouble ? ClawRoom.CHANGER : ClawRoom.SHELF)));
                uses(ctx);
                ready = now + 20;
            }
            return false;
        }
        PrizeComponent lies = lying(arcade);
        if (lies != null) {
            Vec3 at = lies.hostEntity().position();
            if (walksTo(ctx, arcade, arcade.place().local(at), 2.4)) {
                looks(ctx, at);
                uses(ctx);
                ready = now + 20;
            }
        } else if (walksTo(ctx, arcade, new Vector3f(ClawRoom.DESK), 0.7)) {
            looks(ctx, arcade.place().world(new Vector3f(0f, 1.6f, 0f)));
            uses(ctx);
            ready = now + 20;
        }
        return false;
    }

    private static PrizeComponent lying(ClawComponent arcade) {
        List<PrizeComponent> all = arcade.prizes();
        return all.stream().filter(prize -> prize.holder() < 0).findFirst().orElse(null);
    }

    // ---- on foot

    private boolean walksTo(TestContext ctx, ClawComponent arcade, Vector3f to, double within) {
        LocalPlayer player = ctx.requirePlayer();
        Vec3 at = arcade.place().world(to);
        double far = at.subtract(player.position()).horizontalDistance();
        boolean there = far < within;
        if (!there) {
            Vector3f here = arcade.place().local(player.position());
            Vector3f by = new Vector3f(to);
            if (Math.abs(to.x - here.x) > 1f) {
                // round the desk, not into the machine's side
                by.set(here.z < 1.7f ? here.x : to.x, to.y, Math.max(to.z, 2f));
            }
            Vec3 next = arcade.place().world(by);
            looks(ctx, new Vec3(next.x, player.getEyeY() - 0.5, next.z));
        }
        walks(ctx, !there);
        return there;
    }

    private static void walks(TestContext ctx, boolean on) {
        ctx.mc().options.keyUp.setDown(on);
    }

    public static void looks(TestContext ctx, Vec3 at) {
        LocalPlayer player = ctx.requirePlayer();
        Vec3 way = at.subtract(player.getEyePosition());
        player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        player.setYHeadRot(player.getYRot());
    }

    private static void uses(TestContext ctx) {
        KeyMapping.click(ctx.mc().options.keyUse.getKey());
    }

    // ---- at the levers

    private void atMachine(TestContext ctx, ClawStage stage, long now) {
        ClawComponent arcade = stage.arcade();
        Round round = arcade.round();
        measures(stage);
        if (arcade.cheers() >= 0) {
            letGo(ctx);
            claps(ctx, stage);
            return;
        }
        clapped = false;
        switch (stage.phase()) {
            case IDLE -> {
                letGo(ctx);
                target = -1;
                if (now < ready) {
                    return;
                }
                if (round.state() == Round.State.PLAYING && lying(arcade) != null) {
                    tap(ctx, GLFW.GLFW_KEY_E);
                    ready = now + 10;
                } else if (stage.isDriver() && (round.coins() > 0 || round.state() != Round.State.PLAYING) && stage.toys().size() >= 10) {
                    tap(ctx, GLFW.GLFW_KEY_SPACE);
                    ready = now + 30;
                }
            }
            case STEER -> steers(ctx, stage, now);
            default -> {
                letGo(ctx);
                ready = now + 45;
            }
        }
    }

    private void measures(ClawStage stage) {
        Vector3f at = stage.carriage();
        long nanos = Util.getNanos();
        float seconds = (nanos - wasAt) / 1e9f;
        if (seconds > 0.02f) {
            speedX = (at.x - was.x) / seconds;
            speedZ = (at.z - was.z) / seconds;
            was.set(at);
            wasAt = nanos;
        }
    }

    private void steers(TestContext ctx, ClawStage stage, long now) {
        Map<Integer, ToyPose> toys = stage.toys();
        if (target < 0 || !toys.containsKey(target)) {
            choose(stage.arcade().round(), toys);
            decided = now;
        }
        ToyPose pose = toys.get(target);
        if (pose == null) {
            return;
        }
        Vector3f grip = grip(pose);
        Vector3f at = stage.carriage();
        float x = (float) Math.clamp(grip.x + besideX, -Machine.REACH, Machine.REACH) - at.x;
        float z = (float) Math.clamp(grip.z + besideZ, -Machine.REACH, Machine.REACH) - at.z;
        holds(ctx, wants(x, speedX), wants(z, speedZ));
        lean(ctx, x, z);
        boolean there = Math.abs(x) < THERE && Math.abs(z) < THERE && Math.abs(speedX) + Math.abs(speedZ) < 0.03f;
        if (!there) {
            ready = now + 12;
        }
        if (there && now > ready || now - decided > 330) {
            letGo(ctx);
            // the mouse's button is as good as the key
            ctx.input().mouseDown(ctx.input().cursorX(), ctx.input().cursorY(), 0);
            ctx.input().mouseUp(ctx.input().cursorX(), ctx.input().cursorY(), 0);
        }
    }

    /** Which way to push the lever so that it stops there. */
    private static int wants(float way, float speed) {
        float brakes = speed * speed / (2f * ACCELERATION) + Math.abs(speed) * 0.06f;
        boolean nears = way * speed > 0f;
        if (Math.abs(way) < THERE * 0.7f || nears && Math.abs(way) < brakes + 0.01f) {
            return 0;
        }
        // near by, short taps
        if (Math.abs(way) < 0.06f && Math.abs(speed) > 0.05f) {
            return 0;
        }
        return way > 0f ? 1 : -1;
    }

    private void choose(Round round, Map<Integer, ToyPose> toys) {
        double best = -99;
        target = -1;
        for (Map.Entry<Integer, ToyPose> each : toys.entrySet()) {
            ToyPose pose = each.getValue();
            Vector3f grip = grip(pose);
            if (Math.abs(grip.x) > Machine.REACH + 0.03f || Math.abs(grip.z) > Machine.REACH + 0.03f || Machine.overChute(grip.x - 0.1, grip.z + 0.1)) {
                continue;
            }
            double score = grip.y * 2 + (round.stands(pose.kind) ? 0 : 0.8) + (isFree(toys, each.getKey(), grip) ? 0.7 : 0)
                    + (pose.kind.big() ? 9 : 0) + random.nextDouble() * 0.2;
            if (score > best) {
                best = score;
                target = each.getKey();
            }
        }
        besideX = random.nextGaussian() * error;
        besideZ = random.nextGaussian() * error;
    }

    private static Vector3f grip(ToyPose pose) {
        pose.places();
        return pose.on(0, new Vector3f(pose.kind.grip()));
    }

    /** Whether no other toy lies on it. */
    private static boolean isFree(Map<Integer, ToyPose> toys, int id, Vector3f grip) {
        for (Map.Entry<Integer, ToyPose> other : toys.entrySet()) {
            if (other.getKey() != id) {
                for (Vector3f part : other.getValue().places()) {
                    if (part.y > grip.y - 0.02 && Math.hypot(part.x - grip.x, part.z - grip.z) < 0.16) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void claps(TestContext ctx, ClawStage stage) {
        float beside = stage.beside();
        if (clapped && lastBeside < 0f && beside >= 0f && beside < 0.3f) {
            tap(ctx, GLFW.GLFW_KEY_SPACE);
        }
        clapped = true;
        lastBeside = beside;
    }

    /** The mouse goes where one looks to see how deep a thing lies. */
    private static void lean(TestContext ctx, float x, float z) {
        float width = ctx.mc().getWindow().getGuiScaledWidth();
        float height = ctx.mc().getWindow().getGuiScaledHeight();
        ctx.input().moveTo(width * (0.5f + Math.clamp(z, -0.35f, 0.35f)), height * (0.45f + 0.2f * Math.clamp(x, -1f, 1f)));
    }

    private void holds(TestContext ctx, int x, int z) {
        right = hold(ctx, GLFW.GLFW_KEY_D, right, x > 0);
        left = hold(ctx, GLFW.GLFW_KEY_A, left, x < 0);
        back = hold(ctx, GLFW.GLFW_KEY_S, back, z > 0);
        forth = hold(ctx, GLFW.GLFW_KEY_W, forth, z < 0);
    }

    private static boolean hold(TestContext ctx, int key, boolean isDown, boolean down) {
        if (down && !isDown) {
            ctx.input().keyDown(key, 0);
        } else if (!down && isDown) {
            ctx.input().keyUp(key, 0);
        }
        return down;
    }

    private void letGo(TestContext ctx) {
        holds(ctx, 0, 0);
    }

    static void tap(TestContext ctx, int key) {
        ctx.input().keyDown(key, 0);
        ctx.input().keyUp(key, 0);
    }

    // ---- pictures

    private void pictures(TestContext ctx, ClawStage stage) {
        ClawComponent arcade = stage.arcade();
        Phase phase = stage.phase();
        boolean at = ctx.mc().screen instanceof ModularUIScreen;
        long now = ctx.level().getGameTime();
        PrizeComponent mine = PrizeComponent.heldBy(ctx.requirePlayer());
        once(ctx, "steers", at && phase == Phase.STEER && now - decided > 25 && target >= 0);
        once(ctx, "comes_down", at && phase == Phase.LOWER && stage.head().y < 1.0f);
        once(ctx, "carries", at && phase == Phase.CARRY && arcade.round().tries() > 0);
        once(ctx, "flap", at && lying(arcade) != null && now < ready - 20);
        once(ctx, "lies", !at && lying(arcade) != null);
        once(ctx, "arms", mine != null && !arcade.round().stands(mine.kind()));
        once(ctx, "double", mine != null && arcade.round().stands(mine.kind()) && now > ready);
        once(ctx, "one_stands", !at && arcade.round().standing() == 1 && mine == null);
        once(ctx, "three_stand", !at && arcade.round().standing() == 3 && mine == null);
        Happening happening = arcade.happening();
        once(ctx, happening.name().toLowerCase(Locale.ROOT), at && happening != Happening.NONE && phase == Phase.STEER && now - decided > 40);
        once(ctx, "big_is_in", at && arcade.round().bigIsDue() && phase == Phase.STEER && now - decided > 25);
        once(ctx, "cheer", at && arcade.cheers() >= 0 && arcade.spirit() > 0.7f);
        once(ctx, "big_in_arms", mine != null && mine.kind().big());
        once(ctx, "broke", arcade.round().state() == Round.State.BROKE && phase == Phase.IDLE);
    }

    private void once(TestContext ctx, String label, boolean so) {
        if (shoots && so && taken.add(label)) {
            ctx.screenshot(label);
        }
    }
}
